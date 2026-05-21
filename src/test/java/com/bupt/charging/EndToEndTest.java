package com.bupt.charging;

import com.bupt.charging.entity.*;
import com.bupt.charging.repository.*;
import com.bupt.charging.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 端到端集成测试 — @SpringBootTest + H2 内存库
 * 覆盖主要业务场景的完整流转
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
@DisplayName("EndToEnd — 端到端集成测试")
class EndToEndTest {

    @Autowired private UserService userService;
    @Autowired private VehicleService vehicleService;
    @Autowired private RequestService requestService;
    @Autowired private SchedulingService schedulingService;
    @Autowired private PileService pileService;
    @Autowired private SessionService sessionService;
    @Autowired private BillingService billingService;
    @Autowired private OvertimeService overtimeService;
    @Autowired private FaultService faultService;
    @Autowired private ConfigService configService;
    @Autowired private ReportService reportService;
    @Autowired private ChargingDetailService chargingDetailService;
    @Autowired private PasswordEncoder passwordEncoder;

    @Autowired private BillRepository billRepository;
    @Autowired private ChargingSessionRepository sessionRepository;
    @Autowired private ParkingOvertimeRecordRepository overtimeRepository;

    private User admin;
    private User owner;
    private User owner2;
    private Vehicle vehicle1;
    private Vehicle vehicle2;

    @BeforeEach
    void setUp() {
        // 防止 ConfigService 缓存跨测试污染
        ReflectionTestUtils.setField(configService, "cached", null);

        if (!userService.existsByUsername("e2e_admin")) {
            admin = userService.register("e2e_admin", passwordEncoder.encode("admin"),
                    "测试管理员", "13800000000", UserRole.ADMIN);
            owner = userService.register("e2e_owner", passwordEncoder.encode("owner"),
                    "测试车主甲", "13900000001", UserRole.OWNER);
            owner2 = userService.register("e2e_owner2", passwordEncoder.encode("owner2"),
                    "测试车主乙", "13900000002", UserRole.OWNER);
            vehicle1 = vehicleService.registerVehicle("京E2E001", "测试Model3", owner);
            vehicle2 = vehicleService.registerVehicle("京E2E002", "测试汉EV", owner2);
        } else {
            admin = userService.findByUsername("e2e_admin").orElseThrow();
            owner = userService.findByUsername("e2e_owner").orElseThrow();
            owner2 = userService.findByUsername("e2e_owner2").orElseThrow();
            vehicle1 = vehicleService.findByPlateNumber("京E2E001").orElseThrow();
            vehicle2 = vehicleService.findByPlateNumber("京E2E002").orElseThrow();
        }

        pileService.initDefaultPiles();

        ChargingConfig config = configService.get();
        config.setStationEnabled(true);
        config.setFaultFreeCharging(false);
        config.setBatchSchedulingEnabled(false);
        config.setFullBatchEnabled(false);
        configService.save(config);
    }

    /** 工具方法：模拟充电一段时间后将 startTime 调到过去 */
    private void simulateChargingDuration(ChargingSession session, int minutes) {
        session.setStartTime(LocalDateTime.now().minusMinutes(minutes));
        sessionRepository.save(session);
    }

    // ==================== 场景1：完整充电计费支付流程 ====================

    @Test
    @DisplayName("场景1 — 完整充电、计费、支付流程")
    void testScenario1_FullChargingBillingAndPayment() {
        List<ChargingPile> piles = pileService.listAll();
        assertThat(piles).isNotEmpty();

        ChargingRequest request = requestService.submitRequest(owner,
                vehicle1.getId(), PileType.FAST, 30.0);
        schedulingService.processNewRequest(request);

        // 新初始化的桩 + 单请求 → 调度应立即分配
        assertThat(request.getAssignedPile()).as("场景1：调度应立即分配桩").isNotNull();
        assertThat(request.getStatus()).as("场景1：请求应立即进入充电中").isEqualTo(RequestStatus.IN_PROGRESS);

        ChargingSession session = sessionService.arriveAndStartSession(request);
        assertThat(session.getStatus()).isEqualTo(SessionStatus.CHARGING);

        // 模拟充电 45 分钟
        simulateChargingDuration(session, 45);

        ChargingSession ended = sessionService.endSession(session.getId(), "充满");
        assertThat(ended.getStatus()).isEqualTo(SessionStatus.COMPLETED);
        assertThat(ended.getActualDurationMinutes()).isGreaterThanOrEqualTo(45);

        // 账单
        Bill bill = billingService.generateBill(ended);
        assertThat(bill.getStatus()).isEqualTo(BillStatus.UNPAID);
        assertThat(bill.getTotalAmount()).isGreaterThan(0);

        // 支付
        billingService.payBill(bill.getId());
        Bill paidBill = billRepository.findById(bill.getId()).orElseThrow();
        assertThat(paidBill.getStatus()).isEqualTo(BillStatus.PAID);
        assertThat(paidBill.getPaidAt()).isNotNull();

        // 详单
        List<ChargingDetail> details = chargingDetailService.findByOwner(owner.getId());
        assertThat(details).isNotEmpty();
        assertThat(details.get(0).getTotalFee()).isGreaterThan(0);
    }

    // ==================== 场景2：超时停车费流程 ====================

    @Test
    @DisplayName("场景2 — 超时停车记录与缴费")
    void testScenario2_OvertimeParkingAndPayment() {
        ChargingRequest req = requestService.submitRequest(owner,
                vehicle1.getId(), PileType.FAST, 15.0);
        schedulingService.processNewRequest(req);

        assertThat(req.getAssignedPile()).as("场景2：调度应立即分配桩").isNotNull();
        assertThat(req.getStatus()).as("场景2：请求应立即充电").isEqualTo(RequestStatus.IN_PROGRESS);

        ChargingSession session = sessionService.arriveAndStartSession(req);
        simulateChargingDuration(session, 30);
        sessionService.endSession(session.getId(), "结束");

        overtimeService.recordExpectedLeave(session, 10);

        double actualOvertime = overtimeService.recordActualLeave(session.getId());
        assertThat(actualOvertime).isGreaterThanOrEqualTo(0);

        overtimeService.payOvertime(session.getId());

        ParkingOvertimeRecord record = overtimeRepository.findBySessionId(session.getId()).orElseThrow();
        assertThat(record.getPaid()).isTrue();
    }

    // ==================== 场景3：故障报告 + 免费充电 ====================

    @Test
    @DisplayName("场景3 — 故障报告、确认、免费充电")
    void testScenario3_FaultReportAndFreeCharging() {
        ChargingConfig config = configService.get();
        config.setFaultFreeCharging(true);
        configService.save(config);

        ChargingRequest req = requestService.submitRequest(owner,
                vehicle1.getId(), PileType.FAST, 20.0);
        schedulingService.processNewRequest(req);

        assertThat(req.getAssignedPile()).as("场景3：调度应立即分配桩").isNotNull();
        assertThat(req.getStatus()).as("场景3：请求应立即充电").isEqualTo(RequestStatus.IN_PROGRESS);

        ChargingSession session = sessionService.arriveAndStartSession(req);
        assertThat(session.getStatus()).isEqualTo(SessionStatus.CHARGING);

        simulateChargingDuration(session, 20);

        // 报告故障
        FaultRecord fault = faultService.reportFault(session.getPile().getId(),
                "充电桩过热", admin);
        assertThat(fault.getStatus()).isEqualTo(FaultStatus.PENDING);

        // 管理员确认故障（自动中断会话）
        faultService.confirmFault(fault.getId());
        assertThat(fault.getStatus()).isEqualTo(FaultStatus.CONFIRMED);

        session = sessionRepository.findById(session.getId()).orElseThrow();
        assertThat(session.getStatus()).isEqualTo(SessionStatus.FAULT_INTERRUPTED);

        // 故障免费 → 账单为 0
        Bill bill = billingService.generateBill(session);
        assertThat(bill.getTotalAmount()).isZero();

        // 解决故障
        faultService.resolveFault(fault.getId());
        assertThat(fault.getStatus()).isEqualTo(FaultStatus.RESOLVED);
    }

    // ==================== 场景4：多人排队调度 ====================

    @Test
    @DisplayName("场景4 — 多人排队与调度分配")
    void testScenario4_MultiUserQueueAndScheduling() {
        ChargingRequest req1 = requestService.submitRequest(owner,
                vehicle1.getId(), PileType.FAST, 30.0);
        schedulingService.processNewRequest(req1);

        ChargingRequest req2 = requestService.submitRequest(owner2,
                vehicle2.getId(), PileType.SLOW, 20.0);
        schedulingService.processNewRequest(req2);

        assertThat(req1.getStatus()).isNotEqualTo(RequestStatus.PENDING);
        assertThat(req2.getStatus()).isNotEqualTo(RequestStatus.PENDING);

        assertThat(req1.getAssignedPile()).as("场景4：快充请求应分配桩").isNotNull();
        assertThat(req1.getAssignedPile().getType()).isEqualTo(PileType.FAST);
        assertThat(req2.getAssignedPile()).as("场景4：慢充请求应分配桩").isNotNull();
        assertThat(req2.getAssignedPile().getType()).isEqualTo(PileType.SLOW);
    }

    // ==================== 场景5：管理员配置变更 ====================

    @Test
    @DisplayName("场景5 — 管理员修改配置并生效")
    void testScenario5_AdminConfigChangeAndEffect() {
        ChargingConfig before = configService.get();
        assertThat(before.isStationEnabled()).isTrue();

        before.setStationEnabled(false);
        before.setFaultFreeCharging(true);
        before.setMaxQueuePerPile(5);
        configService.update(before);

        ChargingConfig after = configService.get();
        assertThat(after.isStationEnabled()).isFalse();
        assertThat(after.isFaultFreeCharging()).isTrue();
        assertThat(after.getMaxQueuePerPile()).isEqualTo(5);

        after.setStationEnabled(true);
        configService.save(after);
        assertThat(configService.get().isStationEnabled()).isTrue();
    }

    // ==================== 场景6：报表统计 ====================

    @Test
    @DisplayName("场景6 — 充电完成后生成报表统计")
    void testScenario6_ReportAfterCharging() {
        ChargingRequest req1 = requestService.submitRequest(owner,
                vehicle1.getId(), PileType.FAST, 30.0);
        schedulingService.processNewRequest(req1);

        assertThat(req1.getAssignedPile()).as("场景6：调度应立即分配桩").isNotNull();
        assertThat(req1.getStatus()).as("场景6：请求应立即充电").isEqualTo(RequestStatus.IN_PROGRESS);

        ChargingSession s1 = sessionService.arriveAndStartSession(req1);
        simulateChargingDuration(s1, 60);
        sessionService.endSession(s1.getId(), "正常结束");

        // 日报表
        ReportService.ReportResult daily = reportService.dailyReport();
        assertThat(daily.title).isEqualTo("日报表");
        boolean hasData = daily.piles.stream().anyMatch(p -> p.chargeCount > 0);
        assertThat(hasData).isTrue();
        assertThat(daily.totalCount).isGreaterThanOrEqualTo(1);

        // 月报表
        ReportService.ReportResult monthly = reportService.monthlyReport();
        assertThat(monthly.title).isEqualTo("月报表");
        assertThat(monthly.totalCount).isGreaterThanOrEqualTo(1);
    }
}
