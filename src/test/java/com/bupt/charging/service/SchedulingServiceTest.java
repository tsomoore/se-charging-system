package com.bupt.charging.service;

import com.bupt.charging.entity.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * SchedulingService 单元测试
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("SchedulingService")
class SchedulingServiceTest {

    @Mock private PileService pileService;
    @Mock private QueueService queueService;
    @Mock private SessionService sessionService;
    @Mock private RequestService requestService;
    @Mock private com.bupt.charging.repository.ChargingRequestRepository requestRepository;
    @Mock private com.bupt.charging.config.WebSocketPushService pushService;
    @Mock private ConfigService configService;

    @InjectMocks
    private SchedulingService schedulingService;

    private ChargingRequest fastRequest;
    private ChargingPile availablePile;
    private ChargingConfig chargingConfig;

    @BeforeEach
    void setUp() {
        chargingConfig = new ChargingConfig();
        chargingConfig.setMaxAvailableSlots(15);
        lenient().when(configService.get()).thenReturn(chargingConfig);

        fastRequest = new ChargingRequest();
        fastRequest.setId(1L);
        fastRequest.setRequestNumber("REQ-001");
        fastRequest.setRequestedPileType(PileType.FAST);

        availablePile = new ChargingPile();
        availablePile.setId(10L);
        availablePile.setPileNumber("P01");
        availablePile.setType(PileType.FAST);
        availablePile.setStatus(PileStatus.AVAILABLE);
    }

    @Test
    @DisplayName("容量未满 → 入队成功返回 QUEUED")
    void processNewRequest_Normal_ReturnsQueued() {
        when(queueService.sharedWaitingSize(PileType.FAST)).thenReturn(0L);
        when(queueService.sharedWaitingSize(PileType.SLOW)).thenReturn(0L);
        when(pileService.listAll()).thenReturn(List.of());
        lenient().when(queueService.pileQueueSize(anyLong())).thenReturn(0L);
        doNothing().when(queueService).enterSharedWaiting(any());
        when(queueService.getSharedWaiting(PileType.FAST)).thenReturn(List.of());

        String result = schedulingService.processNewRequest(fastRequest);
        assertThat(result).isEqualTo("QUEUED");
        verify(queueService).enterSharedWaiting(fastRequest);
    }

    @Test
    @DisplayName("容量已满 → 抛异常")
    void processNewRequest_Full_ThrowsException() {
        when(queueService.sharedWaitingSize(PileType.FAST)).thenReturn(8L);
        when(queueService.sharedWaitingSize(PileType.SLOW)).thenReturn(7L);
        when(pileService.listAll()).thenReturn(List.of());
        lenient().when(queueService.pileQueueSize(anyLong())).thenReturn(0L);

        assertThrows(IllegalStateException.class,
                () -> schedulingService.processNewRequest(fastRequest));
    }

    @Test
    @DisplayName("调度：有空闲桩且共享等候区有车 → 分配")
    void tryScheduleFromShared_AssignsWhenSlotAvailable() {
        when(queueService.getSharedWaiting(PileType.FAST))
                .thenReturn(List.of(fastRequest));
        when(pileService.listAll()).thenReturn(List.of(availablePile));
        when(queueService.isPileQueueFull(10L)).thenReturn(false);
        lenient().when(queueService.pileQueueSize(10L)).thenReturn(2L); // > 1, so no serveFromPile
        lenient().when(queueService.assignToPile(any(), any())).thenReturn(null);

        schedulingService.tryScheduleFromShared(PileType.FAST);
        verify(queueService).assignToPile(any(), eq(availablePile));
    }

    @Test
    @DisplayName("桩释放 → 队列有车则标记占用并设为 IN_PROGRESS")
    void triggerNextAssignment_ServesFromPileQueue() {
        PileQueue pq = new PileQueue();
        pq.setId(200L);
        pq.setPosition(1);
        ChargingRequest queuedReq = new ChargingRequest();
        queuedReq.setId(2L);
        queuedReq.setRequestNumber("REQ-002");
        queuedReq.setRequestedPileType(PileType.FAST);
        pq.setRequest(queuedReq);

        when(queueService.pileQueueSize(10L)).thenReturn(1L);
        when(queueService.serveFromPile(10L)).thenReturn(pq);
        when(requestRepository.save(any())).thenReturn(queuedReq);

        schedulingService.triggerNextAssignment(availablePile);
        verify(pileService).markOccupied(10L);
        assertThat(queuedReq.getStatus()).isEqualTo(RequestStatus.IN_PROGRESS);
    }
}
