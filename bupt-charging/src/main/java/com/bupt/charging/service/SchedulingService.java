package com.bupt.charging.service;

import com.bupt.charging.config.WebSocketPushService;
import com.bupt.charging.entity.*;
import com.bupt.charging.repository.ChargingRequestRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 调度服务 — 核心调度算法
 * 将 PENDING 请求纳入队列 → 有空闲桩时从队首分配 → 创建充电会话
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SchedulingService {

    private final PileService pileService;
    private final QueueService queueService;
    private final SessionService sessionService;
    private final RequestService requestService;
    private final ChargingRequestRepository requestRepository;
    private final WebSocketPushService pushService;

    @Value("${charging.waiting-capacity:15}")
    private int waitingCapacity;

    /**
     * 处理一个新提交的请求：尝试直接分配，否则入队
     */
    @Transactional
    public String processNewRequest(ChargingRequest request) {
        PileType type = request.getRequestedPileType();

        // 1. 先看有没有空闲桩
        List<ChargingPile> availablePiles = pileService.findAvailableByType(type);
        if (!availablePiles.isEmpty()) {
            // 有空闲桩，直接分配
            ChargingPile pile = availablePiles.get(0);
            pileService.markOccupied(pile.getId());
            requestService.assignPile(request.getId(), pile, null);
            sessionService.startSession(request, pile);
            // WebSocket 推送
            pushService.pushAllPiles(pileService.listAll());
            pushService.pushPileStatus(pileService.findById(pile.getId()).orElse(null));
            pushService.pushFastQueue(queueService.getQueueByType(PileType.FAST));
            pushService.pushSlowQueue(queueService.getQueueByType(PileType.SLOW));
            log.info("请求 {} 直接分配到桩 {}", request.getRequestNumber(), pile.getPileNumber());
            return "ASSIGNED";
        }

        // 2. 检查等待区容量（两队列共享，合计不超过 waitingCapacity）
        long totalQueued = queueService.queueSize(PileType.FAST) + queueService.queueSize(PileType.SLOW);
        if (totalQueued >= waitingCapacity) {
            throw new IllegalStateException("当前排队已满，请稍后再试");
        }

        // 3. 入队
        queueService.enqueue(request);
        // WebSocket 推送（enqueue 内已推队列，这里补推桩状态保持同步）
        pushService.pushAllPiles(pileService.listAll());
        log.info("请求 {} 进入{}充队列，位置 {}", request.getRequestNumber(),
                type == PileType.FAST ? "快" : "慢",
                request.getQueueNumber());
        return "QUEUED";
    }

    /**
     * 一个充电会话结束后触发：从对应类型队列中取出下一个请求并分配
     */
    @Transactional
    public void triggerNextAssignment(PileType pileType) {
        // 队列中有等待的吗？
        if (queueService.queueSize(pileType) == 0) return;

        // 有对应类型的空闲桩吗？
        if (pileService.countAvailableByType(pileType) == 0) return;

        // 出队
        QueueEntry head = queueService.dequeue(pileType);
        if (head == null) return;

        ChargingRequest nextRequest = head.getRequest();
        List<ChargingPile> available = pileService.findAvailableByType(pileType);

        if (!available.isEmpty()) {
            ChargingPile pile = available.get(0);
            pileService.markOccupied(pile.getId());
            requestService.assignPile(nextRequest.getId(), pile, null);
            sessionService.startSession(nextRequest, pile);
            // WebSocket 推送
            pushService.pushAllPiles(pileService.listAll());
            pushService.pushPileStatus(pileService.findById(pile.getId()).orElse(null));
            pushService.pushFastQueue(queueService.getQueueByType(PileType.FAST));
            pushService.pushSlowQueue(queueService.getQueueByType(PileType.SLOW));
            log.info("队列调度：请求 {} 分配到桩 {}", nextRequest.getRequestNumber(), pile.getPileNumber());
        }
    }

    /**
     * 扫描所有 PENDING 状态的请求并处理
     */
    @Transactional
    public void scanAndProcessPending() {
        for (PileType type : PileType.values()) {
            List<ChargingRequest> pending = requestService.findPendingByType(type);
            for (ChargingRequest req : pending) {
                try {
                    processNewRequest(req);
                } catch (Exception e) {
                    log.warn("处理 PENDING 请求 {} 失败: {}", req.getRequestNumber(), e.getMessage());
                }
            }
        }
    }
}
