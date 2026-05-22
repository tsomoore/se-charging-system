package com.bupt.charging.service;

import com.bupt.charging.config.TimeProvider;
import com.bupt.charging.config.WebSocketPushService;
import com.bupt.charging.entity.*;
import com.bupt.charging.repository.ChargingRequestRepository;
import com.bupt.charging.repository.ChargingSessionRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

/**
 * 充电请求服务 — UC_01 提交充电请求、UC_02 校验请求有效性
 */
@Slf4j
@Service
@Transactional(readOnly = true)
public class RequestService {

    private final ChargingRequestRepository requestRepository;
    private final ChargingSessionRepository sessionRepository;
    private final VehicleService vehicleService;
    private final PileService pileService;
    private final QueueService queueService;
    private final SessionService sessionService;
    private final SchedulingService schedulingService;
    private final WebSocketPushService pushService;
    private final ConfigService configService;
    private final TimeProvider timeProvider;

    public RequestService(ChargingRequestRepository requestRepository,
                          ChargingSessionRepository sessionRepository,
                          VehicleService vehicleService,
                          PileService pileService,
                          QueueService queueService,
                          SessionService sessionService,
                          @Lazy SchedulingService schedulingService,
                          WebSocketPushService pushService,
                          ConfigService configService,
                          TimeProvider timeProvider) {
        this.requestRepository = requestRepository;
        this.sessionRepository = sessionRepository;
        this.vehicleService = vehicleService;
        this.pileService = pileService;
        this.queueService = queueService;
        this.sessionService = sessionService;
        this.schedulingService = schedulingService;
        this.pushService = pushService;
        this.configService = configService;
        this.timeProvider = timeProvider;
    }

    /** 提交充电请求 */
    @Transactional
    public ChargingRequest requestCharge(User submitter, Long vehicleId, PileType requestedType, Double requestedKwh) {
        // 充电站全局启停检查
        if (!configService.get().isStationEnabled()) {
            throw new IllegalStateException("充电站已暂停服务，请稍后再试");
        }
        Vehicle vehicle = vehicleService.findById(vehicleId)
                .orElseThrow(() -> new IllegalArgumentException("车辆不存在"));

        if (!vehicle.getOwner().getId().equals(submitter.getId())) {
            throw new IllegalArgumentException("该车辆不属于当前用户");
        }

        // 校验：同一车主不能有多个未完成请求
        long activeCount = requestRepository.countBySubmitterIdAndStatusIn(
                submitter.getId(),
                List.of(RequestStatus.PENDING, RequestStatus.QUEUED,
                        RequestStatus.ASSIGNED, RequestStatus.IN_PROGRESS));
        if (activeCount > 0) {
            throw new IllegalStateException("您已有进行中的充电请求，请先完成或取消");
        }

        ChargingRequest req = new ChargingRequest();
        req.setRequestNumber(generateRequestNumber());
        req.setRequestedPileType(requestedType);
        req.setRequestedKwh(requestedKwh);
        req.setStatus(RequestStatus.PENDING);
        req.setSubmitter(submitter);
        req.setVehicle(vehicle);
        return requestRepository.save(req);
    }

    /** 取消请求 */
    @Transactional
    public void cancelRequest(Long requestId, User submitter) {
        ChargingRequest req = requestRepository.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("请求不存在"));

        if (!req.getSubmitter().getId().equals(submitter.getId())) {
            throw new IllegalArgumentException("无权取消他人的请求");
        }
        if (req.getStatus() == RequestStatus.COMPLETED) {
            throw new IllegalStateException("请求已完成，无法取消");
        }
        if (req.getStatus() == RequestStatus.CANCELLED) {
            throw new IllegalStateException("请求已取消");
        }

        // 充电中 → 先结束会话（生成账单、释放桩、触发调度）
        if (req.getStatus() == RequestStatus.IN_PROGRESS && req.getSession() != null) {
            sessionService.endCharging(req.getSession().getId(), "用户取消充电");
        }

        // 若处于排队中，从队列移除
        if (req.getStatus() == RequestStatus.QUEUED) {
            queueService.cancelQueuing(req.getId());
        }

        // 若处于等待到场（IN_PROGRESS 但无会话），释放桩并触发下一次调度
        if (req.getStatus() == RequestStatus.IN_PROGRESS && req.getSession() == null) {
            if (req.getAssignedPile() != null) {
                pileService.markAvailable(req.getAssignedPile().getId());
                schedulingService.triggerNextAssignment(req.getAssignedPile());
            }
        }

        req.setStatus(RequestStatus.CANCELLED);
        requestRepository.save(req);
    }

    /** 修改充电模式 — 仅等候区可改，重新分配排队号码 */
    @Transactional
    public ChargingRequest modifyMode(Long requestId, User submitter, PileType newType) {
        ChargingRequest req = requestRepository.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("请求不存在"));

        if (!req.getSubmitter().getId().equals(submitter.getId())) {
            throw new IllegalArgumentException("无权修改他人的请求");
        }

        if (req.getStatus() != RequestStatus.QUEUED) {
            if (req.getStatus() == RequestStatus.IN_PROGRESS && req.getRequestedPileType() == newType) {
                return req;
            }
            throw new IllegalStateException("仅等候区可修改充电模式，当前状态：" + req.getStatus());
        }

        // 从当前等候区移除
        queueService.leaveSharedWaiting(requestId);

        // 更改模式并重新入队（生成新的 F/T 编号）
        req.setRequestedPileType(newType);
        queueService.enterSharedWaiting(req);

        log.info("请求 {} 修改充电模式为 {}，新排队号 {}", req.getRequestNumber(), newType, req.getQueueNumber());
        return req;
    }

    /** 修改请求充电量 — 等候区/已分配可改，排队号码不变 */
    @Transactional
    public ChargingRequest modifyRequestedKwh(Long requestId, User submitter, Double newKwh) {
        ChargingRequest req = requestRepository.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("请求不存在"));

        if (!req.getSubmitter().getId().equals(submitter.getId())) {
            throw new IllegalArgumentException("无权修改他人的请求");
        }

        if (req.getStatus() != RequestStatus.QUEUED && req.getStatus() != RequestStatus.ASSIGNED
                && req.getStatus() != RequestStatus.IN_PROGRESS) {
            throw new IllegalStateException("仅等候区/充电中可修改充电量，当前状态：" + req.getStatus());
        }

        if (newKwh == null || newKwh <= 0) {
            throw new IllegalArgumentException("充电量必须大于 0");
        }

        req.setRequestedKwh(newKwh);
        // 排队号码不变，重新估算等待时间
        PileType type = req.getRequestedPileType();
        int waitPerPosition = type == PileType.FAST ? 5 : 15;
        req.setEstimatedWaitMinutes(waitPerPosition);
        requestRepository.save(req);

        log.info("请求 {} 修改充电量为 {} kWh，排队号不变", req.getRequestNumber(), newKwh);
        return req;
    }

    /** 用户主动结束充电 */
    @Transactional
    public void endCharging(Long requestId, User submitter) {
        ChargingRequest req = requestRepository.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("请求不存在"));

        if (!req.getSubmitter().getId().equals(submitter.getId())) {
            throw new IllegalArgumentException("无权结束他人的充电");
        }

        if (req.getStatus() != RequestStatus.IN_PROGRESS) {
            throw new IllegalStateException("当前不在充电中，无法结束");
        }

        // 找到活跃会话并终止
        ChargingSession activeSession = sessionRepository.findByRequestId(requestId)
                .filter(s -> s.getStatus() == SessionStatus.CHARGING)
                .orElseThrow(() -> new IllegalStateException("未找到进行中的充电会话"));

        sessionService.terminateSession(activeSession.getId());
        log.info("用户 {} 主动结束充电：请求 {}", submitter.getUsername(), req.getRequestNumber());
    }

    public Optional<ChargingRequest> findById(Long id) {
        return requestRepository.findById(id);
    }

    public List<ChargingRequest> findBySubmitter(Long submitterId) {
        return requestRepository.findBySubmitterId(submitterId);
    }

    public List<ChargingRequest> findPendingByType(PileType type) {
        return requestRepository.findByRequestedPileTypeAndStatus(type, RequestStatus.PENDING);
    }

    /** 更新请求状态 */
    @Transactional
    public void updateStatus(Long requestId, RequestStatus status) {
        requestRepository.findById(requestId).ifPresent(r -> {
            r.setStatus(status);
            requestRepository.save(r);
        });
    }

    /** 分配充电桩给请求 */
    @Transactional
    public void assignPile(Long requestId, ChargingPile pile, String queueNumber) {
        requestRepository.findById(requestId).ifPresent(r -> {
            r.setAssignedPile(pile);
            r.setAssignedAt(timeProvider.getNow());
            r.setStatus(RequestStatus.ASSIGNED);
            r.setQueueNumber(queueNumber);
            requestRepository.save(r);
        });
    }

    @Transactional
    public ChargingRequest save(ChargingRequest request) {
        return requestRepository.save(request);
    }

    private String generateRequestNumber() {
        String date = timeProvider.getNow().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        long count = requestRepository.count() + 1;
        return String.format("REQ-%s-%04d", date, count);
    }
}
