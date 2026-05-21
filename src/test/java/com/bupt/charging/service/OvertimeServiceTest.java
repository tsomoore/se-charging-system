package com.bupt.charging.service;

import com.bupt.charging.config.WebSocketPushService;
import com.bupt.charging.entity.*;
import com.bupt.charging.repository.ParkingOvertimeRecordRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * OvertimeService 单元测试 — 超时停车记录与费用
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("OvertimeService — 超时停车服务")
class OvertimeServiceTest {

    @Mock private ParkingOvertimeRecordRepository overtimeRepository;
    @Mock private BillingService billingService;
    @Mock private PileService pileService;
    @Mock private WebSocketPushService pushService;

    @InjectMocks
    private OvertimeService overtimeService;

    private ChargingSession session;
    private ParkingOvertimeRecord overtimeRecord;
    private Bill bill;

    @BeforeEach
    void setUp() {
        session = new ChargingSession();
        session.setId(1L);
        session.setSessionNumber("SES-001");
        session.setEndTime(LocalDateTime.now().minusMinutes(15));

        overtimeRecord = new ParkingOvertimeRecord();
        overtimeRecord.setId(1L);
        overtimeRecord.setSession(session);
        overtimeRecord.setShouldLeaveAt(LocalDateTime.now().minusMinutes(10));
        overtimeRecord.setPaid(false);

        bill = new Bill();
        bill.setId(1L);
        bill.setBillNumber("BIL-001");
    }

    // ── recordExpectedLeave ──

    @Test
    @DisplayName("记录应离场时间 — 正常保存记录")
    void recordExpectedLeave_Normal_SavesRecord() {
        when(overtimeRepository.save(any(ParkingOvertimeRecord.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        overtimeService.recordExpectedLeave(session, 15);

        verify(overtimeRepository).save(any(ParkingOvertimeRecord.class));
    }

    @Test
    @DisplayName("记录应离场时间 — endTime 为 null 时直接返回")
    void recordExpectedLeave_NullEndTime_Returns() {
        session.setEndTime(null);

        overtimeService.recordExpectedLeave(session, 10);

        verify(overtimeRepository, never()).save(any());
    }

    // ── recordActualLeave ──

    @Test
    @DisplayName("车辆驶离 — 超时时计算费用")
    void recordActualLeave_Overtime_CalculatesFee() {
        // shouldLeaveAt 设为 20 分钟前，actualLeave 是 now() → 约超时 20 分钟
        overtimeRecord.setShouldLeaveAt(LocalDateTime.now().minusMinutes(20));
        when(overtimeRepository.findBySessionId(1L)).thenReturn(Optional.of(overtimeRecord));
        when(overtimeRepository.save(any())).thenReturn(overtimeRecord);
        when(billingService.findBySessionId(1L)).thenReturn(Optional.of(bill));
        when(pileService.listAll()).thenReturn(List.of());

        double minutes = overtimeService.recordActualLeave(1L);

        assertThat(minutes).isGreaterThanOrEqualTo(20);
        assertThat(overtimeRecord.getOvertimeMinutes()).isGreaterThanOrEqualTo(20);
        verify(billingService).addOvertimeFee(eq(bill), anyInt());
        verify(pushService).pushAllPiles(any());
    }

    @Test
    @DisplayName("车辆驶离 — 未超时不计费")
    void recordActualLeave_NoOvertime_ReturnsZero() {
        // shouldLeaveAt 设为未来 → 未超时
        overtimeRecord.setShouldLeaveAt(LocalDateTime.now().plusMinutes(30));
        when(overtimeRepository.findBySessionId(1L)).thenReturn(Optional.of(overtimeRecord));
        when(overtimeRepository.save(any())).thenReturn(overtimeRecord);
        when(pileService.listAll()).thenReturn(List.of());

        double minutes = overtimeService.recordActualLeave(1L);

        assertThat(minutes).isEqualTo(0.0);
        assertThat(overtimeRecord.getOvertimeMinutes()).isEqualTo(0);
        verify(billingService, never()).addOvertimeFee(any(), anyInt());
    }

    @Test
    @DisplayName("车辆驶离 — 无超时记录抛异常")
    void recordActualLeave_NoRecord_Throws() {
        when(overtimeRepository.findBySessionId(99L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> overtimeService.recordActualLeave(99L));
    }

    // ── payOvertime ──

    @Test
    @DisplayName("缴纳超时费 — 标记已缴费")
    void payOvertime_Normal_MarksPaid() {
        when(overtimeRepository.findBySessionId(1L)).thenReturn(Optional.of(overtimeRecord));
        when(overtimeRepository.save(any())).thenReturn(overtimeRecord);

        overtimeService.payOvertime(1L);

        assertThat(overtimeRecord.getPaid()).isTrue();
    }

    @Test
    @DisplayName("缴纳超时费 — 无记录抛异常")
    void payOvertime_NoRecord_Throws() {
        when(overtimeRepository.findBySessionId(99L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> overtimeService.payOvertime(99L));
    }

    // ── 查询方法 ──

    @Test
    @DisplayName("findUnpaidOvertime — 返回未缴费记录")
    void findUnpaidOvertime_ReturnsUnpaidRecords() {
        when(overtimeRepository.findByPaidFalse()).thenReturn(List.of(overtimeRecord));

        List<ParkingOvertimeRecord> result = overtimeService.findUnpaidOvertime();

        assertThat(result).hasSize(1);
    }

    @Test
    @DisplayName("findBySession — 返回指定会话记录")
    void findBySession_ReturnsSessionRecord() {
        when(overtimeRepository.findBySessionId(1L)).thenReturn(Optional.of(overtimeRecord));

        Optional<ParkingOvertimeRecord> result = overtimeService.findBySession(1L);

        assertThat(result).isPresent();
    }
}
