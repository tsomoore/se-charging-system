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

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * RequestService 扩展测试 — 边界 & 异常路径
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("RequestService — 扩展测试（边界 & 异常路径）")
class RequestServiceExtendedTest {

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
    private User otherUser;
    private Vehicle vehicle;
    private ChargingRequest pendingRequest;
    private ChargingRequest queuedRequest;
    private ChargingRequest inProgressRequest;
    private ChargingPile pile;

    @BeforeEach
    void setUp() {
        ChargingConfig enabledConfig = new ChargingConfig();
        enabledConfig.setStationEnabled(true);
        lenient().when(configService.get()).thenReturn(enabledConfig);

        owner = new User();
        owner.setId(10L);
        owner.setUsername("owner");

        otherUser = new User();
        otherUser.setId(99L);
        otherUser.setUsername("other");

        vehicle = new Vehicle();
        vehicle.setId(100L);
        vehicle.setPlateNumber("京A12345");
        vehicle.setOwner(owner);

        pile = new ChargingPile();
        pile.setId(50L);
        pile.setPileNumber("P05");
        pile.setType(PileType.FAST);
        pile.setStatus(PileStatus.AVAILABLE);

        pendingRequest = new ChargingRequest();
        pendingRequest.setId(1L);
        pendingRequest.setRequestNumber("REQ-001");
        pendingRequest.setRequestedPileType(PileType.FAST);
        pendingRequest.setRequestedKwh(60.0);
        pendingRequest.setStatus(RequestStatus.PENDING);
        pendingRequest.setSubmitter(owner);
        pendingRequest.setVehicle(vehicle);

        queuedRequest = new ChargingRequest();
        queuedRequest.setId(2L);
        queuedRequest.setRequestNumber("REQ-002");
        queuedRequest.setRequestedPileType(PileType.FAST);
        queuedRequest.setRequestedKwh(60.0);
        queuedRequest.setStatus(RequestStatus.QUEUED);
        queuedRequest.setSubmitter(owner);
        queuedRequest.setVehicle(vehicle);
        queuedRequest.setQueueNumber("F01");

        inProgressRequest = new ChargingRequest();
        inProgressRequest.setId(3L);
        inProgressRequest.setRequestNumber("REQ-003");
        inProgressRequest.setRequestedPileType(PileType.FAST);
        inProgressRequest.setRequestedKwh(60.0);
        inProgressRequest.setStatus(RequestStatus.IN_PROGRESS);
        inProgressRequest.setSubmitter(owner);
        inProgressRequest.setVehicle(vehicle);
        inProgressRequest.setAssignedPile(pile);
        // IN_PROGRESS 但无 session → 等待到场状态
        inProgressRequest.setSession(null);
    }

    // ==================== submitRequest ====================

    @Test
    @DisplayName("提交请求 — 充电站停运抛出异常")
    void testSubmitRequest_StationDisabled_Throws() {
        ChargingConfig disabledConfig = new ChargingConfig();
        disabledConfig.setStationEnabled(false);
        when(configService.get()).thenReturn(disabledConfig);

        assertThrows(IllegalStateException.class,
                () -> requestService.submitRequest(owner, vehicle.getId(), PileType.FAST, 60.0));
    }

    // ==================== cancelRequest ====================

    @Test
    @DisplayName("取消请求 — PENDING 状态直接取消")
    void testCancelRequest_Pending_Cancels() {
        when(requestRepository.findById(pendingRequest.getId())).thenReturn(Optional.of(pendingRequest));
        when(requestRepository.save(any())).thenReturn(pendingRequest);

        requestService.cancelRequest(pendingRequest.getId(), owner);

        assertThat(pendingRequest.getStatus()).isEqualTo(RequestStatus.CANCELLED);
        verify(queueService, never()).cancelQueuing(anyLong());
        verify(pileService, never()).markAvailable(anyLong());
    }

    @Test
    @DisplayName("取消请求 — IN_PROGRESS（等待到场）释放桩并触发调度")
    void testCancelRequest_InProgressNoSession_ReleasesPile() {
        when(requestRepository.findById(inProgressRequest.getId())).thenReturn(Optional.of(inProgressRequest));
        when(requestRepository.save(any())).thenReturn(inProgressRequest);
        doNothing().when(pileService).markAvailable(pile.getId());
        doNothing().when(schedulingService).triggerNextAssignment(pile);

        requestService.cancelRequest(inProgressRequest.getId(), owner);

        assertThat(inProgressRequest.getStatus()).isEqualTo(RequestStatus.CANCELLED);
        verify(pileService).markAvailable(pile.getId());
        verify(schedulingService).triggerNextAssignment(pile);
    }

    @Test
    @DisplayName("取消请求 — 请求不存在抛异常")
    void testCancelRequest_RequestNotFound_Throws() {
        when(requestRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> requestService.cancelRequest(99L, owner));
    }

    @Test
    @DisplayName("取消请求 — 已完成请求抛异常")
    void testCancelRequest_Completed_Throws() {
        pendingRequest.setStatus(RequestStatus.COMPLETED);
        when(requestRepository.findById(pendingRequest.getId())).thenReturn(Optional.of(pendingRequest));

        assertThrows(IllegalStateException.class,
                () -> requestService.cancelRequest(pendingRequest.getId(), owner));
    }

    // ==================== modifyMode ====================

    @Test
    @DisplayName("修改模式 — 非本人抛异常")
    void testModifyMode_NotOwner_Throws() {
        when(requestRepository.findById(queuedRequest.getId())).thenReturn(Optional.of(queuedRequest));

        assertThrows(IllegalArgumentException.class,
                () -> requestService.modifyMode(queuedRequest.getId(), otherUser, PileType.FAST));
    }

    @Test
    @DisplayName("修改模式 — 请求不存在抛异常")
    void testModifyMode_RequestNotFound_Throws() {
        when(requestRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> requestService.modifyMode(99L, owner, PileType.FAST));
    }

    // ==================== modifyRequestedKwh ====================

    @Test
    @DisplayName("修改充电量 — ASSIGNED 状态成功更新")
    void testModifyRequestedKwh_Assigned_UpdatesSuccessfully() {
        pendingRequest.setStatus(RequestStatus.ASSIGNED);
        when(requestRepository.findById(pendingRequest.getId())).thenReturn(Optional.of(pendingRequest));
        when(requestRepository.save(any())).thenReturn(pendingRequest);

        ChargingRequest result = requestService.modifyRequestedKwh(pendingRequest.getId(), owner, 80.0);

        assertThat(result.getRequestedKwh()).isEqualTo(80.0);
    }

    // ==================== endCharging ====================

    @Test
    @DisplayName("结束充电 — 非本人抛异常")
    void testEndCharging_NotOwner_Throws() {
        when(requestRepository.findById(inProgressRequest.getId())).thenReturn(Optional.of(inProgressRequest));

        assertThrows(IllegalArgumentException.class,
                () -> requestService.endCharging(inProgressRequest.getId(), otherUser));
    }

    // ==================== findById ====================

    @Test
    @DisplayName("findById — 存在返回记录")
    void testFindById_Found_ReturnsRecord() {
        when(requestRepository.findById(pendingRequest.getId())).thenReturn(Optional.of(pendingRequest));

        Optional<ChargingRequest> result = requestService.findById(pendingRequest.getId());

        assertThat(result).isPresent();
        assertThat(result.get().getId()).isEqualTo(pendingRequest.getId());
    }

    // ==================== updateStatus ====================

    @Test
    @DisplayName("updateStatus — 更新状态并保存")
    void testUpdateStatus_UpdatesAndSaves() {
        when(requestRepository.findById(pendingRequest.getId())).thenReturn(Optional.of(pendingRequest));
        when(requestRepository.save(any())).thenReturn(pendingRequest);

        requestService.updateStatus(pendingRequest.getId(), RequestStatus.CANCELLED);

        assertThat(pendingRequest.getStatus()).isEqualTo(RequestStatus.CANCELLED);
        verify(requestRepository).save(pendingRequest);
    }
}
