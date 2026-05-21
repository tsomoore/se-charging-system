package com.bupt.charging.service;

import com.bupt.charging.config.WebSocketPushService;
import com.bupt.charging.entity.*;
import com.bupt.charging.repository.ChargingRequestRepository;
import com.bupt.charging.repository.ChargingSessionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

/**
 * RequestService 单元测试 — 充电请求提交、取消、修改
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("RequestService — 充电请求服务")
class RequestServiceTest {

    @Mock private ChargingRequestRepository requestRepository;
    @Mock private ChargingSessionRepository sessionRepository;
    @Mock private VehicleService vehicleService;
    @Mock private PileService pileService;
    @Mock private QueueService queueService;
    @Mock private SessionService sessionService;
    @Mock private SchedulingService schedulingService;
    @Mock private WebSocketPushService pushService;
    @Mock private ConfigService configService;

    @InjectMocks
    private RequestService requestService;

    private User owner;
    private Vehicle vehicle;
    private ChargingRequest pendingRequest;
    private ChargingRequest queuedRequest;
    private ChargingRequest inProgressRequest;

    @BeforeEach
    void setUp() {
        // 充电站默认启用，避免 stationEnabled 检查拦截
        ChargingConfig mockConfig = new ChargingConfig();
        mockConfig.setStationEnabled(true);
        lenient().when(configService.get()).thenReturn(mockConfig);

        owner = new User();
        owner.setId(10L);
        owner.setUsername("owner1");

        vehicle = new Vehicle();
        vehicle.setId(100L);
        vehicle.setPlateNumber("京A12345");
        vehicle.setOwner(owner);

        pendingRequest = new ChargingRequest();
        pendingRequest.setId(1L);
        pendingRequest.setRequestNumber("REQ-001");
        pendingRequest.setRequestedPileType(PileType.FAST);
        pendingRequest.setStatus(RequestStatus.PENDING);
        pendingRequest.setSubmitter(owner);
        pendingRequest.setVehicle(vehicle);

        queuedRequest = new ChargingRequest();
        queuedRequest.setId(2L);
        queuedRequest.setRequestNumber("REQ-002");
        queuedRequest.setRequestedPileType(PileType.SLOW);
        queuedRequest.setStatus(RequestStatus.QUEUED);
        queuedRequest.setSubmitter(owner);
        queuedRequest.setVehicle(vehicle);
        queuedRequest.setQueueNumber("T1");

        inProgressRequest = new ChargingRequest();
        inProgressRequest.setId(3L);
        inProgressRequest.setRequestNumber("REQ-003");
        inProgressRequest.setRequestedPileType(PileType.FAST);
        inProgressRequest.setStatus(RequestStatus.IN_PROGRESS);
        inProgressRequest.setSubmitter(owner);
        inProgressRequest.setVehicle(vehicle);
    }

    // ── submitRequest ──

    @Test
    @DisplayName("提交请求 — 正常提交返回 PENDING 请求")
    void submitRequest_Normal_ReturnsRequest() {
        when(vehicleService.findById(100L)).thenReturn(Optional.of(vehicle));
        when(requestRepository.countBySubmitterIdAndStatusIn(eq(10L), anyList())).thenReturn(0L);
        when(requestRepository.save(any(ChargingRequest.class))).thenAnswer(inv -> inv.getArgument(0));

        ChargingRequest result = requestService.submitRequest(owner, 100L, PileType.FAST, 60.0);

        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo(RequestStatus.PENDING);
        assertThat(result.getRequestedPileType()).isEqualTo(PileType.FAST);
        assertThat(result.getVehicle()).isEqualTo(vehicle);
        assertThat(result.getRequestNumber()).startsWith("REQ-");
    }

    @Test
    @DisplayName("提交请求 — 车辆不存在抛异常")
    void submitRequest_VehicleNotFound_Throws() {
        when(vehicleService.findById(999L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> requestService.submitRequest(owner, 999L, PileType.FAST, 60.0));
    }

    @Test
    @DisplayName("提交请求 — 车辆不属于当前用户抛异常")
    void submitRequest_WrongOwner_Throws() {
        User otherOwner = new User();
        otherOwner.setId(99L);
        vehicle.setOwner(otherOwner);
        when(vehicleService.findById(100L)).thenReturn(Optional.of(vehicle));

        assertThrows(IllegalArgumentException.class,
                () -> requestService.submitRequest(owner, 100L, PileType.FAST, 60.0));
    }

    @Test
    @DisplayName("提交请求 — 已有进行中的请求抛异常")
    void submitRequest_ActiveRequestExists_Throws() {
        when(vehicleService.findById(100L)).thenReturn(Optional.of(vehicle));
        when(requestRepository.countBySubmitterIdAndStatusIn(eq(10L), anyList())).thenReturn(1L);

        assertThrows(IllegalStateException.class,
                () -> requestService.submitRequest(owner, 100L, PileType.FAST, 60.0));
    }

    // ── cancelRequest ──

    @Test
    @DisplayName("取消排队中的请求 — 成功取消并从队列移除")
    void cancelRequest_Queued_CancelsSuccessfully() {
        when(requestRepository.findById(2L)).thenReturn(Optional.of(queuedRequest));
        when(requestRepository.save(any())).thenReturn(queuedRequest);

        requestService.cancelRequest(2L, owner);

        assertThat(queuedRequest.getStatus()).isEqualTo(RequestStatus.CANCELLED);
        verify(queueService).cancelQueuing(2L);
    }

    @Test
    @DisplayName("取消请求 — 无权取消他人请求抛异常")
    void cancelRequest_NotOwner_Throws() {
        User other = new User();
        other.setId(99L);
        when(requestRepository.findById(2L)).thenReturn(Optional.of(queuedRequest));

        assertThrows(IllegalArgumentException.class,
                () -> requestService.cancelRequest(2L, other));
    }

    @Test
    @DisplayName("取消请求 — 已进入充电阶段不可取消")
    void cancelRequest_AlreadyCharging_Throws() {
        ChargingSession session = new ChargingSession();
        session.setId(1L);
        inProgressRequest.setSession(session);
        when(requestRepository.findById(3L)).thenReturn(Optional.of(inProgressRequest));

        assertThrows(IllegalStateException.class,
                () -> requestService.cancelRequest(3L, owner));
    }

    // ── modifyMode ──

    @Test
    @DisplayName("修改充电模式 — 等候区中从慢充改为快充")
    void modifyMode_QueuedToFast_ChangesType() {
        when(requestRepository.findById(2L)).thenReturn(Optional.of(queuedRequest));

        requestService.modifyMode(2L, owner, PileType.FAST);

        assertThat(queuedRequest.getRequestedPileType()).isEqualTo(PileType.FAST);
        verify(queueService).leaveSharedWaiting(2L);
        verify(queueService).enterSharedWaiting(queuedRequest);
    }

    @Test
    @DisplayName("修改充电模式 — 非等候区状态抛异常")
    void modifyMode_NotQueued_Throws() {
        when(requestRepository.findById(1L)).thenReturn(Optional.of(pendingRequest));

        assertThrows(IllegalStateException.class,
                () -> requestService.modifyMode(1L, owner, PileType.SLOW));
    }

    // ── modifyKwh ──

    @Test
    @DisplayName("修改充电量 — 等候区更新充电量")
    void modifyRequestedKwh_Queued_UpdatesKwh() {
        when(requestRepository.findById(2L)).thenReturn(Optional.of(queuedRequest));
        when(requestRepository.save(any())).thenReturn(queuedRequest);

        ChargingRequest result = requestService.modifyRequestedKwh(2L, owner, 80.0);

        assertThat(result.getRequestedKwh()).isEqualTo(80.0);
    }

    @Test
    @DisplayName("修改充电量 — 非正数抛异常")
    void modifyRequestedKwh_NonPositive_Throws() {
        when(requestRepository.findById(2L)).thenReturn(Optional.of(queuedRequest));

        assertThrows(IllegalArgumentException.class,
                () -> requestService.modifyRequestedKwh(2L, owner, 0.0));
    }

    // ── endCharging ──

    @Test
    @DisplayName("主动结束充电 — 终止活跃会话")
    void endCharging_Normal_TerminatesSession() {
        inProgressRequest.setAssignedPile(new ChargingPile());
        inProgressRequest.getAssignedPile().setId(10L);

        ChargingSession activeSession = new ChargingSession();
        activeSession.setId(5L);
        activeSession.setStatus(SessionStatus.CHARGING);

        when(requestRepository.findById(3L)).thenReturn(Optional.of(inProgressRequest));
        when(sessionRepository.findByRequestId(3L)).thenReturn(Optional.of(activeSession));

        requestService.endCharging(3L, owner);

        verify(sessionService).terminateSession(5L);
    }

    @Test
    @DisplayName("主动结束充电 — 非充电中状态抛异常")
    void endCharging_NotInProgress_Throws() {
        when(requestRepository.findById(1L)).thenReturn(Optional.of(pendingRequest));

        assertThrows(IllegalStateException.class,
                () -> requestService.endCharging(1L, owner));
    }

    // ── 查询方法 ──

    @Test
    @DisplayName("findBySubmitter — 返回车主所有请求")
    void findBySubmitter_ReturnsOwnerRequests() {
        when(requestRepository.findBySubmitterId(10L))
                .thenReturn(List.of(pendingRequest, queuedRequest));

        List<ChargingRequest> result = requestService.findBySubmitter(10L);

        assertThat(result).hasSize(2);
    }

    @Test
    @DisplayName("findPendingByType — 委托 repository")
    void findPendingByType_Delegates() {
        when(requestRepository.findByRequestedPileTypeAndStatus(PileType.FAST, RequestStatus.PENDING))
                .thenReturn(List.of(pendingRequest));

        List<ChargingRequest> result = requestService.findPendingByType(PileType.FAST);

        assertThat(result).hasSize(1);
    }
}
