package com.bupt.charging.service;

import com.bupt.charging.config.WebSocketPushService;
import com.bupt.charging.entity.*;
import com.bupt.charging.repository.FaultRecordRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * FaultService 扩展测试 — 故障确认制流程边界 & 时间顺序调度
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FaultService — 扩展测试（调度 & 边界）")
class FaultServiceExtendedTest {

    @Mock private FaultRecordRepository faultRecordRepository;
    @Mock private PileService pileService;
    @Mock private SessionService sessionService;
    @Mock private QueueService queueService;
    @Mock private SchedulingService schedulingService;
    @Mock private WebSocketPushService pushService;

    @InjectMocks
    private FaultService faultService;

    private User admin;
    private ChargingPile fastPile;
    private ChargingPile fastPile2;
    private ChargingPile slowPile;
    private ChargingSession activeSession;
    private FaultRecord pendingFault;
    private FaultRecord confirmedFault;

    @BeforeEach
    void setUp() {
        admin = new User();
        admin.setId(1L);
        admin.setUsername("admin");
        admin.setRole(UserRole.ADMIN);

        fastPile = new ChargingPile();
        fastPile.setId(10L);
        fastPile.setPileNumber("P01");
        fastPile.setType(PileType.FAST);
        fastPile.setStatus(PileStatus.OCCUPIED);

        fastPile2 = new ChargingPile();
        fastPile2.setId(20L);
        fastPile2.setPileNumber("P02");
        fastPile2.setType(PileType.FAST);
        fastPile2.setStatus(PileStatus.AVAILABLE);

        slowPile = new ChargingPile();
        slowPile.setId(30L);
        slowPile.setPileNumber("P03");
        slowPile.setType(PileType.SLOW);
        slowPile.setStatus(PileStatus.AVAILABLE);

        activeSession = new ChargingSession();
        activeSession.setId(100L);
        activeSession.setSessionNumber("SES-001");
        activeSession.setPile(fastPile);

        pendingFault = new FaultRecord();
        pendingFault.setId(1L);
        pendingFault.setPile(fastPile);
        pendingFault.setDescription("电源故障");
        pendingFault.setResolved(false);
        pendingFault.setStatus(FaultStatus.PENDING);
        pendingFault.setReportedBy(admin);
        pendingFault.setReportedAt(LocalDateTime.now());

        confirmedFault = new FaultRecord();
        confirmedFault.setId(2L);
        confirmedFault.setPile(fastPile);
        confirmedFault.setDescription("屏幕无显示");
        confirmedFault.setResolved(false);
        confirmedFault.setStatus(FaultStatus.CONFIRMED);
        confirmedFault.setReportedBy(admin);
        confirmedFault.setReportedAt(LocalDateTime.now());
    }

    // ==================== reportFault ====================

    @Test
    @DisplayName("报告故障 — 空描述也能创建")
    void testReportFault_EmptyDescription_StillCreates() {
        when(pileService.findById(fastPile.getId())).thenReturn(Optional.of(fastPile));
        when(faultRecordRepository.save(any(FaultRecord.class))).thenAnswer(inv -> inv.getArgument(0));

        FaultRecord result = faultService.reportFault(fastPile.getId(), "", admin);

        assertThat(result).isNotNull();
        assertThat(result.getDescription()).isEmpty();
        assertThat(result.getStatus()).isEqualTo(FaultStatus.PENDING);
        assertThat(result.getReportedBy()).isEqualTo(admin);
    }

    // ==================== confirmFault ====================

    @Test
    @DisplayName("确认故障 — 记录不存在抛异常")
    void testConfirmFault_RecordNotFound_Throws() {
        when(faultRecordRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> faultService.confirmFault(99L));
    }

    @Test
    @DisplayName("确认故障 — 有排队车+共享区有车 → 触发时间顺序调度")
    void testConfirmFault_WithQueueAndShared_TriggersTimeOrderSchedule() {
        // 构造排队车辆
        ChargingRequest reqInQueue = new ChargingRequest();
        reqInQueue.setId(50L);
        reqInQueue.setRequestNumber("REQ-050");
        reqInQueue.setRequestedPileType(PileType.FAST);
        reqInQueue.setRequestedKwh(60.0);
        reqInQueue.setStatus(RequestStatus.QUEUED);
        reqInQueue.setQueueNumber("F01");

        ChargingRequest reqInShared = new ChargingRequest();
        reqInShared.setId(51L);
        reqInShared.setRequestNumber("REQ-051");
        reqInShared.setRequestedPileType(PileType.FAST);
        reqInShared.setRequestedKwh(30.0);
        reqInShared.setStatus(RequestStatus.QUEUED);
        reqInShared.setQueueNumber("F02");

        PileQueue pq = new PileQueue();
        pq.setId(200L);
        pq.setRequest(reqInQueue);
        pq.setPile(fastPile);

        when(faultRecordRepository.findById(pendingFault.getId())).thenReturn(Optional.of(pendingFault));
        when(faultRecordRepository.save(any())).thenReturn(pendingFault);
        when(sessionService.findActiveByPile(fastPile.getId())).thenReturn(Optional.of(activeSession));
        // 时间顺序调度所需的 mock
        when(pileService.listAll()).thenReturn(List.of(fastPile, fastPile2));
        when(queueService.getPileQueue(fastPile.getId())).thenReturn(List.of(pq));       // 故障桩队列
        when(queueService.getPileQueue(fastPile2.getId())).thenReturn(new ArrayList<>()); // 其他桩队列空
        when(queueService.getSharedWaiting(PileType.FAST)).thenReturn(List.of(reqInShared));
        // 清空排队位置
        lenient().doNothing().when(queueService).cancelQueuing(anyLong());
        // 重新进入共享区
        lenient().doNothing().when(queueService).enterSharedWaiting(any());
        // 批量调度
        lenient().doNothing().when(schedulingService).scheduleAllFromShared(any());
        // WebSocket 推送
        lenient().when(pileService.findById(fastPile.getId())).thenReturn(Optional.of(fastPile));
        lenient().doNothing().when(pushService).pushPileStatus(any());
        lenient().doNothing().when(pushService).pushAllPiles(any());

        faultService.confirmFault(pendingFault.getId());

        assertThat(pendingFault.getStatus()).isEqualTo(FaultStatus.CONFIRMED);
        verify(pileService).markFault(10L);
        verify(sessionService).interruptSession(eq(100L), anyString());
        // 确认触发了时间顺序调度相关的清排队和重新入共享区
        verify(queueService, atLeastOnce()).cancelQueuing(anyLong());
        verify(queueService, atLeastOnce()).enterSharedWaiting(any());
    }

    @Test
    @DisplayName("确认故障 — 无活跃会话 + 无排队车 → 仅更新状态")
    void testConfirmFault_NoSessionNoQueue_UpdatesStatusOnly() {
        when(faultRecordRepository.findById(pendingFault.getId())).thenReturn(Optional.of(pendingFault));
        when(faultRecordRepository.save(any())).thenReturn(pendingFault);
        when(sessionService.findActiveByPile(fastPile.getId())).thenReturn(Optional.empty());
        // 时间顺序调度：空队列和空共享区
        when(pileService.listAll()).thenReturn(List.of(fastPile));
        when(queueService.getPileQueue(fastPile.getId())).thenReturn(new ArrayList<>());
        when(queueService.getSharedWaiting(PileType.FAST)).thenReturn(new ArrayList<>());
        // WebSocket 推送
        lenient().when(pileService.findById(fastPile.getId())).thenReturn(Optional.of(fastPile));
        lenient().doNothing().when(pushService).pushPileStatus(any());
        doNothing().when(pushService).pushAllPiles(any());

        faultService.confirmFault(pendingFault.getId());

        assertThat(pendingFault.getStatus()).isEqualTo(FaultStatus.CONFIRMED);
        verify(pileService).markFault(10L);
        verify(sessionService, never()).interruptSession(anyLong(), anyString());
    }

    // ==================== rejectFault ====================

    @Test
    @DisplayName("驳回故障 — 记录不存在抛异常")
    void testRejectFault_RecordNotFound_Throws() {
        when(faultRecordRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> faultService.rejectFault(99L, "误报"));
    }

    // ==================== resolveFault ====================

    @Test
    @DisplayName("解决故障 — 记录不存在抛异常")
    void testResolveFault_RecordNotFound_Throws() {
        when(faultRecordRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> faultService.resolveFault(99L));
    }

    @Test
    @DisplayName("解决故障 — 同类型其他桩有排队车 → 触发故障恢复重调度")
    void testResolveFault_OtherPileHasQueue_TriggersRecoverySchedule() {
        // 其他同类型桩有排队车
        ChargingRequest otherReq = new ChargingRequest();
        otherReq.setId(60L);
        otherReq.setRequestNumber("REQ-060");
        otherReq.setRequestedPileType(PileType.FAST);
        otherReq.setRequestedKwh(60.0);
        otherReq.setStatus(RequestStatus.QUEUED);
        otherReq.setQueueNumber("F01");

        PileQueue otherPq = new PileQueue();
        otherPq.setId(201L);
        otherPq.setRequest(otherReq);
        otherPq.setPile(fastPile2);

        when(faultRecordRepository.findById(confirmedFault.getId())).thenReturn(Optional.of(confirmedFault));
        when(faultRecordRepository.save(any())).thenReturn(confirmedFault);
        lenient().when(pileService.findById(fastPile.getId())).thenReturn(Optional.of(fastPile));
        // 恢复调度: 同类型桩有排队车
        when(pileService.listAll()).thenReturn(List.of(fastPile, fastPile2));
        when(queueService.getPileQueue(fastPile.getId())).thenReturn(new ArrayList<>());     // 故障桩队列已空
        when(queueService.getPileQueue(fastPile2.getId())).thenReturn(List.of(otherPq));      // 其他桩有排队
        when(queueService.getSharedWaiting(PileType.FAST)).thenReturn(new ArrayList<>());
        // 清空排队位置
        lenient().doNothing().when(queueService).cancelQueuing(anyLong());
        // 重新入共享区
        lenient().doNothing().when(queueService).enterSharedWaiting(any());
        // 批量调度
        lenient().doNothing().when(schedulingService).scheduleAllFromShared(any());
        // WebSocket
        lenient().doNothing().when(pushService).pushPileStatus(any());
        lenient().doNothing().when(pushService).pushAllPiles(any());

        faultService.resolveFault(confirmedFault.getId());

        assertThat(confirmedFault.getStatus()).isEqualTo(FaultStatus.RESOLVED);
        assertThat(confirmedFault.getResolved()).isTrue();
        verify(pileService).markAvailable(10L);
        // 其他桩有排队 → 应触发 cancelQueuing 和 enterSharedWaiting
        verify(queueService, atLeastOnce()).cancelQueuing(anyLong());
        verify(queueService, atLeastOnce()).enterSharedWaiting(any());
    }

    @Test
    @DisplayName("解决故障 — 同类型其他桩无排队车 → 直接 scheduleAllFromShared")
    void testResolveFault_NoOtherPileQueue_CallsScheduleAllFromShared() {
        when(faultRecordRepository.findById(confirmedFault.getId())).thenReturn(Optional.of(confirmedFault));
        when(faultRecordRepository.save(any())).thenReturn(confirmedFault);
        lenient().when(pileService.findById(fastPile.getId())).thenReturn(Optional.of(fastPile));
        // 恢复调度: 仅故障桩自己，无其他排队车
        when(pileService.listAll()).thenReturn(List.of(fastPile));
        when(queueService.getPileQueue(fastPile.getId())).thenReturn(new ArrayList<>());
        when(queueService.getSharedWaiting(PileType.FAST)).thenReturn(new ArrayList<>());
        // 无其他排队 → 直接拉共享区
        doNothing().when(schedulingService).scheduleAllFromShared(PileType.FAST);
        lenient().doNothing().when(pushService).pushPileStatus(any());
        lenient().doNothing().when(pushService).pushAllPiles(any());

        faultService.resolveFault(confirmedFault.getId());

        assertThat(confirmedFault.getStatus()).isEqualTo(FaultStatus.RESOLVED);
        verify(pileService).markAvailable(10L);
        verify(schedulingService).scheduleAllFromShared(PileType.FAST);
    }

    // ==================== 查询方法 ====================

    @Test
    @DisplayName("findById — 存在返回记录")
    void testFindById_Found_ReturnsRecord() {
        when(faultRecordRepository.findById(pendingFault.getId())).thenReturn(Optional.of(pendingFault));

        Optional<FaultRecord> result = faultService.findById(pendingFault.getId());

        assertThat(result).isPresent();
        assertThat(result.get().getId()).isEqualTo(pendingFault.getId());
    }

    @Test
    @DisplayName("findById — 不存在返回空")
    void testFindById_NotFound_ReturnsEmpty() {
        when(faultRecordRepository.findById(99L)).thenReturn(Optional.empty());

        Optional<FaultRecord> result = faultService.findById(99L);

        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("findAll — 返回全部故障记录")
    void testFindAll_ReturnsAllRecords() {
        when(faultRecordRepository.findAllByOrderByReportedAtDesc())
                .thenReturn(List.of(confirmedFault, pendingFault));

        List<FaultRecord> result = faultService.findAll();

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getStatus()).isEqualTo(FaultStatus.CONFIRMED);
        verify(faultRecordRepository).findAllByOrderByReportedAtDesc();
    }

    @Test
    @DisplayName("findUnresolved — 无未解决故障返回空列表")
    void testFindUnresolved_Empty_ReturnsEmptyList() {
        when(faultRecordRepository.findByStatusIn(anyList())).thenReturn(new ArrayList<>());

        List<FaultRecord> result = faultService.findUnresolved();

        assertThat(result).isEmpty();
    }
}
