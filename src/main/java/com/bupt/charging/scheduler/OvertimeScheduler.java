package com.bupt.charging.scheduler;

import com.bupt.charging.config.TimeProvider;
import com.bupt.charging.entity.ParkingOvertimeRecord;
import com.bupt.charging.repository.ParkingOvertimeRecordRepository;
import com.bupt.charging.service.BillingService;
import com.bupt.charging.service.ConfigService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 超时停车自动扫描调度器 — UC_10
 * 每 30 秒扫描未离场的车辆，自动累积超时费用
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OvertimeScheduler {

    private final ParkingOvertimeRecordRepository overtimeRepository;
    private final BillingService billingService;
    private final ConfigService configService;
    private final TimeProvider timeProvider;

    @Scheduled(fixedRate = 30_000)
    @Transactional
    public void scanOvertime() {
        try {
            List<ParkingOvertimeRecord> records = overtimeRepository.findByPaidFalseAndActualLeaveAtIsNull();
            LocalDateTime now = timeProvider.getNow();
            double rate = configService.get().getOvertimeFeePerMinute();

            for (ParkingOvertimeRecord record : records) {
                if (record.getShouldLeaveAt() != null && now.isAfter(record.getShouldLeaveAt())) {
                    long overtimeMinutes = Duration.between(record.getShouldLeaveAt(), now).toMinutes();
                    double fee = overtimeMinutes * rate;

                    // 更新超时记录
                    record.setOvertimeMinutes((int) overtimeMinutes);
                    record.setOvertimeFee(fee);
                    overtimeRepository.save(record);

                    // 追加超时费到账单
                    billingService.findBySessionId(record.getSession().getId()).ifPresent(bill -> {
                        billingService.addOvertimeFee(bill, (int) overtimeMinutes);
                    });

                    log.debug("会话 {} 超时 {} 分钟，超时费 {} 元",
                            record.getSession().getSessionNumber(), overtimeMinutes, fee);
                }
            }
        } catch (Exception e) {
            log.error("超时停车扫描异常: {}", e.getMessage(), e);
        }
    }
}
