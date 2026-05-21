package com.bupt.charging.service;

import com.bupt.charging.config.WebSocketPushService;
import com.bupt.charging.entity.*;
import com.bupt.charging.repository.ChargingRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * SchedulingService 扩展测试 — 覆盖全部调度算法边界
 * 包括：tryScheduleFromShared 边界、scheduleMultiAvailable、
 *       scheduleFullBatch、scheduleAllFromShared、scanAndProcessPending
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("SchedulingService — 扩展调度算法")
class SchedulingServiceExtendedTest {

    @Mock private PileService pileService;
    @Mock private QueueService queueService;
    @Mock private SessionService sessionService;
    @Mock private RequestService requestService;
    @Mock private ChargingRequestRepository requestRepository;
    @Mock private WebSocketPushService pushService;
    @Mock private ConfigService configService;

    @InjectMocks
    private SchedulingService schedulingService;

    private ChargingRequest fastRequest;
    private ChargingPile availablePile;
    private ChargingPile occupiedPile;
    private ChargingConfig enabledConfig;
    private ChargingConfig disabledConfig;

    @BeforeEach
    void setUp() {
        enabledConfig = new ChargingConfig();
        enabledConfig.setMaxAvailableSlots(15);
        enabledConfig.setStationEnabled(true);
        enabledConfig.setFullBatchEnabled(false);
        enabledConfig.setBatchSchedulingEnabled(false);
        enabledConfig.setFullBatchCapacity(5);

        disabledConfig = new ChargingConfig();
        disabledConfig.setStationEnabled(false);

        lenient().when(configService.get()).thenReturn(enabledConfig);

        fastRequest = new ChargingRequest();
        fastRequest.setId(1L);
        fastRequest.setRequestNumber("REQ-001");
        fastRequest.setRequestedPileType(PileType.FAST);
        fastRequest.setRequestedKwh(60.0);
        fastRequest.setStatus(RequestStatus.PENDING);

        availablePile = new ChargingPile();
        availablePile.setId(10L);
        availablePile.setPileNumber("P01");
        availablePile.setType(PileType.FAST);
        availablePile.setStatus(PileStatus.AVAILABLE);

        occupiedPile = new ChargingPile();
        occupiedPile.setId(11L);
        occupiedPile.setPileNumber("P02");
        occupiedPile.setType(PileType.FAST);
        occupiedPile.setStatus(PileStatus.OCCUPIED);
    }

    // ==================== tryScheduleFromShared 边界 ====================

    @Test
    @DisplayName("调度：只有 FAULT 桩可用 → 直接返回无分配")
    void testTryScheduleFromShared_OnlyFaultPiles_ReturnsImmediately() {
        ChargingPile faultPile = new ChargingPile();
        faultPile.setId(12L);
        faultPile.setPileNumber("P03");
        faultPile.setType(PileType.FAST);
        faultPile.setStatus(PileStatus.FAULT);

        lenient().when(queueService.getSharedWaiting(PileType.FAST)).thenReturn(List.of(fastRequest));
        when(pileService.listAll()).thenReturn(List.of(faultPile));

        schedulingService.tryScheduleFromShared(PileType.FAST);

        verify(queueService, never()).assignToPile(any(), any());
    }

    @Test
    @DisplayName("调度：共享等候区空 → 直接返回")
    void testTryScheduleFromShared_EmptyShared_ReturnsImmediately() {
        when(queueService.getSharedWaiting(PileType.FAST)).thenReturn(new ArrayList<>());

        schedulingService.tryScheduleFromShared(PileType.FAST);

        verify(queueService, never()).assignToPile(any(), any());
    }

    @Test
    @DisplayName("调度：所有桩队列满 → 直接返回无分配")
    void testTryScheduleFromShared_AllPilesFull_ReturnsImmediately() {
        when(queueService.getSharedWaiting(PileType.FAST)).thenReturn(List.of(fastRequest));
        when(pileService.listAll()).thenReturn(List.of(availablePile));
        when(queueService.isPileQueueFull(10L)).thenReturn(true);

        schedulingService.tryScheduleFromShared(PileType.FAST);

        verify(queueService, never()).assignToPile(any(), any());
    }

    @Test
    @DisplayName("调度：有 OCCUPIED 桩时计算等待时间 → 选择可用桩分配")
    void testTryScheduleFromShared_OccupiedPileWithQueue_SelectsAvailablePile() {
        // availablePile (AVAILABLE, 队列空, 无active请求) → waitTime=0
        // occupiedPile (OCCUPIED, 有active请求和队列) → waitTime>0
        // 算法应选 availablePile

        ChargingSession activeSession = new ChargingSession();
        activeSession.setId(100L);
        activeSession.setEstimatedEndTime(LocalDateTime.now().plusMinutes(20));

        ChargingRequest activeReq = new ChargingRequest();
        activeReq.setId(5L);
        activeReq.setStatus(RequestStatus.IN_PROGRESS);
        activeReq.setSession(activeSession);

        PileQueue pq = new PileQueue();
        pq.setId(200L);
        pq.setPosition(1);
        pq.setRequest(fastRequest);

        when(queueService.getSharedWaiting(PileType.FAST)).thenReturn(List.of(fastRequest));
        when(pileService.listAll()).thenReturn(List.of(availablePile, occupiedPile));
        when(queueService.isPileQueueFull(10L)).thenReturn(false);
        when(queueService.isPileQueueFull(11L)).thenReturn(false);

        // availablePile: 没有active请求，空队列
        lenient().when(requestRepository.findActiveByPileId(10L)).thenReturn(new ArrayList<>());
        lenient().when(queueService.getPileQueue(10L)).thenReturn(new ArrayList<>());
        // occupiedPile: 有active请求 + 队列
        lenient().when(requestRepository.findActiveByPileId(11L)).thenReturn(List.of(activeReq));
        lenient().when(queueService.getPileQueue(11L)).thenReturn(List.of(pq));

        lenient().when(queueService.assignToPile(any(), any())).thenReturn(null);
        lenient().when(queueService.serveFromPile(anyLong())).thenReturn(null);

        schedulingService.tryScheduleFromShared(PileType.FAST);

        verify(queueService).assignToPile(any(), eq(availablePile));
    }

    // ==================== scheduleMultiAvailable ====================

    @Test
    @DisplayName("§8a 批量调度：3空闲桩+4车 → 分配3辆")
    void testScheduleMultiAvailable_ThreePilesFourCars_AssignsThree() {
        ChargingPile pile2 = new ChargingPile(); pile2.setId(20L); pile2.setPileNumber("P04");
        pile2.setType(PileType.FAST); pile2.setStatus(PileStatus.AVAILABLE);
        ChargingPile pile3 = new ChargingPile(); pile3.setId(30L); pile3.setPileNumber("P05");
        pile3.setType(PileType.FAST); pile3.setStatus(PileStatus.AVAILABLE);

        when(pileService.listAll()).thenReturn(List.of(availablePile, pile2, pile3));
        when(queueService.pileQueueSize(anyLong())).thenReturn(0L);

        ChargingRequest req2 = makeReq(2L, PileType.FAST, 30.0);
        ChargingRequest req3 = makeReq(3L, PileType.FAST, 45.0);
        ChargingRequest req4 = makeReq(4L, PileType.FAST, 60.0);
        when(queueService.getSharedWaiting(PileType.FAST)).thenReturn(List.of(fastRequest, req2, req3, req4));

        // 需要 mock computeWaitTimeForPile 中调用的方法
        lenient().when(requestRepository.findActiveByPileId(anyLong())).thenReturn(new ArrayList<>());
        lenient().when(queueService.getPileQueue(anyLong())).thenReturn(new ArrayList<>());

        when(queueService.assignToPile(any(), any())).thenReturn(null);
        doNothing().when(queueService).leaveSharedWaiting(anyLong());
        // serveFromPile 在 assign 后调用
        when(queueService.serveFromPile(anyLong())).thenReturn(null);

        schedulingService.scheduleMultiAvailable(PileType.FAST);

        // 3个桩分配3辆车
        verify(queueService, times(3)).assignToPile(any(), any());
        verify(queueService, times(3)).leaveSharedWaiting(anyLong());
    }

    @Test
    @DisplayName("§8a 批量调度：2空闲桩+2车 → 全部分配")
    void testScheduleMultiAvailable_FewerPilesThanCars_AssignsAllPiles() {
        ChargingPile pile2 = new ChargingPile(); pile2.setId(20L); pile2.setPileNumber("P04");
        pile2.setType(PileType.FAST); pile2.setStatus(PileStatus.AVAILABLE);

        when(pileService.listAll()).thenReturn(List.of(availablePile, pile2));
        when(queueService.pileQueueSize(anyLong())).thenReturn(0L);

        ChargingRequest req2 = makeReq(2L, PileType.FAST, 30.0);
        when(queueService.getSharedWaiting(PileType.FAST)).thenReturn(List.of(fastRequest, req2));

        lenient().when(requestRepository.findActiveByPileId(anyLong())).thenReturn(new ArrayList<>());
        lenient().when(queueService.getPileQueue(anyLong())).thenReturn(new ArrayList<>());
        when(queueService.assignToPile(any(), any())).thenReturn(null);
        doNothing().when(queueService).leaveSharedWaiting(anyLong());
        when(queueService.serveFromPile(anyLong())).thenReturn(null);

        schedulingService.scheduleMultiAvailable(PileType.FAST);

        verify(queueService, times(2)).assignToPile(any(), any());
        verify(queueService, times(2)).leaveSharedWaiting(anyLong());
    }

    @Test
    @DisplayName("§8a 批量调度：有2空闲桩但无等候车 → 直接返回")
    void testScheduleMultiAvailable_NoWaitingCars_ReturnsImmediately() {
        ChargingPile pile2 = new ChargingPile(); pile2.setId(20L); pile2.setPileNumber("P04");
        pile2.setType(PileType.FAST); pile2.setStatus(PileStatus.AVAILABLE);

        when(pileService.listAll()).thenReturn(List.of(availablePile, pile2));
        when(queueService.pileQueueSize(anyLong())).thenReturn(0L);
        when(queueService.getSharedWaiting(PileType.FAST)).thenReturn(new ArrayList<>());

        schedulingService.scheduleMultiAvailable(PileType.FAST);

        verify(queueService, never()).assignToPile(any(), any());
    }

    @Test
    @DisplayName("§8a 批量调度：空闲桩不足2台 → 直接返回")
    void testScheduleMultiAvailable_FreePilesLessThanTwo_Returns() {
        when(pileService.listAll()).thenReturn(List.of(availablePile));
        when(queueService.pileQueueSize(10L)).thenReturn(0L);

        schedulingService.scheduleMultiAvailable(PileType.FAST);

        verify(queueService, never()).getSharedWaiting(any());
        verify(queueService, never()).assignToPile(any(), any());
    }

    // ==================== scheduleFullBatch ====================

    @Test
    @DisplayName("§8b 全量批：等候区有车 → 按 LPT 分配")
    void testScheduleFullBatch_WithQueuedCars_AssignsAll() {
        fastRequest.setStatus(RequestStatus.QUEUED);
        fastRequest.setRequestedKwh(30.0);
        ChargingRequest req2 = makeReq(2L, PileType.FAST, 60.0);
        req2.setStatus(RequestStatus.QUEUED);

        when(requestRepository.findByStatus(RequestStatus.QUEUED)).thenReturn(new ArrayList<>(List.of(fastRequest, req2)));
        when(pileService.listAll()).thenReturn(List.of(availablePile));

        // cancelQueuing called for each
        lenient().doNothing().when(queueService).cancelQueuing(anyLong());
        // computeWaitTimeForPile internal calls
        lenient().when(requestRepository.findActiveByPileId(anyLong())).thenReturn(new ArrayList<>());
        lenient().when(queueService.getPileQueue(anyLong())).thenReturn(new ArrayList<>());
        when(queueService.assignToPile(any(), any())).thenReturn(null);
        when(queueService.pileQueueSize(anyLong())).thenReturn(1L); // after assign
        when(queueService.serveFromPile(anyLong())).thenReturn(null);

        schedulingService.scheduleFullBatch();

        verify(queueService, times(2)).assignToPile(any(), any());
    }

    @Test
    @DisplayName("§8b 全量批：等候区空 → 直接返回")
    void testScheduleFullBatch_EmptyQueue_Returns() {
        when(requestRepository.findByStatus(RequestStatus.QUEUED)).thenReturn(new ArrayList<>());

        schedulingService.scheduleFullBatch();

        verify(queueService, never()).assignToPile(any(), any());
    }

    // ==================== scheduleAllFromShared ====================

    @Test
    @DisplayName("批量调度（全部）：共享区有车 → 循环分配完成")
    void testScheduleAllFromShared_MultipleCars_LoopsUntilEmpty() {
        ChargingRequest req2 = makeReq(2L, PileType.FAST, 60.0);

        // getSharedWaiting 返回变化
        when(queueService.getSharedWaiting(PileType.FAST))
                .thenReturn(List.of(fastRequest, req2))
                .thenReturn(List.of(req2))
                .thenReturn(new ArrayList<>());

        when(pileService.listAll()).thenReturn(List.of(availablePile));
        when(queueService.isPileQueueFull(10L)).thenReturn(false);
        // computeWaitTimeForPile internal
        lenient().when(requestRepository.findActiveByPileId(anyLong())).thenReturn(new ArrayList<>());
        lenient().when(queueService.getPileQueue(anyLong())).thenReturn(new ArrayList<>());

        when(queueService.assignToPile(any(), any())).thenReturn(null);
        doNothing().when(queueService).leaveSharedWaiting(anyLong());
        when(queueService.pileQueueSize(10L)).thenReturn(1L);
        when(queueService.serveFromPile(anyLong())).thenReturn(null);

        schedulingService.scheduleAllFromShared(PileType.FAST);

        verify(queueService, times(2)).assignToPile(any(), any());
        verify(queueService, times(2)).leaveSharedWaiting(anyLong());
    }

    @Test
    @DisplayName("批量调度（全部）：共享区空 → 直接返回")
    void testScheduleAllFromShared_EmptyShared_ReturnsImmediately() {
        when(queueService.getSharedWaiting(PileType.FAST)).thenReturn(new ArrayList<>());

        schedulingService.scheduleAllFromShared(PileType.FAST);

        verify(queueService, never()).assignToPile(any(), any());
    }

    // ==================== processNewRequest 边界 ====================

    @Test
    @DisplayName("新请求：充电站已停运 → 抛异常阻止提交")
    void testProcessNewRequest_StationDisabled_ThrowsException() {
        when(configService.get()).thenReturn(disabledConfig);

        assertThrows(IllegalStateException.class,
                () -> schedulingService.processNewRequest(fastRequest));
        verify(queueService, never()).enterSharedWaiting(any());
    }

    @Test
    @DisplayName("新请求：等候区满 → 抛异常")
    void testProcessNewRequest_QueueFull_ThrowsException() {
        enabledConfig.setMaxAvailableSlots(5);
        when(queueService.sharedWaitingSize(PileType.FAST)).thenReturn(3L);
        when(queueService.sharedWaitingSize(PileType.SLOW)).thenReturn(2L);
        lenient().when(pileService.listAll()).thenReturn(new ArrayList<>());

        assertThrows(IllegalStateException.class,
                () -> schedulingService.processNewRequest(fastRequest));
        verify(queueService, never()).enterSharedWaiting(any());
    }

    @Test
    @DisplayName("新请求：正常提交 → 进入共享等候区并调度")
    void testProcessNewRequest_Normal_EntersSharedAndSchedules() {
        when(queueService.sharedWaitingSize(PileType.FAST)).thenReturn(0L);
        when(queueService.sharedWaitingSize(PileType.SLOW)).thenReturn(0L);
        lenient().when(pileService.listAll()).thenReturn(new ArrayList<>());
        lenient().when(queueService.pileQueueSize(anyLong())).thenReturn(0L);
        doNothing().when(queueService).enterSharedWaiting(any());
        lenient().when(queueService.getSharedWaiting(PileType.FAST)).thenReturn(new ArrayList<>());

        String result = schedulingService.processNewRequest(fastRequest);

        assertThat(result).isEqualTo("QUEUED");
        verify(queueService).enterSharedWaiting(fastRequest);
    }

    @Test
    @DisplayName("新请求：全量批已启用 → 进入共享区后触发全量批")
    void testProcessNewRequest_FullBatchEnabled_TriggersFullBatch() {
        enabledConfig.setFullBatchEnabled(true);

        when(queueService.sharedWaitingSize(PileType.FAST)).thenReturn(0L);
        when(queueService.sharedWaitingSize(PileType.SLOW)).thenReturn(0L);
        lenient().when(pileService.listAll()).thenReturn(new ArrayList<>());
        lenient().when(queueService.pileQueueSize(anyLong())).thenReturn(0L);
        doNothing().when(queueService).enterSharedWaiting(any());

        // isFullBatchReady → countByStatus(QUEUED)=5 >= fullBatchCapacity(5) → true
        when(requestRepository.countByStatus(RequestStatus.QUEUED)).thenReturn(5L);
        // scheduleFullBatch 内部: 无QUEUED请求 → 直接返回
        when(requestRepository.findByStatus(RequestStatus.QUEUED)).thenReturn(new ArrayList<>());

        // pushAllPiles 在返回前调用
        doNothing().when(pushService).pushAllPiles(anyList());

        String result = schedulingService.processNewRequest(fastRequest);

        assertThat(result).isEqualTo("QUEUED");
        verify(queueService).enterSharedWaiting(fastRequest);
        // 确认触发了全量批调度
        verify(requestRepository).findByStatus(RequestStatus.QUEUED);
    }

    // ==================== triggerNextAssignment ====================

    @Test
    @DisplayName("桩释放：本桩队列有等待 → 从本桩队列调度")
    void testTriggerNextAssignment_HasPileQueue_ServesFromPile() {
        PileQueue pq = new PileQueue();
        pq.setId(200L);
        pq.setRequest(fastRequest);

        when(queueService.pileQueueSize(10L)).thenReturn(1L);
        when(queueService.serveFromPile(10L)).thenReturn(pq);
        lenient().when(requestRepository.save(any())).thenReturn(fastRequest);

        schedulingService.triggerNextAssignment(availablePile);

        verify(pileService).markOccupied(10L);
        verify(requestRepository).save(fastRequest);
        assertThat(fastRequest.getStatus()).isEqualTo(RequestStatus.IN_PROGRESS);
    }

    @Test
    @DisplayName("桩释放：本桩队列空 → 从共享等候区拉取")
    void testTriggerNextAssignment_EmptyPileQueue_PullsFromShared() {
        when(queueService.pileQueueSize(10L)).thenReturn(0L);
        when(queueService.getSharedWaiting(PileType.FAST)).thenReturn(List.of(fastRequest));
        when(pileService.listAll()).thenReturn(List.of(availablePile));
        when(queueService.isPileQueueFull(10L)).thenReturn(false);
        lenient().when(requestRepository.findActiveByPileId(anyLong())).thenReturn(new ArrayList<>());
        lenient().when(queueService.getPileQueue(anyLong())).thenReturn(new ArrayList<>());
        lenient().when(queueService.assignToPile(any(), any())).thenReturn(null);
        lenient().when(queueService.serveFromPile(anyLong())).thenReturn(null);

        schedulingService.triggerNextAssignment(availablePile);

        verify(queueService).assignToPile(any(), eq(availablePile));
    }

    @Test
    @DisplayName("桩释放：批量调度启用且无等待 → 直接返回")
    void testTriggerNextAssignment_BatchSchedulingEnabled_NoCars_Returns() {
        enabledConfig.setBatchSchedulingEnabled(true);

        when(queueService.pileQueueSize(10L)).thenReturn(0L);
        when(queueService.getSharedWaiting(PileType.FAST)).thenReturn(new ArrayList<>());
        when(pileService.listAll()).thenReturn(List.of(availablePile));

        schedulingService.triggerNextAssignment(availablePile);

        verify(queueService, never()).assignToPile(any(), any());
    }

    // ==================== scanAndProcessPending ====================

    @Test
    @DisplayName("扫描 PENDING 请求：处理所有类型的 PENDING 请求")
    void testScanAndProcessPending_ProcessesAllTypes() {
        ChargingRequest pendingFast = makeReq(3L, PileType.FAST, 30.0);
        pendingFast.setStatus(RequestStatus.PENDING);
        ChargingRequest pendingSlow = makeReq(4L, PileType.SLOW, 30.0);
        pendingSlow.setStatus(RequestStatus.PENDING);

        when(requestService.findPendingByType(PileType.FAST)).thenReturn(List.of(pendingFast));
        when(requestService.findPendingByType(PileType.SLOW)).thenReturn(List.of(pendingSlow));

        lenient().when(queueService.sharedWaitingSize(PileType.FAST)).thenReturn(0L);
        lenient().when(queueService.sharedWaitingSize(PileType.SLOW)).thenReturn(0L);
        lenient().when(pileService.listAll()).thenReturn(new ArrayList<>());
        lenient().when(queueService.pileQueueSize(anyLong())).thenReturn(0L);
        lenient().doNothing().when(queueService).enterSharedWaiting(any());
        lenient().when(queueService.getSharedWaiting(any())).thenReturn(new ArrayList<>());

        schedulingService.scanAndProcessPending();

        verify(queueService, times(2)).enterSharedWaiting(any());
    }

    @Test
    @DisplayName("扫描 PENDING 请求：单个处理失败不阻断全部")
    void testScanAndProcessPending_OneFails_ContinuesWithNext() {
        ChargingRequest badReq = makeReq(5L, PileType.FAST, 30.0);
        badReq.setStatus(RequestStatus.PENDING);
        ChargingRequest goodReq = makeReq(6L, PileType.SLOW, 30.0);
        goodReq.setStatus(RequestStatus.PENDING);

        when(requestService.findPendingByType(PileType.FAST)).thenReturn(List.of(badReq));
        when(requestService.findPendingByType(PileType.SLOW)).thenReturn(List.of(goodReq));

        // FAST processing: station disabled throws
        when(configService.get()).thenReturn(disabledConfig)
                .thenReturn(enabledConfig); // 第二次返回 enabled for SLOW

        lenient().when(queueService.sharedWaitingSize(PileType.FAST)).thenReturn(0L);
        lenient().when(queueService.sharedWaitingSize(PileType.SLOW)).thenReturn(0L);
        lenient().when(pileService.listAll()).thenReturn(new ArrayList<>());
        lenient().when(queueService.pileQueueSize(anyLong())).thenReturn(0L);
        lenient().doNothing().when(queueService).enterSharedWaiting(any());
        lenient().when(queueService.getSharedWaiting(any())).thenReturn(new ArrayList<>());

        // Should not throw exception
        schedulingService.scanAndProcessPending();

        // SLOW request should have been processed
        verify(queueService, times(1)).enterSharedWaiting(goodReq);
    }

    // ==================== 辅助方法 ====================

    private ChargingRequest makeReq(Long id, PileType type, double kwh) {
        ChargingRequest r = new ChargingRequest();
        r.setId(id);
        r.setRequestNumber("REQ-" + id);
        r.setRequestedPileType(type);
        r.setRequestedKwh(kwh);
        r.setStatus(RequestStatus.QUEUED);
        return r;
    }
}
