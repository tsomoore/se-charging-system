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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

/**
 * SessionService 单元测试 — 充电会话生命周期管理
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("SessionService — 充电会话服务")
class SessionServiceTest {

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

    private ChargingRequest request;
    private ChargingPile fastPile;
    private ChargingPile slowPile;
    private ChargingSession activeSession;

    @BeforeEach
    void setUp() {
        // 注入 @Value 字段
        ReflectionTestUtils.setField(sessionService, "fastChargeRate", 1.0);
        ReflectionTestUtils.setField(sessionService, "slowChargeRate", 0.33);

        // 构造请求
        Vehicle vehicle = new Vehicle();
        vehicle.setId(100L);
        vehicle.setPlateNumber("京A12345");

        request = new ChargingRequest();
        request.setId(1L);
        request.setRequestNumber("REQ-001");
        request.setVehicle(vehicle);
        request.setStatus(RequestStatus.ASSIGNED);

        fastPile = new ChargingPile();
        fastPile.setId(10L);
        fastPile.setPileNumber("P01");
        fastPile.setType(PileType.FAST);

        slowPile = new ChargingPile();
        slowPile.setId(11L);
        slowPile.setPileNumber("P04");
        slowPile.setType(PileType.SLOW);

        // 活跃会话
        activeSession = new ChargingSession();
        activeSession.setId(1L);
        activeSession.setSessionNumber("SES-001");
        activeSession.setPile(fastPile);
        activeSession.setRequest(request);
        activeSession.setVehicle(vehicle);
        activeSession.setStartTime(LocalDateTime.now().minusMinutes(30));
        activeSession.setStatus(SessionStatus.CHARGING);
    }

    // ── startSession ──

    @Test
    @DisplayName("开始充电 — 快充桩创建会话并推送")
    void startSession_WithFastPile_CreatesSession() {
        request.setAssignedPile(fastPile);
        when(sessionRepository.save(any(ChargingSession.class))).thenAnswer(inv -> inv.getArgument(0));
        when(pileService.listAll()).thenReturn(List.of());

        ChargingSession result = sessionService.startSession(request, fastPile);

        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo(SessionStatus.CHARGING);
        assertThat(result.getSessionNumber()).startsWith("SES-");
        assertThat(result.getPile()).isEqualTo(fastPile);
        assertThat(result.getRequest()).isEqualTo(request);
        assertThat(request.getStatus()).isEqualTo(RequestStatus.IN_PROGRESS);
        verify(pushService).pushSessions(any());
        verify(pushService).pushAllPiles(any());
    }

    @Test
    @DisplayName("开始充电 — 慢充桩估算时间更长")
    void startSession_WithSlowPile_LongerEstimate() {
        request.setAssignedPile(slowPile);
        when(sessionRepository.save(any(ChargingSession.class))).thenAnswer(inv -> inv.getArgument(0));
        when(pileService.listAll()).thenReturn(List.of());

        ChargingSession result = sessionService.startSession(request, slowPile);

        // 慢充倍率 0.33 → 60/0.33 ≈ 181 分钟
        assertThat(result.getEstimatedEndTime()).isAfter(result.getStartTime().plusMinutes(150));
    }

    // ── arriveAndStartSession ──

    @Test
    @DisplayName("车主签到 — 正常开始会话")
    void arriveAndStartSession_Normal_CreatesSession() {
        request.setAssignedPile(fastPile);
        request.setStatus(RequestStatus.IN_PROGRESS);
        when(sessionRepository.save(any(ChargingSession.class))).thenAnswer(inv -> inv.getArgument(0));
        when(pileService.listAll()).thenReturn(List.of());

        ChargingSession result = sessionService.arriveAndStartSession(request);

        assertThat(result.getStatus()).isEqualTo(SessionStatus.CHARGING);
        assertThat(result.getPile()).isEqualTo(fastPile);
        verify(sessionRepository).save(any());
        verify(pushService).pushSessions(any());
    }

    @Test
    @DisplayName("车主签到 — 请求未分配桩则抛异常")
    void arriveAndStartSession_NoPileAssigned_Throws() {
        request.setAssignedPile(null);
        request.setStatus(RequestStatus.IN_PROGRESS);

        assertThrows(IllegalStateException.class,
                () -> sessionService.arriveAndStartSession(request));
    }

    @Test
    @DisplayName("车主签到 — 请求状态非 IN_PROGRESS 抛异常")
    void arriveAndStartSession_WrongStatus_Throws() {
        request.setAssignedPile(fastPile);
        request.setStatus(RequestStatus.ASSIGNED);

        assertThrows(IllegalStateException.class,
                () -> sessionService.arriveAndStartSession(request));
    }

    // ── endSession ──

    @Test
    @DisplayName("正常结束充电 — 生成账单和详单并释放桩")
    void endSession_Normal_GeneratesBillAndReleasesPile() {
        when(sessionRepository.findById(1L)).thenReturn(Optional.of(activeSession));
        when(sessionRepository.save(any())).thenReturn(activeSession);

        Bill bill = new Bill();
        bill.setId(1L);
        bill.setBillNumber("BIL-001");
        when(billingService.generateBill(any())).thenReturn(bill);

        ChargingConfig config = new ChargingConfig();
        config.setFreeLeaveBufferMinutes(10);
        when(configService.get()).thenReturn(config);

        when(pileService.findById(10L)).thenReturn(Optional.of(fastPile));
        when(pileService.listAll()).thenReturn(List.of());

        ChargingSession result = sessionService.endSession(1L, "测试结束");

        assertThat(result.getStatus()).isEqualTo(SessionStatus.COMPLETED);
        assertThat(result.getEndTime()).isNotNull();
        assertThat(result.getActualDurationMinutes()).isNotNull();
        assertThat(result.getReason()).isEqualTo("测试结束");
        verify(pileService).markAvailable(10L);
        verify(billingService).generateBill(activeSession);
        verify(detailService).generateDetail(eq(activeSession), eq(bill), eq(ChargingDetail.DetailEndType.NORMAL));
        verify(overtimeService).recordExpectedLeave(eq(activeSession), eq(10));
        verify(schedulingService).triggerNextAssignment(fastPile);
    }

    @Test
    @DisplayName("结束充电 — 会话不存在抛异常")
    void endSession_NotFound_Throws() {
        when(sessionRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> sessionService.endSession(99L, "测试"));
    }

    @Test
    @DisplayName("结束充电 — 非充电中状态抛异常")
    void endSession_NotCharging_Throws() {
        activeSession.setStatus(SessionStatus.COMPLETED);
        when(sessionRepository.findById(1L)).thenReturn(Optional.of(activeSession));

        assertThrows(IllegalStateException.class,
                () -> sessionService.endSession(1L, "测试"));
    }

    // ── interruptSession ──

    @Test
    @DisplayName("故障中断 — 状态变为 FAULT_INTERRUPTED")
    void interruptSession_FaultInterrupts() {
        when(sessionRepository.findById(1L)).thenReturn(Optional.of(activeSession));
        when(sessionRepository.save(any())).thenReturn(activeSession);
        Bill bill = new Bill();
        bill.setId(2L);
        when(billingService.generateBill(any())).thenReturn(bill);
        when(pileService.findById(10L)).thenReturn(Optional.of(fastPile));
        when(pileService.listAll()).thenReturn(List.of());

        ChargingSession result = sessionService.interruptSession(1L, "电源故障");

        assertThat(result.getStatus()).isEqualTo(SessionStatus.FAULT_INTERRUPTED);
        assertThat(result.getEndTime()).isNotNull();
        verify(detailService).generateDetail(eq(activeSession), eq(bill), eq(ChargingDetail.DetailEndType.FAULT));
    }

    // ── terminateSession ──

    @Test
    @DisplayName("用户提前终止 — 状态变为 TERMINATED")
    void terminateSession_UserTerminates() {
        when(sessionRepository.findById(1L)).thenReturn(Optional.of(activeSession));
        when(sessionRepository.save(any())).thenReturn(activeSession);
        Bill bill = new Bill();
        bill.setId(3L);
        when(billingService.generateBill(any())).thenReturn(bill);
        when(pileService.findById(10L)).thenReturn(Optional.of(fastPile));
        when(pileService.listAll()).thenReturn(List.of());

        ChargingSession result = sessionService.terminateSession(1L);

        assertThat(result.getStatus()).isEqualTo(SessionStatus.TERMINATED);
        verify(detailService).generateDetail(eq(activeSession), eq(bill), eq(ChargingDetail.DetailEndType.USER_END));
    }

    // ── 查询方法 ──

    @Test
    @DisplayName("findActiveByPile — 委托 repository")
    void findActiveByPile_DelegatesToRepository() {
        when(sessionRepository.findByPileIdAndStatus(10L, SessionStatus.CHARGING))
                .thenReturn(Optional.of(activeSession));

        Optional<ChargingSession> result = sessionService.findActiveByPile(10L);

        assertThat(result).isPresent();
        assertThat(result.get().getStatus()).isEqualTo(SessionStatus.CHARGING);
    }

    @Test
    @DisplayName("findByOwner — 返回该车主所有会话")
    void findByOwner_ReturnsOwnerSessions() {
        when(sessionRepository.findByVehicle_Owner_Id(200L))
                .thenReturn(List.of(activeSession));

        List<ChargingSession> result = sessionService.findByOwner(200L);

        assertThat(result).hasSize(1);
    }

    @Test
    @DisplayName("findAllCharging — 返回所有充电中的会话")
    void findAllCharging_ReturnsChargingSessions() {
        when(sessionRepository.findByStatus(SessionStatus.CHARGING))
                .thenReturn(List.of(activeSession));

        List<ChargingSession> result = sessionService.findAllCharging();

        assertThat(result).hasSize(1);
    }
}
