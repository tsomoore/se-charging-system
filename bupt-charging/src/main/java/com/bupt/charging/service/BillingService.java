package com.bupt.charging.service;

import com.bupt.charging.config.WebSocketPushService;
import com.bupt.charging.entity.*;
import com.bupt.charging.repository.BillRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

/**
 * 计费服务 — UC_07 结束充电并生成账单、UC_12 出具账单/详单
 * 充电费 = 电量(kWh) × 电价(元/kWh)
 * 超时停车费 = 超时分钟 × 超时费率(元/分钟)
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class BillingService {

    private final BillRepository billRepository;
    private final WebSocketPushService pushService;

    @Value("${charging.price-per-kwh:0.8}")
    private double pricePerKwh;

    @Value("${charging.overtime-fee-per-minute:0.5}")
    private double overtimeFeePerMinute;

    /** 为充电会话生成账单 */
    public Bill generateBill(ChargingSession session) {
        // 快速路径：已有账单则直接返回
        Optional<Bill> existing = billRepository.findBySessionId(session.getId());
        if (existing.isPresent()) {
            log.debug("会话 {} 已有账单，跳过", session.getSessionNumber());
            return existing.get();
        }

        Bill bill = new Bill();
        bill.setBillNumber(generateBillNumber());
        bill.setSession(session);
        bill.setTotalAmount(0.0);
        bill.setStatus(BillStatus.UNPAID);

        Bill saved;
        try {
            saved = billRepository.save(bill);
        } catch (DataIntegrityViolationException e) {
            // 并发场景：另一个线程先创建了同 session_id 的账单
            log.warn("会话 {} 账单已存在（并发），使用已有账单", session.getSessionNumber());
            return billRepository.findBySessionId(session.getId()).orElseThrow();
        }

        // 充电费
        double chargingFee = Math.round(session.getEnergyConsumed() * pricePerKwh * 100.0) / 100.0;
        addBillItem(saved, BillItemType.CHARGING_FEE,
                String.format("充电费用：%.2f kWh × %.2f 元/kWh", session.getEnergyConsumed(), pricePerKwh),
                chargingFee);

        session.setChargingCost(chargingFee);

        log.info("账单 {} 已生成：充电费 {} 元", saved.getBillNumber(), chargingFee);
        return saved;
    }

    /** 添加超时停车费 */
    public void addOvertimeFee(Bill bill, int overtimeMinutes) {
        double overtimeFee = Math.round(overtimeMinutes * overtimeFeePerMinute * 100.0) / 100.0;
        addBillItem(bill, BillItemType.OVERTIME_FEE,
                String.format("超时停车费：%d 分钟 × %.2f 元/分钟", overtimeMinutes, overtimeFeePerMinute),
                overtimeFee);

        pushService.pushBills(bill);
    }

    /** 添加账单明细项 */
    private void addBillItem(Bill bill, BillItemType type, String description, double amount) {
        BillItem item = new BillItem();
        item.setBill(bill);
        item.setItemType(type);
        item.setDescription(description);
        item.setAmount(amount);
        bill.getItems().add(item);
        bill.setTotalAmount(bill.getTotalAmount() + amount);
        billRepository.save(bill);
    }

    /** 支付账单 */
    public Bill payBill(Long billId) {
        Bill bill = billRepository.findById(billId)
                .orElseThrow(() -> new IllegalArgumentException("账单不存在"));

        if (bill.getStatus() == BillStatus.PAID) {
            throw new IllegalStateException("账单已支付");
        }

        bill.setPaidAmount(bill.getTotalAmount());
        bill.setStatus(BillStatus.PAID);
        bill.setPaidAt(LocalDateTime.now());
        Bill saved = billRepository.save(bill);
        pushService.pushBills(saved);
        log.info("账单 {} 已支付，金额 {} 元", saved.getBillNumber(), saved.getTotalAmount());
        return saved;
    }

    public Optional<Bill> findById(Long id) {
        return billRepository.findById(id);
    }

    public Optional<Bill> findBySessionId(Long sessionId) {
        return billRepository.findBySessionId(sessionId);
    }

    public List<Bill> findByOwner(Long ownerId) {
        return billRepository.findBySession_Vehicle_Owner_Id(ownerId);
    }

    public List<Bill> findUnpaid() {
        return billRepository.findByStatus(BillStatus.UNPAID);
    }

    private String generateBillNumber() {
        String date = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        long count = billRepository.count() + 1;
        return String.format("BIL-%s-%04d", date, count);
    }
}
