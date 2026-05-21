package com.bupt.charging.service;

import com.bupt.charging.config.WebSocketPushService;
import com.bupt.charging.entity.*;
import com.bupt.charging.repository.QueueEntryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 队列管理服务 — UC_03 分配充电桩或队列号、UC_04 管理多级队列
 * 快充队列与慢充队列分开独立管理
 */
@Service
@RequiredArgsConstructor
@Transactional
public class QueueService {

    private final QueueEntryRepository queueEntryRepository;
    private final WebSocketPushService pushService;

    /** 入队：将请求加入对应类型的队列末尾 */
    public QueueEntry enqueue(ChargingRequest request) {
        PileType queueType = request.getRequestedPileType();
        long currentSize = queueEntryRepository.countByQueueType(queueType);
        int position = (int) currentSize + 1;

        QueueEntry entry = new QueueEntry();
        entry.setQueueType(queueType);
        entry.setPosition(position);
        entry.setRequest(request);
        entry.setJoinedAt(LocalDateTime.now());
        // 简单估算：每个位置约等 5 分钟（快充）或 15 分钟（慢充）
        int waitPerPosition = queueType == PileType.FAST ? 5 : 15;
        entry.setEstimatedWaitMinutes(position * waitPerPosition);

        request.setQueueNumber(position);
        request.setStatus(RequestStatus.QUEUED);
        request.setEstimatedWaitMinutes(entry.getEstimatedWaitMinutes());

        QueueEntry saved = queueEntryRepository.save(entry);
        pushService.pushFastQueue(getQueueByType(PileType.FAST));
        pushService.pushSlowQueue(getQueueByType(PileType.SLOW));
        return saved;
    }

    /** 出队：移除队首元素（position=1），其余前移 */
    @Transactional
    public QueueEntry dequeue(PileType queueType) {
        List<QueueEntry> queue = queueEntryRepository
                .findByQueueTypeOrderByPositionAsc(queueType);
        if (queue.isEmpty()) return null;

        QueueEntry head = queue.get(0);
        queueEntryRepository.delete(head);
        queueEntryRepository.shiftPositionsDown(queueType, 1);
        pushService.pushFastQueue(getQueueByType(PileType.FAST));
        pushService.pushSlowQueue(getQueueByType(PileType.SLOW));
        return head;
    }

    /** 按请求 ID 出队（取消时调用） */
    @Transactional
    public void dequeueByRequestId(Long requestId) {
        Optional<QueueEntry> entryOpt = queueEntryRepository.findByRequestId(requestId);
        if (entryOpt.isEmpty()) return;

        QueueEntry entry = entryOpt.get();
        int removedPosition = entry.getPosition();
        PileType qType = entry.getQueueType();
        queueEntryRepository.delete(entry);
        queueEntryRepository.shiftPositionsDown(qType, removedPosition);
        pushService.pushFastQueue(getQueueByType(PileType.FAST));
        pushService.pushSlowQueue(getQueueByType(PileType.SLOW));
    }

    /** 查某队列当前所有人（按位序） */
    public List<QueueEntry> getQueueByType(PileType type) {
        return queueEntryRepository.findByQueueTypeOrderByPositionAsc(type);
    }

    /** 队列当前长度 */
    public long queueSize(PileType type) {
        return queueEntryRepository.countByQueueType(type);
    }

    /** 查队首 */
    public Optional<QueueEntry> peekHead(PileType type) {
        List<QueueEntry> list = queueEntryRepository
                .findByQueueTypeOrderByPositionAsc(type);
        return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
    }

    /** 检查等待区是否已满 */
    public boolean isQueueFull(PileType type, int maxCapacity) {
        return queueEntryRepository.countByQueueType(type) >= maxCapacity;
    }
}
