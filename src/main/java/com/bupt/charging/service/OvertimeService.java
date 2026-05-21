package com.bupt.charging.service;

import com.bupt.charging.config.TimeProvider;
import com.bupt.charging.config.WebSocketPushService;
import com.bupt.charging.entity.*;
import com.bupt.charging.repository.ParkingOvertimeRecordRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 超时停车处理服务 — UC_09 收取超时停车费
 * 对应异常流程三：完成充电后无法按时离开
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class OvertimeService {

    private final ParkingOvertimeRecordRepository overtimeRepository;
    private final BillingService billingService;
    private final PileService pileService;
    private final WebSocketPushService pushService;
    private final TimeProvider timeProvider;

    /**
     * 记录车辆应当离开的时间（充电结束时调用）
     * 给车主一段缓冲时间（如10分钟）离场
     */
    public void recordExpectedLeave(ChargingSession session, int bufferMinutes) {
        if (session.getEndTime() == null) return;

        // 快速路径：已有记录则跳过
        if (overtimeRepository.findBySessionId(session.getId()).isPresent()) {
            log.debug("会话 {} 已有超时记录，跳过", session.getSessionNumber());
            return;
        }

        ParkingOvertimeRecord record = new ParkingOvertimeRecord();
        record.setSession(session);
        record.setShouldLeaveAt(session.getEndTime().plusMinutes(bufferMinutes));
        record.setPaid(false);

        try {
            overtimeRepository.save(record);
        } catch (DataIntegrityViolationException e) {
            // 并发场景：另一个线程先插入了同 session_id 的记录
            log.warn("会话 {} 超时记录已存在（并发），跳过", session.getSessionNumber());
            return;
        }

        log.info("会话 {} 应离场时间：{}（缓冲 {} 分钟）",
                session.getSessionNumber(), record.getShouldLeaveAt(), bufferMinutes);
    }

    /** 车辆实际离开：计算超时费用 */
    public double recordActualLeave(Long sessionId) {
        ParkingOvertimeRecord record = overtimeRepository.findBySessionId(sessionId)
                .orElseThrow(() -> new IllegalArgumentException("无超时记录"));

        record.setActualLeaveAt(timeProvider.getNow());

        if (record.getActualLeaveAt().isAfter(record.getShouldLeaveAt())) {
            long overtimeMinutes = Duration.between(record.getShouldLeaveAt(), record.getActualLeaveAt()).toMinutes();
            record.setOvertimeMinutes((int) overtimeMinutes);
            record.setPaid(true);
            overtimeRepository.save(record);

            // 追加超时费到账单
            billingService.findBySessionId(sessionId).ifPresent(bill -> {
                billingService.createParkingFee(bill, (int) overtimeMinutes);
            });

            // WebSocket 推送：释放车位，桩状态刷新
            pushService.pushAllPiles(pileService.listAll());

            log.info("会话 {} 超时停车 {} 分钟", sessionId, overtimeMinutes);
            return (int) overtimeMinutes;
        }

        record.setOvertimeMinutes(0);
        record.setOvertimeFee(0.0);
        record.setPaid(true);
        overtimeRepository.save(record);

        // WebSocket 推送：释放车位，桩状态刷新
        pushService.pushAllPiles(pileService.listAll());
        return 0;
    }

    /** 缴纳超时费 */
    public void payOvertime(Long sessionId) {
        ParkingOvertimeRecord record = overtimeRepository.findBySessionId(sessionId)
                .orElseThrow(() -> new IllegalArgumentException("无超时记录"));

        record.setPaid(true);
        overtimeRepository.save(record);
        log.info("会话 {} 超时费已缴", sessionId);
    }

    /**
     * 支付后自动标记超时已结清
     * 客户只支付不点「离开」时，overtime record 的 paid 始终为 false，
     * 导致 admin 面板仍显示「超时未缴费」。此方法在支付成功后自动调用，
     * 将超时记录标记为已缴费。
     */
    public void markOvertimeAsSettled(Long sessionId) {
        overtimeRepository.findBySessionId(sessionId).ifPresent(record -> {
            if (record.getActualLeaveAt() == null) {
                record.setActualLeaveAt(timeProvider.getNow());
            }
            // 仅无超时时自动结清；有超时的保留 paid=false，等超时费缴清
            if (record.getOvertimeMinutes() == null || record.getOvertimeMinutes() == 0) {
                record.setPaid(true);
                log.info("会话 {} 超时记录已自动结清（无超时）", sessionId);
            } else {
                log.info("会话 {} 存在超时 {} 分钟，保留未缴费状态，等超时费缴清",
                        sessionId, record.getOvertimeMinutes());
            }
            overtimeRepository.save(record);
        });
    }

    /** 扫描所有超时未离开的车辆 */
    public List<ParkingOvertimeRecord> findUnpaidOvertime() {
        return overtimeRepository.findByPaidFalse();
    }

    public Optional<ParkingOvertimeRecord> findBySession(Long sessionId) {
        return overtimeRepository.findBySessionId(sessionId);
    }

    /** 按车主查所有超时记录 */
    @Transactional(readOnly = true)
    public List<ParkingOvertimeRecord> findByOwner(Long ownerId) {
        return overtimeRepository.findBySession_Request_Submitter_IdOrderByShouldLeaveAtDesc(ownerId);
    }
}
