package com.bupt.charging.service;

import com.bupt.charging.config.WebSocketPushService;
import com.bupt.charging.entity.*;
import com.bupt.charging.repository.BillRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * BillingService 扩展测试 — 边界 & 异常路径
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("BillingService — 扩展测试（边界 & 异常路径）")
class BillingServiceExtendedTest {

    @Mock private BillRepository billRepository;
    @Mock private WebSocketPushService pushService;
    @Mock private OvertimeService overtimeService;
    @Mock private ConfigService configService;

    @InjectMocks private BillingService billingService;

    private ChargingSession session;
    private ChargingPile fastPile;
    private Bill bill;

    @BeforeEach
    void setUp() {
        fastPile = new ChargingPile();
        fastPile.setId(10L);
        fastPile.setPileNumber("P01");
        fastPile.setType(PileType.FAST);

        session = new ChargingSession();
        session.setId(1L);
        session.setSessionNumber("SES-001");
        session.setPile(fastPile);
        session.setStatus(SessionStatus.CHARGING);
        session.setEnergyConsumed(30.0);

        bill = new Bill();
        bill.setId(1L);
        bill.setBillNumber("BIL-001");
        bill.setSession(session);
        bill.setStatus(BillStatus.UNPAID);
        bill.setTotalAmount(54.0);

        ChargingConfig cfg = new ChargingConfig();
        cfg.setFaultFreeCharging(false);
        lenient().when(configService.get()).thenReturn(cfg);
    }

    // ==================== generateBill ====================

    @Test
    @DisplayName("生成账单 — 已有账单直接返回（幂等）")
    void testGenerateBill_ExistingBill_ReturnsExisting() {
        when(billRepository.findBySessionId(session.getId())).thenReturn(Optional.of(bill));

        Bill result = billingService.generateBill(session);

        assertThat(result).isSameAs(bill);
        verify(billRepository, never()).save(any());
    }

    @Test
    @DisplayName("生成账单 — 并发插入异常时降级返回已有账单")
    void testGenerateBill_ConcurrentInsert_HandlesException() {
        when(billRepository.findBySessionId(session.getId()))
                .thenReturn(Optional.empty(), Optional.of(bill));
        when(billRepository.save(any(Bill.class))).thenThrow(new DataIntegrityViolationException("并发"));

        Bill result = billingService.generateBill(session);

        assertThat(result).isSameAs(bill);
    }

    @Test
    @DisplayName("生成账单 — 峰时启动（10:00-15:00）使用峰时电价")
    void testGenerateBill_PeakHour_CalculatesPeakPrice() {
        // 构造峰时 14:00 开始充电的 session
        session.setStartTime(LocalDateTime.of(2026, 5, 21, 14, 0, 0));
        when(billRepository.findBySessionId(session.getId())).thenReturn(Optional.empty());
        when(billRepository.save(any(Bill.class))).thenAnswer(inv -> inv.getArgument(0));

        Bill result = billingService.generateBill(session);

        // 峰时电价 1.0 元/kWh，服务费 0.8 元/kWh
        // 30 kWh × 1.0 = 30.0（充电费）+ 30 × 0.8 = 24.0（服务费）= 54.0
        assertThat(result.getTotalAmount()).isEqualTo(54.0);
        assertThat(result.getItems()).isNotEmpty();
    }

    @Test
    @DisplayName("生成账单 — 谷时启动（23:00-07:00）使用谷时电价")
    void testGenerateBill_ValleyHour_CalculatesValleyPrice() {
        session.setStartTime(LocalDateTime.of(2026, 5, 21, 2, 0, 0));
        when(billRepository.findBySessionId(session.getId())).thenReturn(Optional.empty());
        when(billRepository.save(any(Bill.class))).thenAnswer(inv -> inv.getArgument(0));

        Bill result = billingService.generateBill(session);

        // 谷时电价 0.4 元/kWh，服务费 0.8 元/kWh
        // 30 × 0.4 = 12.0（充电费）+ 30 × 0.8 = 24.0（服务费）= 36.0
        assertThat(result.getTotalAmount()).isEqualTo(36.0);
    }

    // ==================== payBill ====================

    @Test
    @DisplayName("支付账单 — 账单不存在抛异常")
    void testPayBill_NotFound_Throws() {
        when(billRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> billingService.payBill(99L));
    }

    @Test
    @DisplayName("支付账单 — 支付后推送账单并结清超时")
    void testPayBill_Normal_PushesAndSettlesOvertime() {
        when(billRepository.findById(bill.getId())).thenReturn(Optional.of(bill));
        when(billRepository.save(any())).thenReturn(bill);
        doNothing().when(overtimeService).markOvertimeAsSettled(session.getId());

        Bill result = billingService.payBill(bill.getId());

        assertThat(result.getStatus()).isEqualTo(BillStatus.PAID);
        verify(pushService).pushBills(result);
        verify(overtimeService).markOvertimeAsSettled(session.getId());
    }

    // ==================== addOvertimeFee ====================

    @Test
    @DisplayName("追加超时费 — 正常追加到账单明细")
    void testAddOvertimeFee_Normal_AddsItem() {
        when(billRepository.save(any(Bill.class))).thenAnswer(inv -> inv.getArgument(0));

        billingService.addOvertimeFee(bill, 15);

        assertThat(bill.getItems()).hasSize(1);
        assertThat(bill.getItems().get(0).getItemType()).isEqualTo(BillItemType.OVERTIME_FEE);
        assertThat(bill.getTotalAmount()).isGreaterThan(54.0); // 原金额 + 超时费
        verify(billRepository).save(bill);
    }

    // ==================== 查询方法 ====================

    @Test
    @DisplayName("findBySessionId — 存在返回账单")
    void testFindBySessionId_Found_ReturnsBill() {
        when(billRepository.findBySessionId(session.getId())).thenReturn(Optional.of(bill));

        Optional<Bill> result = billingService.findBySessionId(session.getId());

        assertThat(result).isPresent();
        assertThat(result.get().getId()).isEqualTo(bill.getId());
    }

    @Test
    @DisplayName("findBySessionId — 不存在返回空")
    void testFindBySessionId_NotFound_ReturnsEmpty() {
        when(billRepository.findBySessionId(99L)).thenReturn(Optional.empty());

        Optional<Bill> result = billingService.findBySessionId(99L);

        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("findById — 存在返回账单")
    void testFindById_Found_ReturnsBill() {
        when(billRepository.findById(bill.getId())).thenReturn(Optional.of(bill));

        Optional<Bill> result = billingService.findById(bill.getId());

        assertThat(result).isPresent();
        assertThat(result.get().getId()).isEqualTo(bill.getId());
    }
}
