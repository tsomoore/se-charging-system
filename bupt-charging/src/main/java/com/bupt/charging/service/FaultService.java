package com.bupt.charging.service;

import com.bupt.charging.config.WebSocketPushService;
import com.bupt.charging.entity.*;
import com.bupt.charging.repository.FaultRecordRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 故障处理服务 — UC_08 故障处理
 * 发现故障 → 标记桩为 FAULT → 记录 FaultRecord → 中断该桩活跃会话
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class FaultService {

    private final FaultRecordRepository faultRecordRepository;
    private final PileService pileService;
    private final SessionService sessionService;
    private final WebSocketPushService pushService;

    /** 报告故障 */
    public FaultRecord reportFault(Long pileId, String description, User reportedBy) {
        ChargingPile pile = pileService.findById(pileId)
                .orElseThrow(() -> new IllegalArgumentException("充电桩不存在"));

        // 标记桩为故障
        pileService.markFault(pileId);

        // 创建故障记录
        FaultRecord record = new FaultRecord();
        record.setPile(pile);
        record.setReportedAt(LocalDateTime.now());
        record.setDescription(description);
        record.setResolved(false);
        record.setReportedBy(reportedBy);
        FaultRecord saved = faultRecordRepository.save(record);

        // 中断该桩上正在进行的充电会话
        sessionService.findActiveByPile(pileId).ifPresent(session -> {
            sessionService.interruptSession(session.getId(),
                    "充电桩 " + pile.getPileNumber() + " 发生故障：" + description);
        });

        // WebSocket 推送
        pushService.pushPileStatus(pileService.findById(pileId).orElse(null));
        pushService.pushAllPiles(pileService.listAll());

        log.warn("桩 {} 报告故障：{}", pile.getPileNumber(), description);
        return saved;
    }

    /** 解决故障：恢复桩状态 */
    public void resolveFault(Long faultId) {
        FaultRecord record = faultRecordRepository.findById(faultId)
                .orElseThrow(() -> new IllegalArgumentException("故障记录不存在"));

        if (record.getResolved()) {
            throw new IllegalStateException("该故障已解决");
        }

        record.setResolved(true);
        record.setResolvedAt(LocalDateTime.now());
        faultRecordRepository.save(record);

        // 恢复桩状态为空闲
        pileService.markAvailable(record.getPile().getId());

        // WebSocket 推送
        pushService.pushPileStatus(pileService.findById(record.getPile().getId()).orElse(null));
        pushService.pushAllPiles(pileService.listAll());

        log.info("桩 {} 故障已解决，恢复可用", record.getPile().getPileNumber());
    }

    public List<FaultRecord> findUnresolved() {
        return faultRecordRepository.findByResolvedFalse();
    }

    public List<FaultRecord> findByPile(Long pileId) {
        return faultRecordRepository.findByPileIdOrderByReportedAtDesc(pileId);
    }
}
