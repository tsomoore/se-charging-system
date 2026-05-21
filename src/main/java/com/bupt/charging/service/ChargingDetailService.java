package com.bupt.charging.service;

import com.bupt.charging.config.TimeProvider;
import com.bupt.charging.entity.*;
import com.bupt.charging.repository.ChargingDetailRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 充电详单服务 — 每次充电结束时生成详单记录
 * 需求：详单编号、生成时间、桩编号、电量、时长、启停时间、充电费、服务费、总费用
 * 用户可查本人详单，管理员可查全部/按桩统计
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class ChargingDetailService {

    private final ChargingDetailRepository detailRepository;
    private final TimeProvider timeProvider;

    /** 为充电会话生成详单 */
    public ChargingDetail generateDetail(ChargingSession session, Bill bill,
                                          ChargingDetail.DetailEndType endType) {
        ChargingDetail detail = new ChargingDetail();
        detail.setDetailNumber(generateDetailNumber());
        detail.setGeneratedAt(timeProvider.getNow());
        detail.setSession(session);
        detail.setPileNumber(session.getPile().getPileNumber());
        detail.setEnergyConsumed(session.getEnergyConsumed() != null ? session.getEnergyConsumed() : 0.0);
        detail.setDurationMinutes(session.getActualDurationMinutes() != null ? session.getActualDurationMinutes() : 0);
        detail.setStartTime(session.getStartTime());
        detail.setEndTime(session.getEndTime() != null ? session.getEndTime() : timeProvider.getNow());
        detail.setEndType(endType);
        detail.setRequestNumber(session.getRequest() != null ? session.getRequest().getRequestNumber() : null);

        // 从账单中提取费用明细
        if (bill != null && bill.getItems() != null) {
            double chargingFee = 0.0;
            double serviceFee = 0.0;
            for (BillItem item : bill.getItems()) {
                if (item.getItemType() == BillItemType.CHARGING_FEE) {
                    chargingFee += item.getAmount();
                } else if (item.getItemType() == BillItemType.SERVICE_FEE) {
                    serviceFee += item.getAmount();
                }
            }
            detail.setChargingFee(Math.round(chargingFee * 100.0) / 100.0);
            detail.setServiceFee(Math.round(serviceFee * 100.0) / 100.0);
            detail.setTotalFee(Math.round((chargingFee + serviceFee) * 100.0) / 100.0);
        } else {
            detail.setChargingFee(0.0);
            detail.setServiceFee(0.0);
            detail.setTotalFee(0.0);
        }

        ChargingDetail saved = detailRepository.save(detail);
        log.info("详单 {} 已生成：桩 {}，电量 {} kWh，总费用 {} 元，结束方式 {}",
                saved.getDetailNumber(), saved.getPileNumber(),
                saved.getEnergyConsumed(), saved.getTotalFee(), endType);
        return saved;
    }

    /** 按车主查询详单 */
    @Transactional(readOnly = true)
    public List<ChargingDetail> findByOwner(Long ownerId) {
        return detailRepository.findBySession_Vehicle_Owner_IdOrderByGeneratedAtDesc(ownerId);
    }

    /** 按时间段查询所有详单 */
    @Transactional(readOnly = true)
    public List<ChargingDetail> findByTimeRange(LocalDateTime start, LocalDateTime end) {
        return detailRepository.findByGeneratedAtBetweenOrderByGeneratedAtDesc(start, end);
    }

    /** 按桩和时间段查询详单 */
    @Transactional(readOnly = true)
    public List<ChargingDetail> findByPileAndTimeRange(Long pileId, LocalDateTime start, LocalDateTime end) {
        return detailRepository.findBySession_Pile_IdAndGeneratedAtBetween(pileId, start, end);
    }

    /** 按桩和时间段统计次数 */
    @Transactional(readOnly = true)
    public long countByPileAndTimeRange(Long pileId, LocalDateTime start, LocalDateTime end) {
        return detailRepository.countBySession_Pile_IdAndGeneratedAtBetween(pileId, start, end);
    }

    // ======== 私有方法 ========

    private String generateDetailNumber() {
        String prefix = "DTL-" + timeProvider.getNow().format(DateTimeFormatter.ofPattern("yyyyMMdd")) + "-";
        int maxSeq = detailRepository.findMaxSeqByPrefix(prefix + "%");
        return prefix + String.format("%03d", maxSeq + 1);
    }
}
