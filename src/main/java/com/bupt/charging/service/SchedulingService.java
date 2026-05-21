package com.bupt.charging.service;

import com.bupt.charging.config.TimeProvider;
import com.bupt.charging.config.WebSocketPushService;
import com.bupt.charging.entity.*;
import com.bupt.charging.repository.ChargingRequestRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 调度服务 — 每桩独立队列 + 最小总完成时间算法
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
    private final ConfigService configService;
    private final TimeProvider timeProvider;

    /**
     * 处理新提交的请求：
     * 1. 检查总等候区容量
     * 2. 进入共享等候区（分配 F/T 编号）
     * 3. 尝试调度分配
     */
    @Transactional
    public String processNewRequest(ChargingRequest request) {
        PileType type = request.getRequestedPileType();

        // 检查充电站是否已启停
        if (!configService.get().isStationEnabled()) {
            throw new IllegalStateException("充电站已暂停服务，请联系管理员");
        }

        // 1. 检查等候区容量（共享等候区 + 所有同类型桩队列，合计不超过 maxAvailableSlots）
        int maxSlots = configService.get().getMaxAvailableSlots();
        long sharedSize = queueService.sharedWaitingSize(PileType.FAST)
                        + queueService.sharedWaitingSize(PileType.SLOW);
        long pileQueueTotal = pileService.listAll().stream()
                .mapToLong(p -> queueService.pileQueueSize(p.getId()))
                .sum();
        if (sharedSize + pileQueueTotal >= maxSlots) {
            throw new IllegalStateException("当前排队已满，请稍后再试");
        }

        // 2. 进入共享等候区
        queueService.enterSharedWaiting(request);
        log.info("请求 {} 进入共享等候区，编号 {}", request.getRequestNumber(), request.getQueueNumber());

        // 3. 尝试调度（若 §8b 全量批已触发，则走批量分配）
        ChargingConfig cfg = configService.get();
        if (cfg.isFullBatchEnabled() && isFullBatchReady()) {
            scheduleFullBatch();
        } else {
            tryScheduleFromShared(type);
        }

        pushService.pushAllPiles(pileService.listAll());
        return "QUEUED";
    }

    /**
     * 桩空闲时触发：先看本桩队列有无等待者，无则从共享等候区拉取
     */
    @Transactional
    public void triggerNextAssignment(ChargingPile freedPile) {
        // 先看本桩队列
        if (queueService.pileQueueSize(freedPile.getId()) > 0) {
            PileQueue next = queueService.serveFromPile(freedPile.getId());
            if (next != null) {
                ChargingRequest req = next.getRequest();
                pileService.markOccupied(freedPile.getId());
                req.setCalledAt(timeProvider.getNow());
                req.setStatus(RequestStatus.IN_PROGRESS);
                requestRepository.save(req);
                sessionService.startSession(req, freedPile);
                log.info("桩 {} 从自身队列调度请求 {}", freedPile.getPileNumber(), req.getRequestNumber());
                pushState(freedPile);
                return;
            }
        }

        // 本桩队列空 → 从共享等候区拉取
        tryScheduleFromShared(freedPile.getType());
        pushState(freedPile);

        // §8a 扩展调度：检测多个空闲桩，批量分配
        if (configService.get().isBatchSchedulingEnabled()) {
            scheduleMultiAvailable(freedPile.getType());
        }
    }

    // ==================== 调度算法：最小总完成时间 ====================

    /**
     * 从共享等候区取队首车，遍历同类型所有桩，
     * 计算「等候该桩时间 + 自身充电时间」，选最短的桩分配。
     * 供 FaultService 故障后重新调度调用。
     */
    public void tryScheduleFromShared(PileType type) {
        List<ChargingRequest> shared = queueService.getSharedWaiting(type);
        if (shared.isEmpty()) return;

        // 队首车（最早进入等候区的）
        ChargingRequest firstCar = shared.get(0);

        // 同类型所有可用/可排队的桩
        List<ChargingPile> candidatePiles = pileService.listAll().stream()
                .filter(p -> p.getType() == type)
                .filter(p -> p.getStatus() == PileStatus.AVAILABLE
                          || p.getStatus() == PileStatus.OCCUPIED)
                .toList();

        if (candidatePiles.isEmpty()) return;

        // 计算每桩的总完成时间
        double ownChargeTime = estimateChargeMinutes(type, firstCar.getRequestedKwh());
        ChargingPile bestPile = null;
        double bestTotalTime = Double.MAX_VALUE;

        for (ChargingPile pile : candidatePiles) {
            if (queueService.isPileQueueFull(pile.getId())) continue;

            double waitTime = computeWaitTimeForPile(pile);
            double totalTime = waitTime + ownChargeTime;

            if (totalTime < bestTotalTime) {
                bestTotalTime = totalTime;
                bestPile = pile;
            }
        }

        if (bestPile == null) {
            log.debug("调度 {} 类型：无可用桩队列空位", type);
            return;
        }

        // 分配
        PileQueue entry = queueService.assignToPile(firstCar, bestPile);
        log.info("调度算法：请求 {} → 桩 {}（等候 {}min + 充电 {}min = 总计 {}min）",
                firstCar.getRequestNumber(), bestPile.getPileNumber(),
                String.format("%.1f", bestTotalTime - ownChargeTime),
                String.format("%.1f", ownChargeTime),
                String.format("%.1f", bestTotalTime));

        // 如果该桩正好空闲且队列仅此一车 → 通知车主到场（UC_05）
        if (bestPile.getStatus() == PileStatus.AVAILABLE
                && queueService.pileQueueSize(bestPile.getId()) == 1) {
            PileQueue head = queueService.serveFromPile(bestPile.getId());
            if (head != null) {
                pileService.markOccupied(bestPile.getId());
                firstCar.setCalledAt(timeProvider.getNow());
                firstCar.setStatus(RequestStatus.IN_PROGRESS);
                requestRepository.save(firstCar);
                sessionService.startSession(firstCar, bestPile);
                log.info("桩 {} 空闲，通知车主到场：请求 {}", bestPile.getPileNumber(),
                        firstCar.getRequestNumber());
            }
        }

        pushState(bestPile);
    }

    /**
     * §8a 扩展调度：多空位批量分配
     * 当同类型空闲桩 ≥2 时，将共享等候区车辆与空闲桩做贪心匹配，
     * 每次选「等候+充电总时间」最小的配对，直至无空闲桩或无等候车辆。
     * 不考虑排队先后顺序（FIFO），只追求最小总完成时间。
     */
    @Transactional
    public void scheduleMultiAvailable(PileType type) {
        List<ChargingPile> freePiles = pileService.listAll().stream()
                .filter(p -> p.getType() == type && p.getStatus() == PileStatus.AVAILABLE)
                .filter(p -> queueService.pileQueueSize(p.getId()) == 0)
                .toList();

        if (freePiles.size() < 2) return;

        List<ChargingRequest> waiting = new ArrayList<>(queueService.getSharedWaiting(type));
        if (waiting.isEmpty()) return;

        log.info("§8a 批量调度：{} 类型有 {} 个空闲桩，{} 辆等候车",
                type, freePiles.size(), waiting.size());

        List<ChargingPile> availablePiles = new ArrayList<>(freePiles);
        List<ChargingRequest> remaining = new ArrayList<>(waiting);

        while (!availablePiles.isEmpty() && !remaining.isEmpty()) {
            ChargingPile bestPile = null;
            ChargingRequest bestReq = null;
            double bestTotal = Double.MAX_VALUE;

            for (ChargingPile pile : availablePiles) {
                double waitTime = computeWaitTimeForPile(pile);
                for (ChargingRequest req : remaining) {
                    double chargeTime = req.getRequestedKwh()
                            / (pile.getType() == PileType.FAST ? 30.0 : 10.0) * 60;
                    double total = waitTime + chargeTime;
                    if (total < bestTotal) {
                        bestTotal = total;
                        bestPile = pile;
                        bestReq = req;
                    }
                }
            }

            if (bestPile == null || bestReq == null) break;

            queueService.assignToPile(bestReq, bestPile);
            queueService.leaveSharedWaiting(bestReq.getId());

            PileQueue head = queueService.serveFromPile(bestPile.getId());
            if (head != null) {
                pileService.markOccupied(bestPile.getId());
                bestReq.setCalledAt(timeProvider.getNow());
                bestReq.setStatus(RequestStatus.IN_PROGRESS);
                requestRepository.save(bestReq);
                sessionService.startSession(bestReq, bestPile);
                log.info("§8a 批量调度：请求 {} → 桩 {}（充电 {}min）",
                        bestReq.getRequestNumber(), bestPile.getPileNumber(), String.format("%.1f", bestTotal));
            }

            availablePiles.remove(bestPile);
            remaining.remove(bestReq);
        }

        pushService.pushAllPiles(pileService.listAll());
    }

    // ==================== §8b 全量批量调度 ====================

    /** 判断是否达到全量批触发条件 */
    private boolean isFullBatchReady() {
        long totalQueued = requestRepository.countByStatus(RequestStatus.QUEUED);
        return totalQueued >= configService.get().getFullBatchCapacity();
    }

    /**
     * §8b 全量批量调度 — 最小 makespan（不区分快慢模式与顺序）
     * <p>
     * 当等候车辆数满容量时触发，将所有等候车辆按 LPT 贪心分配到各桩，
     * 目标是最小化同一批次的最大完工时间（makespan）。
     * 分配完成后立即启动充电，无视快慢类型和排队顺序。
     */
    @Transactional
    public void scheduleFullBatch() {
        List<ChargingRequest> allQueued = requestRepository.findByStatus(RequestStatus.QUEUED);
        if (allQueued.isEmpty()) return;

        List<ChargingPile> allPiles = pileService.listAll();
        if (allPiles.isEmpty()) return;

        log.info("§8b 全量批触发：{} 辆等候车，{} 个充电桩", allQueued.size(), allPiles.size());

        // 1. 清空所有车辆当前排队位置
        for (ChargingRequest req : allQueued) {
            queueService.cancelQueuing(req.getId());
        }

        // 2. LPT 贪心：按请求电量降序排列
        allQueued.sort((a, b) -> Double.compare(
                b.getRequestedKwh(), a.getRequestedKwh()));

        // 每桩当前的累计负载（分钟）
        double[] loads = new double[allPiles.size()];
        int[] assignment = new int[allQueued.size()];

        // 3. 对每辆车，选能使该桩完工时间最小的桩
        for (int i = 0; i < allQueued.size(); i++) {
            ChargingRequest req = allQueued.get(i);
            double kwh = req.getRequestedKwh();
            int bestPileIdx = 0;
            double bestFinish = Double.MAX_VALUE;

            for (int j = 0; j < allPiles.size(); j++) {
                double power = allPiles.get(j).getType() == PileType.FAST ? 30.0 : 10.0;
                double chargeTime = kwh / power * 60;  // 分钟
                double finish = loads[j] + chargeTime;
                if (finish < bestFinish) {
                    bestFinish = finish;
                    bestPileIdx = j;
                    loads[bestPileIdx] = finish;
                }
            }
            assignment[i] = bestPileIdx;
        }

        // 4. 分配并启动充电
        int assigned = 0;
        for (int i = 0; i < allQueued.size(); i++) {
            ChargingRequest req = allQueued.get(i);
            ChargingPile pile = allPiles.get(assignment[i]);

            req.setStatus(RequestStatus.QUEUED);
            req.setAssignedPile(null);
            queueService.assignToPile(req, pile);
            req.setQueueNumber(null);

            // 桩空闲 → 直接开始充电
            if (pile.getStatus() == PileStatus.AVAILABLE
                    && queueService.pileQueueSize(pile.getId()) == 1) {
                PileQueue head = queueService.serveFromPile(pile.getId());
                if (head != null) {
                    pileService.markOccupied(pile.getId());
                    req.setCalledAt(timeProvider.getNow());
                    req.setStatus(RequestStatus.IN_PROGRESS);
                    requestRepository.save(req);
                    sessionService.startSession(req, pile);
                    assigned++;
                    log.info("§8b 分配：请求 {} ({}kWh) → 桩 {}（充电 {}min）",
                            req.getRequestNumber(),
                            String.format("%.1f", req.getRequestedKwh()),
                            pile.getPileNumber(),
                            String.format("%.1f", req.getRequestedKwh() / (pile.getType() == PileType.FAST ? 30.0 : 10.0) * 60));
                }
            } else {
                requestRepository.save(req);
                log.info("§8b 排队：请求 {} ({}kWh) → 桩 {}（队列第 {} 位）",
                        req.getRequestNumber(), req.getRequestedKwh(),
                        pile.getPileNumber(), queueService.pileQueueSize(pile.getId()));
            }
        }

        log.info("§8b 全量批完成：{} 辆分配，{} 辆直接充电",
                allQueued.size(), assigned);
        pushService.pushAllPiles(pileService.listAll());
    }

    /**
     * 批量调度：处理共享等候区中全部车辆（循环调度直至无车可分配）
     * 适用场景：故障时间顺序调度 §7b / 故障恢复重调度 §7c — 合并重排后一次处理
     */
    @Transactional
    public void scheduleAllFromShared(PileType type) {
        while (true) {
            List<ChargingRequest> shared = queueService.getSharedWaiting(type);
            if (shared.isEmpty()) break;

            ChargingRequest firstCar = shared.get(0);

            List<ChargingPile> candidatePiles = pileService.listAll().stream()
                    .filter(p -> p.getType() == type)
                    .filter(p -> p.getStatus() == PileStatus.AVAILABLE
                              || p.getStatus() == PileStatus.OCCUPIED)
                    .toList();

        double ownChargeTime = estimateChargeMinutes(type, firstCar.getRequestedKwh());
            ChargingPile bestPile = null;
            double bestTotalTime = Double.MAX_VALUE;

            for (ChargingPile pile : candidatePiles) {
                if (queueService.isPileQueueFull(pile.getId())) continue;
                double waitTime = computeWaitTimeForPile(pile);
                double totalTime = waitTime + ownChargeTime;
                if (totalTime < bestTotalTime) {
                    bestTotalTime = totalTime;
                    bestPile = pile;
                }
            }

            if (bestPile == null) break;

            queueService.assignToPile(firstCar, bestPile);
            log.info("批量调度：请求 {} → 桩 {}（等候 {}min + 充电 {}min = 总计 {}min）",
                    firstCar.getRequestNumber(), bestPile.getPileNumber(),
                    String.format("%.1f", bestTotalTime - ownChargeTime),
                    String.format("%.1f", ownChargeTime),
                    String.format("%.1f", bestTotalTime));

            // 从共享等候区移除
            queueService.leaveSharedWaiting(firstCar.getId());

            // 如果该桩正好空闲且队列仅此一车 → 直接开始充电
            if (bestPile.getStatus() == PileStatus.AVAILABLE
                    && queueService.pileQueueSize(bestPile.getId()) == 1) {
                PileQueue head = queueService.serveFromPile(bestPile.getId());
                if (head != null) {
                    pileService.markOccupied(bestPile.getId());
                    firstCar.setCalledAt(timeProvider.getNow());
                    firstCar.setStatus(RequestStatus.IN_PROGRESS);
                    requestRepository.save(firstCar);
                    sessionService.startSession(firstCar, bestPile);
                    log.info("批量调度→直接充电：请求 {} 在桩 {} 开始充电", firstCar.getRequestNumber(), bestPile.getPileNumber());
                }
            }
        }
    }

    /**
     * 计算某桩的等候时间（分钟）
     * = 该桩当前充电中车辆的剩余时间 + 该桩队列中前面所有车的预估充电时间
     */
    private double computeWaitTimeForPile(ChargingPile pile) {
        double waitTime = 0;

        // 1. 当前充电中车辆的剩余时间
        if (pile.getStatus() == PileStatus.OCCUPIED) {
            List<ChargingRequest> activeReqs = requestRepository.findActiveByPileId(pile.getId());
            for (ChargingRequest req : activeReqs) {
                if (req.getStatus() == RequestStatus.IN_PROGRESS && req.getSession() != null) {
                    ChargingSession session = req.getSession();
                    if (session.getEstimatedEndTime() != null) {
                        long remaining = Duration.between(timeProvider.getNow(), session.getEstimatedEndTime()).toMinutes();
                        if (remaining > 0) waitTime += remaining;
                    }
                }
            }
        }

        // 2. 该桩队列中所有等待车的预估充电时间
        List<PileQueue> pileQueue = queueService.getPileQueue(pile.getId());
        for (PileQueue pq : pileQueue) {
            ChargingRequest r = pq.getRequest();
            waitTime += estimateChargeMinutes(pile.getType(), r != null ? r.getRequestedKwh() : null);
        }

        return waitTime;
    }

    /** 估算单次充电时长（分钟） */
    private double estimateChargeMinutes(PileType type) {
        double defaultKwh = type == PileType.FAST ? 60.0 : 30.0;
        double power = type == PileType.FAST ? 30.0 : 10.0;
        return defaultKwh / power * 60;
    }

    private double estimateChargeMinutes(PileType type, Double kwh) {
        double effectiveKwh = kwh != null ? kwh : (type == PileType.FAST ? 60.0 : 30.0);
        double power = type == PileType.FAST ? 30.0 : 10.0;
        return effectiveKwh / power * 60;
    }

    // ==================== 辅助 ====================

    private void pushState(ChargingPile pile) {
        pushService.pushAllPiles(pileService.listAll());
        pushService.pushPileStatus(pileService.findById(pile.getId()).orElse(null));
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
