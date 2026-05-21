package com.bupt.charging.controller.api;

import com.bupt.charging.config.CustomUserDetailsService;
import com.bupt.charging.config.SecurityConfig;
import com.bupt.charging.entity.*;
import com.bupt.charging.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * API 查询类测试 — ApiBillController + ApiDetailController + ApiReportController
 * + ApiConfigController + ApiOvertimeController + ApiVehicleController
 */
@WebMvcTest({
        ApiBillController.class, ApiDetailController.class, ApiReportController.class,
        ApiConfigController.class, ApiOvertimeController.class, ApiVehicleController.class
})
@Import(SecurityConfig.class)
@DisplayName("ApiQuery — 查询类 REST 控制器")
class ApiQueryControllerTest {

    @Autowired private MockMvc mockMvc;

    @MockBean private BillingService billingService;
    @MockBean private ChargingDetailService detailService;
    @MockBean private ReportService reportService;
    @MockBean private ConfigService configService;
    @MockBean private OvertimeService overtimeService;
    @MockBean private VehicleService vehicleService;
    @MockBean private UserService userService;
    @MockBean private CustomUserDetailsService customUserDetailsService;

    private User admin;
    private User owner;
    private ChargingConfig config;
    private Bill bill;

    @BeforeEach
    void setUp() {
        admin = new User();
        admin.setId(1L);
        admin.setUsername("admin");
        admin.setName("管理员");
        admin.setRole(UserRole.ADMIN);

        owner = new User();
        owner.setId(2L);
        owner.setUsername("user");
        owner.setName("张三");
        owner.setRole(UserRole.OWNER);

        config = new ChargingConfig();

        ChargingSession session = new ChargingSession();
        session.setId(200L);
        ChargingRequest req = new ChargingRequest();
        req.setSubmitter(owner);
        session.setRequest(req);

        bill = new Bill();
        bill.setId(50L);
        bill.setSession(session);
        bill.setStatus(BillStatus.UNPAID);

        lenient().when(userService.findByUsername("admin")).thenReturn(Optional.of(admin));
        lenient().when(userService.findByUsername("user")).thenReturn(Optional.of(owner));
    }

    // ==================== ApiBillController ====================

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    @DisplayName("GET /api/bills/{id} — 管理员查看任意账单")
    void testFindBillById_Admin_ReturnsBill() throws Exception {
        when(billingService.findById(50L)).thenReturn(Optional.of(bill));

        mockMvc.perform(get("/api/bills/50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(50));
    }

    @Test
    @WithMockUser(username = "user", roles = "OWNER")
    @DisplayName("POST /api/bills/{id}/pay — 支付账单成功")
    void testPayBill_Success_ReturnsOk() throws Exception {
        when(billingService.payBill(50L)).thenReturn(bill);

        mockMvc.perform(post("/api/bills/50/pay"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("账单已支付"));

        verify(billingService).payBill(50L);
    }

    @Test
    @WithMockUser(username = "user", roles = "OWNER")
    @DisplayName("POST /api/bills/{id}/pay — 支付失败返回400")
    void testPayBill_ServiceError_ReturnsBadRequest() throws Exception {
        doThrow(new IllegalStateException("账单已支付")).when(billingService).payBill(50L);

        mockMvc.perform(post("/api/bills/50/pay"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("账单已支付"));
    }

    // ==================== ApiDetailController ====================

    @Test
    @WithMockUser(username = "user", roles = "OWNER")
    @DisplayName("GET /api/details — 查询车主充电详单列表")
    void testFindDetailsByOwner_ReturnsDetailList() throws Exception {
        when(detailService.findByOwner(owner.getId())).thenReturn(List.of());

        mockMvc.perform(get("/api/details"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());

        verify(detailService).findByOwner(owner.getId());
    }

    // ==================== ApiReportController ====================

    @Test
    @WithMockUser
    @DisplayName("GET /api/reports — 获取报表数据")
    void testGetReports_ReturnsReportData() throws Exception {
        ReportService.ReportResult daily = new ReportService.ReportResult("日报表",
                LocalDateTime.now().minusDays(1), LocalDateTime.now(), List.of(), 0, 0.0);
        ReportService.ReportResult weekly = new ReportService.ReportResult("周报表",
                LocalDateTime.now().minusDays(7), LocalDateTime.now(), List.of(), 0, 0.0);
        ReportService.ReportResult monthly = new ReportService.ReportResult("月报表",
                LocalDateTime.now().minusDays(30), LocalDateTime.now(), List.of(), 0, 0.0);
        when(reportService.dailyReport()).thenReturn(daily);
        when(reportService.weeklyReport()).thenReturn(weekly);
        when(reportService.monthlyReport()).thenReturn(monthly);

        mockMvc.perform(get("/api/reports"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.daily.title").value("日报表"));
    }

    // ==================== ApiConfigController ====================

    @Test
    @WithMockUser
    @DisplayName("GET /api/config — 获取充电站配置")
    void testGetConfig_ReturnsConfig() throws Exception {
        when(configService.get()).thenReturn(config);

        mockMvc.perform(get("/api/config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fastPileCount").value(3));
    }

    // ==================== ApiOvertimeController ====================

    @Test
    @WithMockUser(username = "user", roles = "OWNER")
    @DisplayName("GET /api/overtime — 查询车主超时记录")
    void testFindOvertimeByOwner_ReturnsList() throws Exception {
        when(overtimeService.findByOwner(owner.getId())).thenReturn(List.of());

        mockMvc.perform(get("/api/overtime"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());

        verify(overtimeService).findByOwner(owner.getId());
    }

    // ==================== ApiVehicleController ====================

    @Test
    @WithMockUser(username = "user", roles = "OWNER")
    @DisplayName("GET /api/vehicles — 查询车主车辆列表")
    void testFindVehiclesByOwner_ReturnsList() throws Exception {
        when(vehicleService.findByOwnerId(owner.getId())).thenReturn(List.of());

        mockMvc.perform(get("/api/vehicles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());

        verify(vehicleService).findByOwnerId(owner.getId());
    }
}
