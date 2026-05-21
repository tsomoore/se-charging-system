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

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * FaultService 单元测试 — 故障确认制流程
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FaultService — 故障处理服务（确认制）")
class FaultServiceTest {

    @Mock private FaultRecordRepository faultRecordRepository;
    @Mock private PileService pileService;
    @Mock private SessionService sessionService;
    @Mock private QueueService queueService;
    @Mock private SchedulingService schedulingService;
    @Mock private WebSocketPushService pushService;

    @InjectMocks
    private FaultService faultService;

    private User admin;
    private ChargingPile pile;
    private ChargingSession activeSession;
    private FaultRecord pendingFault;
    private FaultRecord confirmedFault;

    @BeforeEach
    void setUp() {
        admin = new User();
        admin.setId(1L);
        admin.setUsername("admin");
        admin.setRole(UserRole.ADMIN);

        pile = new ChargingPile();
        pile.setId(10L);
        pile.setPileNumber("P01");
        pile.setType(PileType.FAST);
        pile.setStatus(PileStatus.AVAILABLE);

        activeSession = new ChargingSession();
        activeSession.setId(100L);
        activeSession.setSessionNumber("SES-001");
        activeSession.setPile(pile);

        pendingFault = new FaultRecord();
        pendingFault.setId(1L);
        pendingFault.setPile(pile);
        pendingFault.setDescription("电源故障");
        pendingFault.setResolved(false);
        pendingFault.setStatus(FaultStatus.PENDING);
        pendingFault.setReportedBy(admin);

        confirmedFault = new FaultRecord();
        confirmedFault.setId(2L);
        confirmedFault.setPile(pile);
        confirmedFault.setDescription("屏幕无显示");
        confirmedFault.setResolved(false);
        confirmedFault.setStatus(FaultStatus.CONFIRMED);
        confirmedFault.setReportedBy(admin);
    }

    // ── reportFault ──

    @Test
    @DisplayName("报告故障 — 仅创建 PENDING 记录，不影响桩")
    void reportFault_Normal_CreatesPendingRecord() {
        when(pileService.findById(10L)).thenReturn(Optional.of(pile));
        when(faultRecordRepository.save(any(FaultRecord.class))).thenAnswer(inv -> inv.getArgument(0));

        FaultRecord result = faultService.reportFault(10L, "电源故障", admin);

        assertThat(result).isNotNull();
        assertThat(result.getDescription()).isEqualTo("电源故障");
        assertThat(result.getStatus()).isEqualTo(FaultStatus.PENDING);
        assertThat(result.getResolved()).isFalse();

        // 不应标记桩为故障，不应中断会话
        verify(pileService, never()).markFault(anyLong());
        verify(sessionService, never()).interruptSession(anyLong(), anyString());
    }

    @Test
    @DisplayName("报告故障 — 桩不存在抛异常")
    void reportFault_PileNotFound_Throws() {
        when(pileService.findById(99L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> faultService.reportFault(99L, "故障", admin));
    }

    // ── confirmFault ──

    @Test
    @DisplayName("确认故障 — 标记桩 FAULT + 中断会话 + 转移排队")
    void confirmFault_Normal_MarksFault() {
        when(faultRecordRepository.findById(1L)).thenReturn(Optional.of(pendingFault));
        when(faultRecordRepository.save(any())).thenReturn(pendingFault);
        when(sessionService.findActiveByPile(10L)).thenReturn(Optional.of(activeSession));
        when(queueService.getPileQueue(10L)).thenReturn(List.of());
        when(pileService.findById(10L)).thenReturn(Optional.of(pile));
        when(pileService.listAll()).thenReturn(List.of());
        when(queueService.getSharedWaiting(any())).thenReturn(List.of());

        faultService.confirmFault(1L);

        assertThat(pendingFault.getStatus()).isEqualTo(FaultStatus.CONFIRMED);
        verify(pileService).markFault(10L);
        verify(sessionService).interruptSession(eq(100L), anyString());
        verify(pushService).pushPileStatus(any());
        verify(pushService).pushAllPiles(any());
    }

    @Test
    @DisplayName("确认故障 — 无活跃会话时不调用中断")
    void confirmFault_NoActiveSession_SkipsInterrupt() {
        when(faultRecordRepository.findById(1L)).thenReturn(Optional.of(pendingFault));
        when(faultRecordRepository.save(any())).thenReturn(pendingFault);
        when(sessionService.findActiveByPile(10L)).thenReturn(Optional.empty());
        when(queueService.getPileQueue(10L)).thenReturn(List.of());
        when(pileService.findById(10L)).thenReturn(Optional.of(pile));
        when(pileService.listAll()).thenReturn(List.of());
        when(queueService.getSharedWaiting(any())).thenReturn(List.of());

        faultService.confirmFault(1L);

        verify(sessionService, never()).interruptSession(anyLong(), anyString());
    }

    @Test
    @DisplayName("确认故障 — 非 PENDING 状态抛异常")
    void confirmFault_NotPending_Throws() {
        when(faultRecordRepository.findById(2L)).thenReturn(Optional.of(confirmedFault));

        assertThrows(IllegalStateException.class,
                () -> faultService.confirmFault(2L));
    }

    // ── rejectFault ──

    @Test
    @DisplayName("驳回故障 — 状态变为 REJECTED")
    void rejectFault_Normal_Rejects() {
        when(faultRecordRepository.findById(1L)).thenReturn(Optional.of(pendingFault));
        when(faultRecordRepository.save(any())).thenReturn(pendingFault);

        faultService.rejectFault(1L, "误报，桩正常运行");

        assertThat(pendingFault.getStatus()).isEqualTo(FaultStatus.REJECTED);
        assertThat(pendingFault.getRejectReason()).isEqualTo("误报，桩正常运行");
        // 不应影响桩
        verify(pileService, never()).markFault(anyLong());
        verify(sessionService, never()).interruptSession(anyLong(), anyString());
    }

    @Test
    @DisplayName("驳回故障 — 非 PENDING 状态抛异常")
    void rejectFault_NotPending_Throws() {
        when(faultRecordRepository.findById(2L)).thenReturn(Optional.of(confirmedFault));

        assertThrows(IllegalStateException.class,
                () -> faultService.rejectFault(2L, "误报"));
    }

    // ── resolveFault ──

    @Test
    @DisplayName("解决故障 — 标记已解决并恢复桩")
    void resolveFault_Normal_Resolves() {
        when(faultRecordRepository.findById(2L)).thenReturn(Optional.of(confirmedFault));
        when(faultRecordRepository.save(any())).thenReturn(confirmedFault);
        when(pileService.findById(10L)).thenReturn(Optional.of(pile));
        when(pileService.listAll()).thenReturn(List.of());
        when(queueService.getSharedWaiting(any())).thenReturn(List.of());
        doNothing().when(schedulingService).scheduleAllFromShared(any());

        faultService.resolveFault(2L);

        assertThat(confirmedFault.getResolved()).isTrue();
        assertThat(confirmedFault.getStatus()).isEqualTo(FaultStatus.RESOLVED);
        assertThat(confirmedFault.getResolvedAt()).isNotNull();
        verify(pileService).markAvailable(10L);
    }

    @Test
    @DisplayName("解决故障 — 故障记录不存在抛异常")
    void resolveFault_RecordNotFound_Throws() {
        when(faultRecordRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> faultService.resolveFault(99L));
    }

    @Test
    @DisplayName("解决故障 — 已解决的故障再次解决抛异常")
    void resolveFault_AlreadyResolved_Throws() {
        confirmedFault.setStatus(FaultStatus.RESOLVED);
        when(faultRecordRepository.findById(2L)).thenReturn(Optional.of(confirmedFault));

        assertThrows(IllegalStateException.class,
                () -> faultService.resolveFault(2L));
    }

    @Test
    @DisplayName("解决故障 — PENDING 状态不能解决")
    void resolveFault_Pending_Throws() {
        when(faultRecordRepository.findById(1L)).thenReturn(Optional.of(pendingFault));

        assertThrows(IllegalStateException.class,
                () -> faultService.resolveFault(1L));
    }

    // ── 查询方法 ──

    @Test
    @DisplayName("findUnresolved — 返回 PENDING + CONFIRMED")
    void findUnresolved_ReturnsPendingAndConfirmed() {
        when(faultRecordRepository.findByStatusIn(anyList()))
                .thenReturn(List.of(pendingFault, confirmedFault));

        List<FaultRecord> result = faultService.findUnresolved();

        assertThat(result).hasSize(2);
    }

    @Test
    @DisplayName("findByPile — 按桩查故障")
    void findByPile_ReturnsPileFaults() {
        when(faultRecordRepository.findByPileIdOrderByReportedAtDesc(10L))
                .thenReturn(List.of(pendingFault));

        List<FaultRecord> result = faultService.findByPile(10L);

        assertThat(result).hasSize(1);
    }
}
