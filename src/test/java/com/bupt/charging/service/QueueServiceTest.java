package com.bupt.charging.service;

import com.bupt.charging.entity.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

/**
 * QueueService 单元测试 — 共享等候区 + 每桩队列
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("QueueService — 队列管理")
class QueueServiceTest {

    @Mock private com.bupt.charging.repository.PileQueueRepository pileQueueRepository;
    @Mock private com.bupt.charging.repository.ChargingRequestRepository requestRepository;
    @Mock private com.bupt.charging.config.WebSocketPushService pushService;
    @Mock private ConfigService configService;

    @InjectMocks
    private QueueService queueService;

    private ChargingRequest fastRequest;
    private ChargingRequest slowRequest;
    private ChargingPile fastPile;
    private ChargingConfig chargingConfig;

    @BeforeEach
    void setUp() {
        chargingConfig = new ChargingConfig();
        chargingConfig.setSharedWaitingCapacity(50);
        chargingConfig.setMaxQueuePerPile(5);
        lenient().when(configService.get()).thenReturn(chargingConfig);

        fastRequest = createRequest(1L, PileType.FAST);
        slowRequest = createRequest(2L, PileType.SLOW);

        fastPile = new ChargingPile();
        fastPile.setId(10L);
        fastPile.setPileNumber("P01");
        fastPile.setType(PileType.FAST);
    }

    private ChargingRequest createRequest(Long id, PileType type) {
        ChargingRequest r = new ChargingRequest();
        r.setId(id);
        r.setRequestNumber("REQ-" + id);
        r.setRequestedPileType(type);
        r.setStatus(RequestStatus.PENDING);
        return r;
    }

    // ======== 共享等候区 ========

    @Test
    @DisplayName("快充入共享等候区 → 编号为 F1")
    void enterSharedWaiting_Fast_F1() {
        when(requestRepository.countByRequestedPileTypeAndStatus(PileType.FAST, RequestStatus.QUEUED))
                .thenReturn(0L);
        when(requestRepository.countByRequestedPileTypeAndStatus(PileType.SLOW, RequestStatus.QUEUED))
                .thenReturn(0L);
        when(requestRepository.save(any())).thenReturn(fastRequest);

        queueService.enterSharedWaiting(fastRequest);

        assertThat(fastRequest.getQueueNumber()).isEqualTo("F1");
        assertThat(fastRequest.getStatus()).isEqualTo(RequestStatus.QUEUED);
    }

    @Test
    @DisplayName("慢充入共享等候区 → 编号为 T3")
    void enterSharedWaiting_Slow_T3() {
        when(requestRepository.countByRequestedPileTypeAndStatus(PileType.SLOW, RequestStatus.QUEUED))
                .thenReturn(2L);
        when(requestRepository.countByRequestedPileTypeAndStatus(PileType.FAST, RequestStatus.QUEUED))
                .thenReturn(0L);
        when(requestRepository.save(any())).thenReturn(slowRequest);

        queueService.enterSharedWaiting(slowRequest);

        assertThat(slowRequest.getQueueNumber()).isEqualTo("T3");
    }

    @Test
    @DisplayName("离开共享等候区 → 清除排队号")
    void leaveSharedWaiting_ClearsQueueNumber() {
        fastRequest.setQueueNumber("F1");
        fastRequest.setStatus(RequestStatus.QUEUED);
        when(requestRepository.findById(1L)).thenReturn(Optional.of(fastRequest));
        when(requestRepository.save(any())).thenReturn(fastRequest);

        queueService.leaveSharedWaiting(1L);

        assertThat(fastRequest.getQueueNumber()).isNull();
    }

    @Test
    @DisplayName("共享等候区车数统计")
    void sharedWaitingSize_ReturnsCorrectCount() {
        when(requestRepository.countByRequestedPileTypeAndStatus(PileType.FAST, RequestStatus.QUEUED))
                .thenReturn(5L);

        long count = queueService.sharedWaitingSize(PileType.FAST);
        assertThat(count).isEqualTo(5L);
    }

    // ======== 每桩队列 ========

    @Test
    @DisplayName("分配到桩队列 → 位置为 1")
    void assignToPile_FirstInQueue() {
        fastRequest.setQueueNumber("F1");
        fastRequest.setStatus(RequestStatus.QUEUED);
        when(pileQueueRepository.countByPileId(10L)).thenReturn(0L);
        when(requestRepository.findById(1L)).thenReturn(Optional.of(fastRequest));
        when(requestRepository.save(any())).thenReturn(fastRequest);
        when(pileQueueRepository.save(any())).thenAnswer(inv -> {
            PileQueue pq = inv.getArgument(0);
            pq.setId(100L);
            return pq;
        });

        PileQueue pq = queueService.assignToPile(fastRequest, fastPile);

        assertThat(pq.getPosition()).isEqualTo(1);
        assertThat(fastRequest.getStatus()).isEqualTo(RequestStatus.ASSIGNED);
    }

    @Test
    @DisplayName("桩队列为空 → serveFromPile 返回 null")
    void serveFromPile_EmptyQueue_ReturnsNull() {
        when(pileQueueRepository.findByPileIdOrderByPositionAsc(10L)).thenReturn(List.of());

        assertThat(queueService.serveFromPile(10L)).isNull();
    }
}
