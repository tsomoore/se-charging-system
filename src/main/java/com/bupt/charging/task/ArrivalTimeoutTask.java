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
public class ArrivalTimeoutTask {

    private final ChargingRequestRepository requestRepository;
    private final PileService pileService;
    private final SchedulingService schedulingService;
    private final WebSocketPushService pushService;
    private final ConfigService configService;
    private final TimeProvider timeProvider;
    private final TransactionTemplate transactionTemplate;

    private ScheduledExecutorService executor;

    @PostConstruct
    public void startChecker() {
        executor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "arrival-checker");
            t.setDaemon(true);
            return t;
        });
        executor.scheduleAtFixedRate(this::doCheck, 30, 30, TimeUnit.SECONDS);
        log.info("到场超时检查器已启动（每30秒）");
    }

    @PreDestroy
    public void stopChecker() {
        if (executor != null) executor.shutdownNow();
    }

    private void doCheck() {
        try {
            transactionTemplate.executeWithoutResult(status -> checkTimeouts());
        } catch (Exception e) {
            log.error("到场超时检查异常: {}", e.getMessage(), e);
        }
    }

    private void checkTimeouts() {
        int deadlineMinutes = configService.get().getArrivalDeadlineMinutes();
        List<ChargingRequest> inProgress = requestRepository.findByStatus(RequestStatus.IN_PROGRESS);
        LocalDateTime now = timeProvider.getNow();

        for (ChargingRequest req : inProgress) {
            if (req.getSession() != null || req.getCalledAt() == null) continue;
            long waited = Duration.between(req.getCalledAt(), now).toMinutes();
            if (waited >= deadlineMinutes) {
                log.warn("请求 {} 到场超时（等待 {} 分钟，时限 {} 分钟），释放桩 {}",
                        req.getRequestNumber(), waited, deadlineMinutes,
                        req.getAssignedPile() != null ? req.getAssignedPile().getPileNumber() : "未知");
                req.setStatus(RequestStatus.TIMEOUT);
                requestRepository.save(req);
                if (req.getAssignedPile() != null) {
                    pileService.markAvailable(req.getAssignedPile().getId());
                    schedulingService.triggerNextAssignment(req.getAssignedPile());
                }
                try { pushService.pushAllPiles(pileService.listAll()); }
                catch (Exception e) { log.error("WebSocket 推送失败（超时）：{}", e.getMessage(), e); }
            }
        }
    }
}
