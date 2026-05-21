package com.bupt.charging.task;

import com.bupt.charging.config.TimeProvider;
import com.bupt.charging.config.WebSocketPushService;
import com.bupt.charging.entity.ChargingSession;
import com.bupt.charging.entity.PileType;
import com.bupt.charging.entity.SessionStatus;
import com.bupt.charging.repository.ChargingSessionRepository;
import com.bupt.charging.service.ConfigService;
import com.bupt.charging.service.SessionService;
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
public class ChargingTimeoutTask {

    private final ChargingSessionRepository sessionRepository;
    private final SessionService sessionService;
    private final ConfigService configService;
    private final TimeProvider timeProvider;
    private final TransactionTemplate transactionTemplate;
    private final WebSocketPushService pushService;

    private ScheduledExecutorService executor;

    @PostConstruct
    public void startChecker() {
        executor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "charging-timeout-checker");
            t.setDaemon(true);
            return t;
        });
        executor.scheduleAtFixedRate(this::doCheck, 5, 30, TimeUnit.SECONDS);
        log.info("充电超时检查器已启动（每30秒）");
    }

    @PreDestroy
    public void stopChecker() {
        if (executor != null) {
            executor.shutdownNow();
        }
    }

    private void doCheck() {
        try {
            transactionTemplate.executeWithoutResult(status -> checkChargingTimeouts());
        } catch (Exception e) {
            log.error("充电超时检查异常: {}", e.getMessage(), e);
        }
    }

    private void checkChargingTimeouts() {
        int maxMinutes = configService.get().getMaxChargingMinutes();
        List<ChargingSession> charging = sessionRepository.findByStatus(SessionStatus.CHARGING);
        LocalDateTime now = timeProvider.getNow();

        for (ChargingSession s : charging) {
            if (s.getStartTime() == null) continue;
            long elapsed = Duration.between(s.getStartTime(), now).toMinutes();
            if (elapsed >= maxMinutes) {
                log.warn("会话 {} 超过最大充电时长限制（{} 分钟，已充 {} 分钟），自动结束",
                        s.getSessionNumber(), maxMinutes, elapsed);
                sessionService.endCharging(s.getId(), "超过最大充电时长限制，系统自动结束");
                continue;
            }

            if (s.getRequest() != null && s.getRequest().getRequestedKwh() != null) {
                double powerKW = s.getPile().getType() == PileType.FAST ? 30.0 : 10.0;
                double energySoFar = elapsed / 60.0 * powerKW;
                double targetKwh = s.getRequest().getRequestedKwh();
                if (energySoFar >= targetKwh) {
                    log.info("会话 {} 已达到请求电量（{} kWh，实际充入 ≈{} kWh），自动结束",
                            s.getSessionNumber(), targetKwh, String.format("%.1f", energySoFar));
                    sessionService.endCharging(s.getId(), "已达到请求电量");
                    pushService.pushSessions(s);
                }
            }
        }
    }
}
