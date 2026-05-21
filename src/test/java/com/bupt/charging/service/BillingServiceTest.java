package com.bupt.charging.service;

import com.bupt.charging.entity.*;
import com.bupt.charging.repository.BillRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * BillingService 单元测试 — 计费逻辑
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("BillingService — 计费服务")
class BillingServiceTest {

    @Mock private BillRepository billRepository;
    @Mock private com.bupt.charging.config.WebSocketPushService pushService;
    @Mock private OvertimeService overtimeService;
    @Mock private ConfigService configService;

    @InjectMocks
    private BillingService billingService;

    private ChargingSession session;
    private Bill bill;
    private ChargingConfig chargingConfig;

    @BeforeEach
    void setUp() {
        // 模拟充电会话
        session = new ChargingSession();
        session.setId(1L);
        session.setSessionNumber("SES-001");
        session.setEnergyConsumed(30.0); // 30 kWh
        session.setStartTime(LocalDateTime.now().minusMinutes(30));

        // 模拟账单
        bill = new Bill();
        bill.setId(1L);
        bill.setBillNumber("BIL-001");
        bill.setSession(session);
        bill.setTotalAmount(0.0);
        bill.setStatus(BillStatus.UNPAID);
        bill.setItems(new ArrayList<>());

        // 模拟配置（默认不开启故障免费）
        chargingConfig = new ChargingConfig();
        chargingConfig.setFaultFreeCharging(false);
        lenient().when(configService.get()).thenReturn(chargingConfig);
    }

    // ── 生成账单 ──

    @Test
    @DisplayName("生成账单 — 充电费+服务费 按当前时段计算")
    void generateBill_CalculatesChargingFeeCorrectly() {
        when(billRepository.save(any(Bill.class))).thenAnswer(inv -> {
            Bill b = inv.getArgument(0);
            if (b.getItems() == null) b.setItems(new ArrayList<>());
            return b;
        });

        Bill result = billingService.generateBill(session);

        // 30 kWh × 当前电价 + 30 kWh × 0.8 服务费
        assertThat(result.getTotalAmount()).isGreaterThan(0);
        assertThat(result.getStatus()).isEqualTo(BillStatus.UNPAID);
        // 至少有充电费和服务费两项
        assertThat(result.getItems()).hasSizeGreaterThanOrEqualTo(2);
        boolean hasChargingFee = result.getItems().stream()
                .anyMatch(i -> i.getItemType() == BillItemType.CHARGING_FEE);
        boolean hasServiceFee = result.getItems().stream()
                .anyMatch(i -> i.getItemType() == BillItemType.SERVICE_FEE);
        assertThat(hasChargingFee).isTrue();
        assertThat(hasServiceFee).isTrue();
        assertThat(result.getBillNumber()).startsWith("BIL-");
    }

    @Test
    @DisplayName("生成账单 — 含超时停车费")
    void generateBillWithOvertime_ProratesCorrectly() {
        when(billRepository.save(any(Bill.class))).thenAnswer(inv -> inv.getArgument(0));

        // 先生成充电费+服务费账单
        Bill generatedBill = billingService.generateBill(session);

        // 再加超时费：10 分钟 × 0.5 = 5.00
        billingService.addOvertimeFee(generatedBill, 10);

        // 总费用 > 5.00（超时费）
        assertThat(generatedBill.getTotalAmount()).isGreaterThan(5.0);
        // 至少 3 项：充电费 + 服务费 + 超时费
        assertThat(generatedBill.getItems().size()).isGreaterThanOrEqualTo(3);
    }

    @Test
    @DisplayName("生成账单 — 0 电量时充电费为 0")
    void generateBill_ZeroEnergy_ZeroFee() {
        session.setEnergyConsumed(0.0);
        when(billRepository.save(any(Bill.class))).thenAnswer(inv -> inv.getArgument(0));

        Bill result = billingService.generateBill(session);

        assertThat(result.getTotalAmount()).isCloseTo(0.0, within(0.01));
    }

    // ── 支付账单 ──

    @Test
    @DisplayName("支付账单 — 状态变为 PAID 并自动结清超时记录")
    void payBill_ChangesStatusToPaid() {
        when(billRepository.findById(1L)).thenReturn(Optional.of(bill));
        when(billRepository.save(any(Bill.class))).thenReturn(bill);

        Bill result = billingService.payBill(1L);

        assertThat(result.getStatus()).isEqualTo(BillStatus.PAID);
        verify(overtimeService).markOvertimeAsSettled(1L);
    }

    @Test
    @DisplayName("支付账单 — 已支付的账单重复支付抛异常")
    void payBill_AlreadyPaid_ThrowsException() {
        bill.setStatus(BillStatus.PAID);
        when(billRepository.findById(1L)).thenReturn(Optional.of(bill));

        assertThrows(IllegalStateException.class, () ->
                billingService.payBill(1L));
    }

    // ── 费用四舍五入 ──

    @Test
    @DisplayName("计费精度 — 保留两位小数")
    void billingPrecision_RoundsToTwoDecimals() {
        session.setEnergyConsumed(33.33);
        when(billRepository.save(any(Bill.class))).thenAnswer(inv -> inv.getArgument(0));

        Bill result = billingService.generateBill(session);

        // 总费用应 >= 0 且为两位小数
        assertThat(result.getTotalAmount()).isGreaterThan(0.0);
        // 验证小数位数：乘以 100 后应为整数
        double cents = result.getTotalAmount() * 100;
        assertThat(Math.abs(cents - Math.round(cents))).isLessThan(0.001);
    }
}
