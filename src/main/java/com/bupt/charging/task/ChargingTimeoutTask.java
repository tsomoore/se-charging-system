package com.bupt.charging.task;

import com.bupt.charging.config.TimeProvider;
import com.bupt.charging.entity.ChargingSession;
import com.bupt.charging.entity.SessionStatus;
import com.bupt.charging.repository.ChargingSessionRepository;
import com.bupt.charging.service.ConfigService;
import com.bupt.charging.service.SessionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 防过充定时任务
 * 每30秒扫描所有 CHARGING 状态会话，
 * 若充电时长超过配置的最大充电时间限制 → 自动结束会话。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ChargingTimeoutTask {

    private final ChargingSessionRepository sessionRepository;
    private final SessionService sessionService;
    private final ConfigService configService;
    private final TimeProvider timeProvider;

    @Scheduled(fixedRate = 30_000)
    public void checkChargingTimeouts() {
        int maxMinutes = configService.get().getMaxChargingMinutes();
        List<ChargingSession> charging = sessionRepository.findByStatus(SessionStatus.CHARGING);
        LocalDateTime now = timeProvider.getNow();

        for (ChargingSession s : charging) {
            if (s.getStartTime() == null) continue;
            long elapsed = Duration.between(s.getStartTime(), now).toMinutes();
            if (elapsed >= maxMinutes) {
                log.warn("会话 {} 超过最大充电时长限制（{} 分钟，已充 {} 分钟），自动结束",
                        s.getSessionNumber(), maxMinutes, elapsed);
                sessionService.endSession(s.getId(), "超过最大充电时长限制，系统自动结束");
            }
        }
    }
}
