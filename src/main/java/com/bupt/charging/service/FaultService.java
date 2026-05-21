package com.bupt.charging.service;

import com.bupt.charging.config.TimeProvider;
import com.bupt.charging.config.WebSocketPushService;
import com.bupt.charging.entity.*;
import com.bupt.charging.repository.FaultRecordRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 故障处理服务 — UC_08 故障处理（确认制）
 * <p>
 * 流程：
 * 1. 用户/管理员上报故障 → PENDING（只创建记录，不影响桩和充电）
 * 2. 管理员确认故障 → CONFIRMED（标记桩 FAULT + 中断充电 + 转移排队）
 * 3. 管理员驳回故障 → REJECTED（记录驳回原因，不影响桩）
 * 4. 管理员解决故障 → RESOLVED（恢复桩 + 重调度）
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class FaultService {

    private final FaultRecordRepository faultRecordRepository;
    private final PileService pileService;
    private final SessionService sessionService;
    private final QueueService queueService;
    private final SchedulingService schedulingService;
    private final WebSocketPushService pushService;
    private final TimeProvider timeProvider;

    /** 报告故障 — 仅创建 PENDING 记录，不影响桩 */
    public FaultRecord reportFault(Long pileId, String description, User reportedBy) {
        ChargingPile pile = pileService.findById(pileId)
                .orElseThrow(() -> new IllegalArgumentException("充电桩不存在"));

        // 创建故障记录（PENDING 状态，不修改桩状态）
        FaultRecord record = new FaultRecord();
        record.setPile(pile);
        record.setReportedAt(timeProvider.getNow());
        record.setDescription(description);
        record.setResolved(false);
        record.setStatus(FaultStatus.PENDING);
        record.setReportedBy(reportedBy);
        FaultRecord saved = faultRecordRepository.save(record);

        log.warn("桩 {} 收到故障报告（待确认）：{}", pile.getPileNumber(), description);
        return saved;
    }

    /** 管理员确认故障：标记桩 FAULT + 中断活跃会话 + 转移排队 */
    public void confirmFault(Long faultId) {
        FaultRecord record = faultRecordRepository.findById(faultId)
                .orElseThrow(() -> new IllegalArgumentException("故障记录不存在"));

        if (record.getStatus() != FaultStatus.PENDING) {
            throw new IllegalStateException("只有待确认的故障才能确认，当前状态：" + record.getStatus());
        }

        ChargingPile pile = record.getPile();

        // 标记桩为故障
        pileService.markFault(pile.getId());

        // 中断该桩上正在进行的充电会话
        sessionService.findActiveByPile(pile.getId()).ifPresent(session -> {
            sessionService.interruptSession(session.getId(),
                    "充电桩 " + pile.getPileNumber() + " 发生故障（管理员已确认）：" + record.getDescription());
        });

        // 故障时间顺序调度 §7b：合并同类型所有未充电车辆，按排队号重新排序后分配
        scheduleFaultTimeOrder(pile);

        // 更新故障记录
        record.setStatus(FaultStatus.CONFIRMED);
        record.setResolved(false);
        faultRecordRepository.save(record);

        // WebSocket 推送
        pushService.pushPileStatus(pileService.findById(pile.getId()).orElse(null));
        pushService.pushAllPiles(pileService.listAll());

        log.warn("桩 {} 故障已确认，桩已标记 FAULT", pile.getPileNumber());
    }

    /** 管理员驳回故障：标记为误报，不影响桩 */
    public void rejectFault(Long faultId, String reason) {
        FaultRecord record = faultRecordRepository.findById(faultId)
                .orElseThrow(() -> new IllegalArgumentException("故障记录不存在"));

        if (record.getStatus() != FaultStatus.PENDING) {
            throw new IllegalStateException("只有待确认的故障才能驳回，当前状态：" + record.getStatus());
        }

        record.setStatus(FaultStatus.REJECTED);
        record.setRejectReason(reason);
        record.setResolved(false);
        faultRecordRepository.save(record);

        log.info("桩 {} 故障报告已被驳回：{}", record.getPile().getPileNumber(), reason);
    }

    /** 解决故障：恢复桩状态（仅 CONFIRMED 可解决） */
    public void resolveFault(Long faultId) {
        FaultRecord record = faultRecordRepository.findById(faultId)
                .orElseThrow(() -> new IllegalArgumentException("故障记录不存在"));

        if (record.getStatus() == FaultStatus.RESOLVED) {
            throw new IllegalStateException("该故障已解决");
        }
        if (record.getStatus() != FaultStatus.CONFIRMED) {
            throw new IllegalStateException("只有已确认的故障才能解决，当前状态：" + record.getStatus());
        }

        record.setResolved(true);
        record.setStatus(FaultStatus.RESOLVED);
        record.setResolvedAt(timeProvider.getNow());
        faultRecordRepository.save(record);

        // 恢复桩状态为空闲
        pileService.markAvailable(record.getPile().getId());

        // 🔧 故障恢复重调度：若其他同类型桩有排队车，进行合并重调度
        scheduleFaultRecovery(record.getPile());

        // WebSocket 推送
        pushService.pushPileStatus(pileService.findById(record.getPile().getId()).orElse(null));
        pushService.pushAllPiles(pileService.listAll());

        log.info("桩 {} 故障已解决，恢复可用", record.getPile().getPileNumber());
    }

    /** 查未解决的故障（待确认 + 已确认） */
    public List<FaultRecord> findUnresolved() {
        return faultRecordRepository.findByStatusIn(
                List.of(FaultStatus.PENDING, FaultStatus.CONFIRMED));
    }

    public Optional<FaultRecord> findById(Long id) {
        return faultRecordRepository.findById(id);
    }

    public List<FaultRecord> findByPile(Long pileId) {
        return faultRecordRepository.findByPileIdOrderByReportedAtDesc(pileId);
    }

    /** 全部故障记录（按时间倒序） */
    public List<FaultRecord> findAll() {
        return faultRecordRepository.findAllByOrderByReportedAtDesc();
    }

    // ==================== 故障调度 §7 — 时间顺序调度 ====================

    /**
     * 故障时间顺序调度 §7b：
     * 暂停共享等候区叫号，将故障桩队列 + 同类型其它桩中未充电车辆 + 共享等候区车辆
     * 合为一组，按排队号码先后顺序重新调度。
     */
    private void scheduleFaultTimeOrder(ChargingPile faultPile) {
        PileType type = faultPile.getType();
        List<ChargingPile> sameTypePiles = pileService.listAll().stream()
                .filter(p -> p.getType() == type)
                .toList();

        // 1. 收集所有未充电车辆及其排队号
        List<QueueEntry> allVehicles = new ArrayList<>();

        // 1a. 故障桩队列
        for (PileQueue pq : queueService.getPileQueue(faultPile.getId())) {
            if (pq.getRequest().getStatus() != RequestStatus.IN_PROGRESS) {
                allVehicles.add(new QueueEntry(pq.getRequest(), pq.getRequest().getQueueNumber()));
            }
        }

        // 1b. 其他同类型桩中尚未充电的车辆
        for (ChargingPile pile : sameTypePiles) {
            if (pile.getId().equals(faultPile.getId())) continue;
            for (PileQueue pq : queueService.getPileQueue(pile.getId())) {
                if (pq.getRequest().getStatus() != RequestStatus.IN_PROGRESS) {
                    allVehicles.add(new QueueEntry(pq.getRequest(), pq.getRequest().getQueueNumber()));
                }
            }
        }

        // 1c. 共享等候区车辆
        for (ChargingRequest req : queueService.getSharedWaiting(type)) {
            allVehicles.add(new QueueEntry(req, req.getQueueNumber()));
        }

        if (allVehicles.isEmpty()) {
            log.info("时间顺序调度：无需要调度的车辆");
            return;
        }

        log.info("时间顺序调度启动：桩 {} 故障，收集 {} 辆未充电车辆进行重排",
                faultPile.getPileNumber(), allVehicles.size());

        // 2. 按排队号码排序（F1 < F2 < ... < T1 < T2 < ...）
        allVehicles.sort(Comparator.comparing(e -> extractQueueSortKey(e.queueNumber)));

        // 3. 清空所有车辆当前排队位置
        for (QueueEntry entry : allVehicles) {
            queueService.cancelQueuing(entry.request.getId());
        }

        // 4. 按排序后顺序重新进入共享等候区
        for (QueueEntry entry : allVehicles) {
            entry.request.setStatus(RequestStatus.QUEUED);
            entry.request.setAssignedPile(null);
            entry.request.setQueueNumber(null);
            queueService.enterSharedWaiting(entry.request);
        }

        // 5. 批量调度全部车辆
        schedulingService.scheduleAllFromShared(type);

        pushService.pushAllPiles(pileService.listAll());
        log.info("时间顺序调度完成：{} 辆已按排队号重排分配", allVehicles.size());
    }

    /**
     * 故障恢复重调度 §7c：
     * 故障恢复后，若其它同类型充电桩中尚有车辆排队，将其合为一组，
     * 按排队号码先后顺序重新调度（含恢复的桩）。
     */
    private void scheduleFaultRecovery(ChargingPile recoveredPile) {
        PileType type = recoveredPile.getType();

        // 检查是否有可重排的车辆
        List<ChargingPile> sameTypePiles = pileService.listAll().stream()
                .filter(p -> p.getType() == type)
                .toList();

        // 收集所有同类型桩中尚未充电的车辆 + 共享等候区车辆
        List<QueueEntry> allVehicles = new ArrayList<>();
        boolean hasOthers = false;

        for (ChargingPile pile : sameTypePiles) {
            for (PileQueue pq : queueService.getPileQueue(pile.getId())) {
                if (pq.getRequest().getStatus() != RequestStatus.IN_PROGRESS) {
                    allVehicles.add(new QueueEntry(pq.getRequest(), pq.getRequest().getQueueNumber()));
                    if (!pile.getId().equals(recoveredPile.getId())) {
                        hasOthers = true;
                    }
                }
            }
        }
        for (ChargingRequest req : queueService.getSharedWaiting(type)) {
            allVehicles.add(new QueueEntry(req, req.getQueueNumber()));
        }

        // 仅当其他桩有排队车辆时才执行重排
        if (!hasOthers || allVehicles.isEmpty()) {
            log.info("故障恢复：同类型其他桩无排队车辆，直接拉取共享等候区");
            schedulingService.scheduleAllFromShared(type);
            pushService.pushAllPiles(pileService.listAll());
            log.info("故障恢复重调度完成：桩 {} 已恢复", recoveredPile.getPileNumber());
            return;
        }

        log.info("故障恢复重调度启动：桩 {} 恢复，{} 辆未充电车辆合并重排",
                recoveredPile.getPileNumber(), allVehicles.size());

        // 按排队号码排序
        allVehicles.sort(Comparator.comparing(e -> extractQueueSortKey(e.queueNumber)));

        // 清空当前位置
        for (QueueEntry entry : allVehicles) {
            queueService.cancelQueuing(entry.request.getId());
        }

        // 按顺序重新进入共享等候区
        for (QueueEntry entry : allVehicles) {
            entry.request.setStatus(RequestStatus.QUEUED);
            entry.request.setAssignedPile(null);
            entry.request.setQueueNumber(null);
            queueService.enterSharedWaiting(entry.request);
        }

        // 批量调度
        schedulingService.scheduleAllFromShared(type);

        pushService.pushAllPiles(pileService.listAll());
        log.info("故障恢复重调度完成：桩 {} 恢复，{} 辆已重排分配",
                recoveredPile.getPileNumber(), allVehicles.size());
    }

    // ==================== 内部辅助 ====================

    /** 排队号码排序键：F1 → "F_001", T12 → "T_012" */
    private String extractQueueSortKey(String queueNumber) {
        if (queueNumber == null || queueNumber.isEmpty()) return "Z_999";
        String prefix = queueNumber.replaceAll("[0-9]", "");
        String numPart = queueNumber.replaceAll("[^0-9]", "");
        int num = 0;
        try { num = Integer.parseInt(numPart); } catch (NumberFormatException ignored) {}
        return prefix + "_" + String.format("%03d", num);
    }

    /** 临时持有车辆+排队号 */
    private static class QueueEntry {
        final ChargingRequest request;
        final String queueNumber;
        QueueEntry(ChargingRequest request, String queueNumber) {
            this.request = request;
            this.queueNumber = queueNumber;
        }
    }
}
