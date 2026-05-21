package com.bupt.charging.service;

import com.bupt.charging.config.TimeProvider;
import com.bupt.charging.config.WebSocketPushService;
import com.bupt.charging.entity.*;
import com.bupt.charging.repository.BillRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

/**
 * 计费服务 — 分时电价 + 服务费
 * <p>
 * 分时电价（元/kWh）：峰 1.0 / 平 0.7 / 谷 0.4
 * 服务费：0.8 元/kWh
 * 总费用 = 充电费 + 服务费（两列分开）
 * <p>
 * 时段划分（以充电开始时间为准）：
 * - 峰：10:00-15:00, 18:00-21:00
 * - 平：07:00-10:00, 15:00-18:00, 21:00-23:00
 * - 谷：23:00-次日07:00
 */
@Slf4j
@Service
@Transactional
public class BillingService {

    private final BillRepository billRepository;
    private final WebSocketPushService pushService;
    private final OvertimeService overtimeService;
    private final ConfigService configService;
    private final TimeProvider timeProvider;

    public BillingService(BillRepository billRepository,
                          WebSocketPushService pushService,
                          @Lazy OvertimeService overtimeService,
                          ConfigService configService,
                          TimeProvider timeProvider) {
        this.billRepository = billRepository;
        this.pushService = pushService;
        this.overtimeService = overtimeService;
        this.configService = configService;
        this.timeProvider = timeProvider;
    }

    /** 分时电价（元/kWh） */
    private static final double PEAK_PRICE = 1.0;
    private static final double FLAT_PRICE = 0.7;
    private static final double VALLEY_PRICE = 0.4;

    /** 服务费（元/kWh） */
    private static final double SERVICE_FEE_RATE = 0.8;

    /** 超时停车费率（元/分钟） */
    private static final double OVERTIME_FEE_PER_MINUTE = 0.5;

    /** 为充电会话生成账单 */
    public Bill createBill(ChargingSession session) {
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

        double energy = session.getEnergyConsumed();
        double electricityPrice = getTimeOfUsePrice(session.getStartTime());
        String priceLabel = getTimeOfUseLabel(session.getStartTime());

        // 充电费（分时电价）
        double chargingFee = Math.round(energy * electricityPrice * 100.0) / 100.0;
        addBillItem(saved, BillItemType.CHARGING_FEE,
                String.format("充电费（%s）：%.2f kWh × %.2f 元/kWh", priceLabel, energy, electricityPrice),
                chargingFee);

        session.setChargingCost(chargingFee);

        // 服务费
        double serviceFee = Math.round(energy * SERVICE_FEE_RATE * 100.0) / 100.0;
        addBillItem(saved, BillItemType.SERVICE_FEE,
                String.format("服务费：%.2f kWh × %.2f 元/kWh", energy, SERVICE_FEE_RATE),
                serviceFee);

        log.info("账单 {} 已生成：充电费 {} 元（{}）+ 服务费 {} 元，合计 {} 元",
                saved.getBillNumber(), chargingFee, priceLabel, serviceFee,
                String.format("%.2f", chargingFee + serviceFee));

        // 故障不收费：会话因故障中断且配置开启故障免费
        if (configService.get().isFaultFreeCharging()
                && session.getStatus() == SessionStatus.FAULT_INTERRUPTED) {
            saved.setTotalAmount(0.0);
            billRepository.save(saved);
            log.info("会话 {} 因故障中断，故障免费开启，费用归零", session.getSessionNumber());
        }

        return saved;
    }

    /** 添加超时停车费 */
    public void createParkingFee(Bill bill, int overtimeMinutes) {
        double overtimeFee = Math.round(overtimeMinutes * OVERTIME_FEE_PER_MINUTE * 100.0) / 100.0;
        addBillItem(bill, BillItemType.OVERTIME_FEE,
                String.format("超时停车费：%d 分钟 × %.2f 元/分钟", overtimeMinutes, OVERTIME_FEE_PER_MINUTE),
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
    public Bill pay(Long billId) {
        Bill bill = billRepository.findById(billId)
                .orElseThrow(() -> new IllegalArgumentException("账单不存在"));

        if (bill.getStatus() == BillStatus.PAID) {
            throw new IllegalStateException("账单已支付");
        }

        bill.setPaidAmount(bill.getTotalAmount());
        bill.setStatus(BillStatus.PAID);
        bill.setPaidAt(timeProvider.getNow());
        Bill saved = billRepository.save(bill);
        pushService.pushBills(saved);

        // 支付成功后自动标记超时记录为已缴费
        if (saved.getSession() != null) {
            overtimeService.markOvertimeAsSettled(saved.getSession().getId());
        }

        log.info("账单 {} 已支付，金额 {} 元", saved.getBillNumber(), saved.getTotalAmount());
        return saved;
    }

    public Optional<Bill> findById(Long id) {
        return billRepository.findById(id);
    }

    public Optional<Bill> findBySessionId(Long sessionId) {
        return billRepository.findBySessionId(sessionId);
    }

    public List<Bill> queryBillInfoByOwner(Long ownerId) {
        return billRepository.findBySession_Vehicle_Owner_Id(ownerId);
    }

    public List<Bill> queryBillInfo(Long vehicleId) {
        return billRepository.findBySession_Vehicle_Id(vehicleId);
    }

    public List<Bill> findUnpaid() {
        return billRepository.findByStatus(BillStatus.UNPAID);
    }

    public List<Bill> findPaid() {
        return billRepository.findByStatus(BillStatus.PAID);
    }

    // ==================== 分时电价 ====================

    /** 根据时间获取分时电价 */
    private double getTimeOfUsePrice(LocalDateTime dateTime) {
        LocalTime time = dateTime.toLocalTime();
        // 峰：10:00-15:00, 18:00-21:00
        if (isTimeInRange(time, LocalTime.of(10, 0), LocalTime.of(15, 0))) return PEAK_PRICE;
        if (isTimeInRange(time, LocalTime.of(18, 0), LocalTime.of(21, 0))) return PEAK_PRICE;
        // 平：07:00-10:00, 15:00-18:00, 21:00-23:00
        if (isTimeInRange(time, LocalTime.of(7, 0), LocalTime.of(10, 0))) return FLAT_PRICE;
        if (isTimeInRange(time, LocalTime.of(15, 0), LocalTime.of(18, 0))) return FLAT_PRICE;
        if (isTimeInRange(time, LocalTime.of(21, 0), LocalTime.of(23, 0))) return FLAT_PRICE;
        // 谷：23:00-次日07:00（其余时间）
        return VALLEY_PRICE;
    }

    /** 判断时间是否在半开区间 [start, end) 内，支持跨天 */
    private boolean isTimeInRange(LocalTime time, LocalTime start, LocalTime end) {
        if (start.isBefore(end)) {
            // 不跨天：start <= time < end
            return !time.isBefore(start) && time.isBefore(end);
        } else {
            // 跨天（如 23:00-07:00）：time >= start 或 time < end
            return !time.isBefore(start) || time.isBefore(end);
        }
    }

    /** 获取时段标签 */
    private String getTimeOfUseLabel(LocalDateTime dateTime) {
        double price = getTimeOfUsePrice(dateTime);
        if (price == PEAK_PRICE) return "峰时";
        if (price == FLAT_PRICE) return "平时";
        return "谷时";
    }

    private String generateBillNumber() {
        String date = timeProvider.getNow().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        long count = billRepository.count() + 1;
        return String.format("BIL-%s-%04d", date, count);
    }
}
