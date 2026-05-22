package com.bupt.charging.service;

import com.bupt.charging.config.TimeProvider;
import com.bupt.charging.config.WebSocketPushService;
import com.bupt.charging.entity.*;
import com.bupt.charging.repository.ChargingRequestRepository;
import com.bupt.charging.repository.PileQueueRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * 队列管理服务 — 共享等候区 + 每桩独立队列
 * <p>
 * 共享等候区：ChargingRequest 状态 QUEUED，分配 F1/F2…（快充）或 T1/T2…（慢充）编号，不指定桩。
 * 每桩队列：PileQueue 实体，每桩最多容纳 M 辆车。
 * 叫号时由调度算法决定去哪个桩。
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class QueueService {

    private final PileQueueRepository pileQueueRepository;
    private final ChargingRequestRepository requestRepository;
    private final WebSocketPushService pushService;
    private final ConfigService configService;
    private final TimeProvider timeProvider;
    private final PileService pileService;
    private final SessionService sessionService;

    // ==================== 共享等候区 ====================

    /** 进入共享等候区：分配 F/T 编号 */
    public void enterSharedWaiting(ChargingRequest request) {
        PileType type = request.getRequestedPileType();
        String prefix = type == PileType.FAST ? "F" : "T";

        // 检查共享等候区容量上限
        long totalInShared = requestRepository.countByRequestedPileTypeAndStatus(PileType.FAST, RequestStatus.QUEUED)
                           + requestRepository.countByRequestedPileTypeAndStatus(PileType.SLOW, RequestStatus.QUEUED);
        int capacity = configService.get().getSharedWaitingCapacity();
        if (totalInShared >= capacity) {
            throw new IllegalStateException("共享等候区已满（容量 " + capacity + "），请稍后再试");
        }

        // 统计同类型在等候区的车数（按 queueNumber 最大值推算）
        long count = requestRepository.countByRequestedPileTypeAndStatus(type, RequestStatus.QUEUED);
        int position = (int) count + 1;

        request.setQueueNumber(prefix + position);
        request.setStatus(RequestStatus.QUEUED);
        request.setEstimatedWaitMinutes(estimateSharedWait(type, position));
        requestRepository.save(request);

        pushQueues();
    }

    /** 离开共享等候区（取消或被分配到桩时调用） */
    public void leaveSharedWaiting(Long requestId) {
        requestRepository.findById(requestId).ifPresent(req -> {
            if (req.getStatus() == RequestStatus.QUEUED) {
                // 不调整其他等候车的编号（自然空洞，调度时按创建时间取最早）
                req.setQueueNumber(null);
                req.setEstimatedWaitMinutes(null);
                requestRepository.save(req);
            }
        });
        pushQueues();
    }

    /** 获取共享等候区中某类型的全部请求（按创建时间升序，最早的在最前） */
    public List<ChargingRequest> getQueue(PileType type) {
        return requestRepository.findByRequestedPileTypeAndStatus(type, RequestStatus.QUEUED)
                .stream()
                .sorted(Comparator.comparing(ChargingRequest::getCreatedAt))
                .toList();
    }

    /** 共享等候区中某类型的人数 */
    public long getQueueSize(PileType type) {
        return requestRepository.countByRequestedPileTypeAndStatus(type, RequestStatus.QUEUED);
    }

    /** 计算某请求前方等待车辆数（同类型） */
    @Transactional(readOnly = true)
    public long countAhead(Long requestId) {
        ChargingRequest req = requestRepository.findById(requestId).orElse(null);
        if (req == null || req.getStatus() != RequestStatus.QUEUED) return 0;

        PileType type = req.getRequestedPileType();
        // 统计同类型中创建时间早于本请求的排队请求数
        return requestRepository.findByRequestedPileTypeAndStatus(type, RequestStatus.QUEUED)
                .stream()
                .filter(r -> r.getCreatedAt() != null && req.getCreatedAt() != null
                        && r.getCreatedAt().isBefore(req.getCreatedAt()))
                .count();
    }

    /** 取消排队（从共享等候区或桩队列中移除） */
    @Transactional
    public void cancelQueuing(Long requestId) {
        // 先从桩队列中找
        Optional<PileQueue> pqOpt = pileQueueRepository.findByRequestId(requestId);
        if (pqOpt.isPresent()) {
            removeFromPileQueue(pqOpt.get());
            return;
        }
        // 再尝试共享等候区
        leaveSharedWaiting(requestId);
    }

    // ==================== 每桩队列 ====================

    /** 将请求分配到指定桩的队列末尾 */
    public PileQueue assignToPile(ChargingRequest request, ChargingPile pile) {
        long currentSize = pileQueueRepository.countByPileId(pile.getId());
        int position = (int) currentSize + 1;

        PileQueue pq = new PileQueue();
        pq.setPile(pile);
        pq.setPosition(position);
        pq.setRequest(request);
        pq.setJoinedAt(timeProvider.getNow());
        pq.setEstimatedWaitMinutes(estimatePileWait(pile.getId(), position));

        // 从共享等候区移除
        leaveSharedWaiting(request.getId());

        // 更新请求状态
        request.setStatus(RequestStatus.ASSIGNED);
        request.setAssignedPile(pile);
        request.setAssignedAt(timeProvider.getNow());
        request.setEstimatedWaitMinutes(pq.getEstimatedWaitMinutes());
        requestRepository.save(request);

        PileQueue saved = pileQueueRepository.save(pq);
        pushQueues();
        return saved;
    }

    /** 从桩队列中取出队首（桩空闲时调用） */
    public PileQueue serveFromPile(Long pileId) {
        List<PileQueue> queue = pileQueueRepository.findByPileIdOrderByPositionAsc(pileId);
        if (queue.isEmpty()) return null;

        PileQueue head = queue.get(0);
        removeFromPileQueue(head);
        return head;
    }

    /** 获取某桩的队列 */
    public List<PileQueue> getPileQueue(Long pileId) {
        return pileQueueRepository.findByPileIdOrderByPositionAsc(pileId);
    }

    /** 某桩队列当前人数 */
    public long pileQueueSize(Long pileId) {
        return pileQueueRepository.countByPileId(pileId);
    }

    /** 某桩队列是否已满 */
    public boolean isPileQueueFull(Long pileId) {
        return pileQueueRepository.countByPileId(pileId) >= configService.get().getMaxQueuePerPile();
    }

    /** 某桩队列是否有空位 */
    public boolean hasPileQueueSlot(Long pileId) {
        return pileQueueRepository.countByPileId(pileId) < configService.get().getMaxQueuePerPile();
    }

    // ==================== 内部方法 ====================

    private void removeFromPileQueue(PileQueue entry) {
        Long pileId = entry.getPile().getId();
        int removedPos = entry.getPosition();
        pileQueueRepository.delete(entry);
        pileQueueRepository.shiftPositionsDown(pileId, removedPos);
        pushQueues();
    }

    /** 预估共享等候区等待时间（分钟） */
    private int estimateSharedWait(PileType type, int position) {
        double powerKw = type == PileType.FAST ? 30.0 : 10.0;
        List<ChargingRequest> shared = getQueue(type);
        double totalWait = 0;
        for (int i = 0; i < position - 1 && i < shared.size(); i++) {
            double kwh = shared.get(i).getRequestedKwh() != null ? shared.get(i).getRequestedKwh() : 60;
            totalWait += kwh / powerKw * 60;
        }
        return Math.max(1, (int) Math.ceil(totalWait));
    }

    /** 预估某桩队列中某位置的等待时间 */
    private int estimatePileWait(Long pileId, int position) {
        List<PileQueue> queue = pileQueueRepository.findByPileIdOrderByPositionAsc(pileId);
        if (queue.isEmpty() || position <= 0) return 0;

        ChargingPile pile = queue.get(0).getPile();
        double powerKw = pile.getType() == PileType.FAST ? 30.0 : 10.0;
        double totalWait = 0;

        // 当前充电中的车剩余时间
        ChargingPile p = pileService.findById(pileId).orElse(null);
        if (p != null && p.getStatus() == PileStatus.OCCUPIED) {
            var activeSession = sessionService.findActiveByPile(pileId);
            if (activeSession.isPresent()) {
                long elapsed = Duration.between(activeSession.get().getStartTime(), timeProvider.getNow()).toMinutes();
                double chargedKwh = elapsed / 60.0 * powerKw;
                Double target = activeSession.get().getRequest() != null
                        ? activeSession.get().getRequest().getRequestedKwh() : null;
                if (target != null && chargedKwh < target) {
                    totalWait += (target - chargedKwh) / powerKw * 60;
                }
            }
        }

        // 排队中的每辆车的充电时间
        for (int i = 0; i < position - 1 && i < queue.size(); i++) {
            ChargingRequest req = queue.get(i).getRequest();
            double kwh = req.getRequestedKwh() != null ? req.getRequestedKwh() : 60;
            totalWait += kwh / powerKw * 60;
        }

        return Math.max(1, (int) Math.ceil(totalWait));
    }

    /** 推送队列状态变更 */
    private void pushQueues() {
        pushService.pushFastQueue(getQueue(PileType.FAST));
        pushService.pushSlowQueue(getQueue(PileType.SLOW));
    }

    // ==================== UC_09 管理员协调排队 ====================

    /**
     * 管理员调整排队序号
     * 将指定请求在共享等候区中移动到目标位置（0-based）
     */
    @Transactional
    public void reorderInSharedWaiting(Long requestId, int targetPosition) {
        ChargingRequest req = requestRepository.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("请求不存在"));
        if (req.getStatus() != RequestStatus.QUEUED) {
            throw new IllegalStateException("仅排队中的请求可调整顺序");
        }

        List<ChargingRequest> waiting = getQueue(req.getRequestedPileType());
        int currentIdx = -1;
        for (int i = 0; i < waiting.size(); i++) {
            if (waiting.get(i).getId().equals(requestId)) {
                currentIdx = i;
                break;
            }
        }
        if (currentIdx < 0) return;

        // 移除并插入到目标位置
        ChargingRequest moved = waiting.remove(currentIdx);
        int insertAt = Math.min(targetPosition, waiting.size());
        waiting.add(insertAt, moved);

        // 更新所有请求的创建时间来模拟重新排序（使用纳秒差异保证顺序）
        LocalDateTime base = timeProvider.getNow();
        for (int i = 0; i < waiting.size(); i++) {
            waiting.get(i).setCreatedAt(base.minusNanos((long)(waiting.size() - i) * 1000));
            requestRepository.save(waiting.get(i));
        }

        pushQueues();
        log.info("管理员调整排队：请求 {} 移至位置 {}", requestId, insertAt + 1);
    }

    /**
     * 管理员调整桩队列顺序
     * 将指定桩队列中的请求移至目标位置（0-based）
     */
    @Transactional
    public void reorderInPileQueue(Long requestId, int targetPosition) {
        Optional<PileQueue> pqOpt = pileQueueRepository.findByRequestId(requestId);
        if (pqOpt.isEmpty()) {
            throw new IllegalArgumentException("请求不在桩队列中");
        }

        PileQueue entry = pqOpt.get();
        Long pileId = entry.getPile().getId();
        List<PileQueue> queue = pileQueueRepository.findByPileIdOrderByPositionAsc(pileId);

        // 移除当前并调整其他位置
        int currentPos = entry.getPosition();
        for (PileQueue pq : queue) {
            if (pq.getPosition() > currentPos) {
                pq.setPosition(pq.getPosition() - 1);
            }
        }

        // 插入到目标位置
        int target = Math.min(targetPosition + 1, queue.size()); // 1-based position
        for (PileQueue pq : queue) {
            if (!pq.getRequest().getId().equals(requestId) && pq.getPosition() >= target) {
                pq.setPosition(pq.getPosition() + 1);
            }
        }
        entry.setPosition(target);
        pileQueueRepository.saveAll(queue);
        pileQueueRepository.save(entry);

        pushQueues();
        log.info("管理员调整桩队列：请求 {} 移至桩 {} 位置 {}", requestId, pileId, target);
    }
}
