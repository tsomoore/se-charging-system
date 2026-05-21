package com.bupt.charging.task;

import com.bupt.charging.config.TimeProvider;
import com.bupt.charging.config.WebSocketPushService;
import com.bupt.charging.entity.ChargingRequest;
import com.bupt.charging.entity.RequestStatus;
import com.bupt.charging.repository.ChargingRequestRepository;
import com.bupt.charging.service.ConfigService;
import com.bupt.charging.service.PileService;
import com.bupt.charging.service.SchedulingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/**
 * UC_05 到场时限定时任务
 * 每30秒扫描状态为 IN_PROGRESS 但尚未创建会话（session == null）的请求，
 * 若 calledAt 超过时限 → 标记为 TIMEOUT → 释放桩 → 触发下一位调度。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ArrivalTimeoutTask {

    private final ChargingRequestRepository requestRepository;
    private final PileService pileService;
    private final SchedulingService schedulingService;
    private final WebSocketPushService pushService;
    private final ConfigService configService;
    private final TimeProvider timeProvider;

    @Scheduled(fixedRate = 30_000)
    @Transactional
    public void checkArrivalTimeouts() {
        int deadlineMinutes = configService.get().getArrivalDeadlineMinutes();
        List<ChargingRequest> inProgress = requestRepository.findByStatus(RequestStatus.IN_PROGRESS);
        LocalDateTime now = timeProvider.getNow();

        for (ChargingRequest req : inProgress) {
            // 仅处理"等待到场"的请求（session 尚未创建）
            if (req.getSession() != null) {
                continue;
            }
            if (req.getCalledAt() == null) {
                continue;
            }
            long waited = Duration.between(req.getCalledAt(), now).toMinutes();
            if (waited >= deadlineMinutes) {
                log.warn("请求 {} 到场超时（等待 {} 分钟，时限 {} 分钟），释放桩 {}",
                        req.getRequestNumber(), waited, deadlineMinutes,
                        req.getAssignedPile() != null ? req.getAssignedPile().getPileNumber() : "未知");

                req.setStatus(RequestStatus.TIMEOUT);
                requestRepository.save(req);

                // 释放充电桩
                if (req.getAssignedPile() != null) {
                    pileService.markAvailable(req.getAssignedPile().getId());
                    // 通知下一个排队者
                    schedulingService.triggerNextAssignment(req.getAssignedPile());
                }

                // WebSocket 推送
                try {
                    pushService.pushAllPiles(pileService.listAll());
                } catch (Exception e) {
                    log.error("WebSocket 推送失败（超时）：{}", e.getMessage(), e);
                }
            }
        }
    }
}
