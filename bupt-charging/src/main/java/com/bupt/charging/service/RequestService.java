package com.bupt.charging.service;

import com.bupt.charging.config.WebSocketPushService;
import com.bupt.charging.entity.*;
import com.bupt.charging.repository.ChargingRequestRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

/**
 * 充电请求服务 — UC_01 提交充电请求、UC_02 校验请求有效性
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RequestService {

    private final ChargingRequestRepository requestRepository;
    private final VehicleService vehicleService;
    private final PileService pileService;
    private final QueueService queueService;
    private final WebSocketPushService pushService;

    /** 提交充电请求 */
    @Transactional
    public ChargingRequest submitRequest(User submitter, Long vehicleId, PileType requestedType) {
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
        if (req.getStatus() == RequestStatus.IN_PROGRESS ||
            req.getStatus() == RequestStatus.COMPLETED) {
            throw new IllegalStateException("请求已进入充电阶段，无法取消");
        }

        // 若处于排队中，从队列移除
        if (req.getStatus() == RequestStatus.QUEUED) {
            queueService.dequeueByRequestId(req.getId());
        }

        req.setStatus(RequestStatus.CANCELLED);
        requestRepository.save(req);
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
    public void assignPile(Long requestId, ChargingPile pile, Integer queueNumber) {
        requestRepository.findById(requestId).ifPresent(r -> {
            r.setAssignedPile(pile);
            r.setAssignedAt(LocalDateTime.now());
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
        String date = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        long count = requestRepository.count() + 1;
        return String.format("REQ-%s-%04d", date, count);
    }
}
