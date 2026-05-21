package com.bupt.charging.service;

import com.bupt.charging.config.WebSocketPushService;
import com.bupt.charging.entity.*;
import com.bupt.charging.repository.ChargingSessionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * SessionService 扩展测试 — 边界 & 异常路径
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("SessionService — 扩展测试（边界 & 异常路径）")
class SessionServiceExtendedTest {

    @Mock private ChargingSessionRepository sessionRepository;
    @Mock private PileService pileService;
    @Mock private BillingService billingService;
    @Mock private ChargingDetailService detailService;
    @Mock private SchedulingService schedulingService;
    @Mock private WebSocketPushService pushService;
    @Mock private OvertimeService overtimeService;
    @Mock private ConfigService configService;

    @InjectMocks
    private SessionService sessionService;

    private User owner;
    private Vehicle vehicle;
    private ChargingRequest request;
    private ChargingPile fastPile;
    private ChargingPile slowPile;
    private ChargingSession activeSession;
    private Bill bill;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(sessionService, "fastChargeRate", 1.0);
        ReflectionTestUtils.setField(sessionService, "slowChargeRate", 0.33);

        owner = new User();
        owner.setId(10L);

        vehicle = new Vehicle();
        vehicle.setId(100L);
        vehicle.setPlateNumber("京A12345");
        vehicle.setOwner(owner);

        request = new ChargingRequest();
        request.setId(1L);
        request.setRequestNumber("REQ-001");
        request.setVehicle(vehicle);
        request.setStatus(RequestStatus.IN_PROGRESS);

        fastPile = new ChargingPile();
        fastPile.setId(10L);
        fastPile.setPileNumber("P01");
        fastPile.setType(PileType.FAST);
        fastPile.setStatus(PileStatus.AVAILABLE);

        slowPile = new ChargingPile();
        slowPile.setId(11L);
        slowPile.setPileNumber("P04");
        slowPile.setType(PileType.SLOW);

        activeSession = new ChargingSession();
        activeSession.setId(1L);
        activeSession.setSessionNumber("SES-001");
        activeSession.setPile(fastPile);
        activeSession.setRequest(request);
        activeSession.setVehicle(vehicle);
        activeSession.setStartTime(LocalDateTime.now().minusMinutes(30));
        activeSession.setStatus(SessionStatus.CHARGING);

        bill = new Bill();
        bill.setId(1L);
        bill.setBillNumber("BIL-001");
    }

    // ==================== startSession ====================

    @Test
    @DisplayName("开始充电 — WebSocket 推送异常不抛出")
    void testStartSession_WebSocketPushFailure_DoesNotThrow() {
        request.setAssignedPile(fastPile);
        when(sessionRepository.save(any(ChargingSession.class))).thenAnswer(inv -> inv.getArgument(0));
        when(pileService.listAll()).thenReturn(List.of());
        doThrow(new RuntimeException("push error")).when(pushService).pushAllPiles(any());

        // 不应抛出异常
        ChargingSession result = sessionService.startSession(request, fastPile);

        assertThat(result.getStatus()).isEqualTo(SessionStatus.CHARGING);
        verify(pushService).pushSessions(any());
        verify(pushService).pushAllPiles(any());
    }

    // ==================== arriveAndStartSession ====================

    @Test
    @DisplayName("车主签到 — WebSocket 推送异常不抛出")
    void testArriveAndStartSession_WebSocketPushFailure_DoesNotThrow() {
        request.setAssignedPile(fastPile);
        request.setStatus(RequestStatus.IN_PROGRESS);
        when(sessionRepository.save(any(ChargingSession.class))).thenAnswer(inv -> inv.getArgument(0));
        when(pileService.listAll()).thenReturn(List.of());
        doThrow(new RuntimeException("push error")).when(pushService).pushAllPiles(any());

        ChargingSession result = sessionService.arriveAndStartSession(request);

        assertThat(result.getStatus()).isEqualTo(SessionStatus.CHARGING);
        verify(pushService).pushSessions(any());
    }

    // ==================== endSession ====================

    @Test
    @DisplayName("结束充电 — 会话不存在抛异常")
    void testEndSession_NotFound_Throws() {
        when(sessionRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> sessionService.endSession(99L, "结束"));
    }

    @Test
    @DisplayName("结束充电 — reason 为 null 仍正常工作")
    void testEndSession_ReasonNull_StillWorks() {
        when(sessionRepository.findById(activeSession.getId())).thenReturn(Optional.of(activeSession));
        when(sessionRepository.save(any())).thenReturn(activeSession);
        when(billingService.generateBill(any())).thenReturn(bill);
        ChargingConfig config = new ChargingConfig();
        config.setFreeLeaveBufferMinutes(10);
        when(configService.get()).thenReturn(config);
        lenient().when(pileService.findById(fastPile.getId())).thenReturn(Optional.of(fastPile));
        lenient().when(pileService.listAll()).thenReturn(List.of());

        ChargingSession result = sessionService.endSession(activeSession.getId(), null);

        assertThat(result.getStatus()).isEqualTo(SessionStatus.COMPLETED);
        assertThat(result.getReason()).isNull();
        verify(pileService).markAvailable(fastPile.getId());
    }

    @Test
    @DisplayName("结束充电 — 请求状态更新为 COMPLETED")
    void testEndSession_RequestMarkedCompleted() {
        when(sessionRepository.findById(activeSession.getId())).thenReturn(Optional.of(activeSession));
        when(sessionRepository.save(any())).thenReturn(activeSession);
        when(billingService.generateBill(any())).thenReturn(bill);
        ChargingConfig config = new ChargingConfig();
        config.setFreeLeaveBufferMinutes(10);
        when(configService.get()).thenReturn(config);
        lenient().when(pileService.findById(fastPile.getId())).thenReturn(Optional.of(fastPile));
        lenient().when(pileService.listAll()).thenReturn(List.of());

        sessionService.endSession(activeSession.getId(), "结束");

        assertThat(request.getStatus()).isEqualTo(RequestStatus.COMPLETED);
    }

    // ==================== interruptSession ====================

    @Test
    @DisplayName("故障中断 — 会话不存在抛异常")
    void testInterruptSession_NotFound_Throws() {
        when(sessionRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> sessionService.interruptSession(99L, "故障"));
    }

    @Test
    @DisplayName("故障中断 — 非充电中状态抛异常")
    void testInterruptSession_NotCharging_Throws() {
        activeSession.setStatus(SessionStatus.COMPLETED);
        when(sessionRepository.findById(activeSession.getId())).thenReturn(Optional.of(activeSession));

        assertThrows(IllegalStateException.class,
                () -> sessionService.interruptSession(activeSession.getId(), "故障"));
    }

    // ==================== terminateSession ====================

    @Test
    @DisplayName("用户终止 — 会话不存在抛异常")
    void testTerminateSession_NotFound_Throws() {
        when(sessionRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> sessionService.terminateSession(99L));
    }

    @Test
    @DisplayName("用户终止 — 非充电中状态抛异常")
    void testTerminateSession_NotCharging_Throws() {
        activeSession.setStatus(SessionStatus.COMPLETED);
        when(sessionRepository.findById(activeSession.getId())).thenReturn(Optional.of(activeSession));

        assertThrows(IllegalStateException.class,
                () -> sessionService.terminateSession(activeSession.getId()));
    }

    // ==================== 查询 ====================

    @Test
    @DisplayName("findById — 存在返回记录")
    void testFindById_Found_ReturnsRecord() {
        when(sessionRepository.findById(activeSession.getId())).thenReturn(Optional.of(activeSession));

        Optional<ChargingSession> result = sessionService.findById(activeSession.getId());

        assertThat(result).isPresent();
        assertThat(result.get().getId()).isEqualTo(activeSession.getId());
    }

    @Test
    @DisplayName("findById — 不存在返回空")
    void testFindById_NotFound_ReturnsEmpty() {
        when(sessionRepository.findById(99L)).thenReturn(Optional.empty());

        Optional<ChargingSession> result = sessionService.findById(99L);

        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("findActiveByOwner — 委托仓库查询")
    void testFindActiveByOwner_Delegates() {
        when(sessionRepository.findByVehicle_Owner_IdAndStatus(owner.getId(), SessionStatus.CHARGING))
                .thenReturn(List.of(activeSession));

        List<ChargingSession> result = sessionService.findActiveByOwner(owner.getId());

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getId()).isEqualTo(activeSession.getId());
    }
}
