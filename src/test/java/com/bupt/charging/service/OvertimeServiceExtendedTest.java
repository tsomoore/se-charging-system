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
import org.springframework.dao.DataIntegrityViolationException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * OvertimeService 扩展测试 — 边界 & 异常路径
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("OvertimeService — 扩展测试（边界 & 异常路径）")
class OvertimeServiceExtendedTest {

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

    // ==================== recordExpectedLeave ====================

    @Test
    @DisplayName("记录应离场 — 已有记录则跳过")
    void testRecordExpectedLeave_ExistingRecord_Skips() {
        when(overtimeRepository.findBySessionId(session.getId())).thenReturn(Optional.of(overtimeRecord));

        overtimeService.recordExpectedLeave(session, 15);

        verify(overtimeRepository, never()).save(any());
    }

    @Test
    @DisplayName("记录应离场 — 并发插入异常被捕获")
    void testRecordExpectedLeave_ConcurrentInsert_HandlesException() {
        when(overtimeRepository.findBySessionId(session.getId())).thenReturn(Optional.empty());
        when(overtimeRepository.save(any(ParkingOvertimeRecord.class)))
                .thenThrow(new DataIntegrityViolationException("唯一约束冲突"));

        // 不应抛出异常
        overtimeService.recordExpectedLeave(session, 15);

        verify(overtimeRepository).save(any());
    }

    // ==================== recordActualLeave ====================

    @Test
    @DisplayName("车辆驶离 — 超时但找不到账单仍记录超时")
    void testRecordActualLeave_OvertimeBillNotFound_StillRecords() {
        overtimeRecord.setShouldLeaveAt(LocalDateTime.now().minusMinutes(20));
        when(overtimeRepository.findBySessionId(session.getId())).thenReturn(Optional.of(overtimeRecord));
        when(overtimeRepository.save(any())).thenReturn(overtimeRecord);
        when(billingService.findBySessionId(session.getId())).thenReturn(Optional.empty());
        when(pileService.listAll()).thenReturn(List.of());

        double minutes = overtimeService.recordActualLeave(session.getId());

        assertThat(minutes).isGreaterThanOrEqualTo(20);
        assertThat(overtimeRecord.getOvertimeMinutes()).isGreaterThanOrEqualTo(20);
        // 找不到账单时不应调用 addOvertimeFee
        verify(billingService, never()).addOvertimeFee(any(), anyInt());
    }

    // ==================== payOvertime ====================

    @Test
    @DisplayName("缴纳超时费 — 已缴费再次缴纳不抛异常")
    void testPayOvertime_AlreadyPaid_DoesNotThrow() {
        overtimeRecord.setPaid(true);
        when(overtimeRepository.findBySessionId(session.getId())).thenReturn(Optional.of(overtimeRecord));
        when(overtimeRepository.save(any())).thenReturn(overtimeRecord);

        overtimeService.payOvertime(session.getId());

        assertThat(overtimeRecord.getPaid()).isTrue();
        // 确认 save 被调用了（即使已缴也会更新）
        verify(overtimeRepository).save(any());
    }

    // ==================== markOvertimeAsSettled ====================

    @Test
    @DisplayName("自动结清 — 无超时时标记已缴费")
    void testMarkOvertimeAsSettled_NoOvertime_MarksPaid() {
        overtimeRecord.setOvertimeMinutes(null);
        when(overtimeRepository.findBySessionId(session.getId())).thenReturn(Optional.of(overtimeRecord));
        when(overtimeRepository.save(any())).thenReturn(overtimeRecord);

        overtimeService.markOvertimeAsSettled(session.getId());

        assertThat(overtimeRecord.getPaid()).isTrue();
        assertThat(overtimeRecord.getActualLeaveAt()).isNotNull();
    }

    @Test
    @DisplayName("自动结清 — 有超时保留未缴费状态")
    void testMarkOvertimeAsSettled_HasOvertime_KeepsUnpaid() {
        overtimeRecord.setOvertimeMinutes(30);
        overtimeRecord.setPaid(false);
        when(overtimeRepository.findBySessionId(session.getId())).thenReturn(Optional.of(overtimeRecord));
        when(overtimeRepository.save(any())).thenReturn(overtimeRecord);

        overtimeService.markOvertimeAsSettled(session.getId());

        assertThat(overtimeRecord.getPaid()).isFalse();
        assertThat(overtimeRecord.getActualLeaveAt()).isNotNull();
    }

    @Test
    @DisplayName("自动结清 — 记录不存在不抛异常")
    void testMarkOvertimeAsSettled_NoRecord_DoesNothing() {
        when(overtimeRepository.findBySessionId(session.getId())).thenReturn(Optional.empty());

        overtimeService.markOvertimeAsSettled(session.getId());

        verify(overtimeRepository, never()).save(any());
    }

    // ==================== findUnpaidOvertime ====================

    @Test
    @DisplayName("findUnpaidOvertime — 无未缴费记录返回空列表")
    void testFindUnpaidOvertime_Empty_ReturnsEmptyList() {
        when(overtimeRepository.findByPaidFalse()).thenReturn(List.of());

        List<ParkingOvertimeRecord> result = overtimeService.findUnpaidOvertime();

        assertThat(result).isEmpty();
    }
}
