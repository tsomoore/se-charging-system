package com.bupt.charging.scheduler;

import com.bupt.charging.config.TimeProvider;
import com.bupt.charging.entity.ParkingOvertimeRecord;
import com.bupt.charging.repository.ParkingOvertimeRecordRepository;
import com.bupt.charging.service.BillingService;
import com.bupt.charging.service.ConfigService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import javax.annotation.PostConstruct;
import javax.annotation.PreDestroy;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Slf4j
@Component
@RequiredArgsConstructor
public class OvertimeScheduler {

    private final ParkingOvertimeRecordRepository overtimeRepository;
    private final BillingService billingService;
    private final ConfigService configService;
    private final TimeProvider timeProvider;
    private final TransactionTemplate transactionTemplate;

    private ScheduledExecutorService executor;

    @PostConstruct
    public void startChecker() {
        executor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "overtime-checker");
            t.setDaemon(true);
            return t;
        });
        executor.scheduleAtFixedRate(this::doCheck, 10, 30, TimeUnit.SECONDS);
        log.info("超时检查器已启动（每30秒）");
    }

    @PreDestroy
    public void stopChecker() {
        if (executor != null) {
            executor.shutdownNow();
        }
    }

    private void doCheck() {
        try {
            transactionTemplate.executeWithoutResult(status -> scanOvertime());
        } catch (Exception e) {
            log.error("超时停车扫描异常: {}", e.getMessage(), e);
        }
    }

    private void scanOvertime() {
        List<ParkingOvertimeRecord> records = overtimeRepository.findByPaidFalseAndActualLeaveAtIsNull();
        LocalDateTime now = timeProvider.getNow();
        double rate = configService.get().getOvertimeFeePerMinute();

        for (ParkingOvertimeRecord record : records) {
            if (record.getShouldLeaveAt() != null && now.isAfter(record.getShouldLeaveAt())) {
                long overtimeMinutes = Duration.between(record.getShouldLeaveAt(), now).toMinutes();
                double fee = overtimeMinutes * rate;
                record.setOvertimeMinutes((int) overtimeMinutes);
                record.setOvertimeFee(fee);
                overtimeRepository.save(record);

                billingService.findBySessionId(record.getSession().getId()).ifPresent(bill -> {
                    billingService.createParkingFee(bill, (int) overtimeMinutes);
                });
            }
        }
    }
}
