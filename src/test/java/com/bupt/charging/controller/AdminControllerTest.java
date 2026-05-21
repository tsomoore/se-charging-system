package com.bupt.charging.controller;

import com.bupt.charging.config.CustomUserDetailsService;
import com.bupt.charging.config.SecurityConfig;
import com.bupt.charging.config.WebSocketPushService;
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

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * AdminController 测试 — 管理员端接口
 */
@WebMvcTest(AdminController.class)
@Import(SecurityConfig.class)
@DisplayName("AdminController — 管理员端接口")
class AdminControllerTest {

    @Autowired private MockMvc mockMvc;

    @MockBean private PileService pileService;
    @MockBean private FaultService faultService;
    @MockBean private SessionService sessionService;
    @MockBean private BillingService billingService;
    @MockBean private QueueService queueService;
    @MockBean private UserService userService;
    @MockBean private SchedulingService schedulingService;
    @MockBean private OvertimeService overtimeService;
    @MockBean private ConfigService configService;
    @MockBean private ReportService reportService;
    @MockBean private CustomUserDetailsService customUserDetailsService;
    @MockBean private WebSocketPushService webSocketPushService;

    private User admin;

    @BeforeEach
    void setUp() {
        admin = new User();
        admin.setId(1L);
        admin.setUsername("user");
        admin.setName("管理员");
        admin.setRole(UserRole.ADMIN);
    }

    // ── dashboard ──

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("GET /admin/dashboard — 返回中控面板并包含模型属性")
    void dashboard_ReturnsDashboardWithModel() throws Exception {
        when(userService.findByUsername("user")).thenReturn(Optional.of(admin));
        when(pileService.listAll()).thenReturn(List.of());
        when(queueService.getSharedWaiting(PileType.FAST)).thenReturn(List.of());
        when(queueService.getSharedWaiting(PileType.SLOW)).thenReturn(List.of());
        when(sessionService.findAllCharging()).thenReturn(List.of());
        when(faultService.findUnresolved()).thenReturn(List.of());
        when(billingService.findUnpaid()).thenReturn(List.of());
        when(overtimeService.findUnpaidOvertime()).thenReturn(List.of());
        when(pileService.countAvailableByType(PileType.FAST)).thenReturn(3L);
        when(pileService.countAvailableByType(PileType.SLOW)).thenReturn(2L);
        when(configService.get()).thenAnswer(inv -> {
            ChargingConfig cfg = new ChargingConfig();
            cfg.setStationEnabled(true);
            return cfg;
        });

        mockMvc.perform(get("/admin/dashboard"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/dashboard"))
                .andExpect(model().attributeExists("user"))
                .andExpect(model().attributeExists("piles"))
                .andExpect(model().attributeExists("fastQueue"))
                .andExpect(model().attributeExists("slowQueue"))
                .andExpect(model().attributeExists("sessions"))
                .andExpect(model().attributeExists("faults"))
                .andExpect(model().attributeExists("unpaidBills"))
                .andExpect(model().attributeExists("unpaidOvertime"))
                .andExpect(model().attribute("fastAvailable", 3L))
                .andExpect(model().attribute("slowAvailable", 2L));
    }

    // ── pileDetail ──

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("GET /admin/piles/{id} — 返回桩详情页面")
    void pileDetail_ReturnsPileDetail() throws Exception {
        ChargingPile pile = new ChargingPile();
        pile.setId(10L);
        pile.setPileNumber("P01");
        pile.setType(PileType.FAST);
        pile.setStatus(PileStatus.AVAILABLE);

        when(pileService.findById(10L)).thenReturn(Optional.of(pile));
        when(faultService.findByPile(10L)).thenReturn(List.of());

        mockMvc.perform(get("/admin/piles/10"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/pile-detail"))
                .andExpect(model().attributeExists("pile"))
                .andExpect(model().attributeExists("faults"));
    }

    // ── reportFault ──

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("POST /admin/faults — 报告故障后提示等待确认")
    void reportFault_Success_Redirects() throws Exception {
        FaultRecord fault = new FaultRecord();
        fault.setId(1L);
        fault.setDescription("电源故障");
        fault.setStatus(FaultStatus.PENDING);

        when(userService.findByUsername("user")).thenReturn(Optional.of(admin));
        when(faultService.reportFault(eq(10L), eq("电源故障"), eq(admin)))
                .thenReturn(fault);

        mockMvc.perform(post("/admin/faults")
                        .param("pileId", "10")
                        .param("description", "电源故障"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/dashboard"))
                .andExpect(flash().attributeExists("success"));
    }

    // ── confirmFault ──

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("POST /admin/faults/{id}/confirm — 确认故障后重定向")
    void confirmFault_Success_Redirects() throws Exception {
        ChargingPile pile = new ChargingPile();
        pile.setId(10L);

        FaultRecord fault = new FaultRecord();
        fault.setId(1L);
        fault.setPile(pile);
        fault.setStatus(FaultStatus.PENDING);

        when(faultService.findById(1L)).thenReturn(Optional.of(fault));
        doNothing().when(faultService).confirmFault(1L);

        mockMvc.perform(post("/admin/faults/1/confirm"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/piles/10"))
                .andExpect(flash().attributeExists("success"));
    }

    // ── rejectFault ──

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("POST /admin/faults/{id}/reject — 驳回故障后重定向")
    void rejectFault_Success_Redirects() throws Exception {
        ChargingPile pile = new ChargingPile();
        pile.setId(10L);

        FaultRecord fault = new FaultRecord();
        fault.setId(1L);
        fault.setPile(pile);
        fault.setStatus(FaultStatus.PENDING);

        when(faultService.findById(1L)).thenReturn(Optional.of(fault));
        doNothing().when(faultService).rejectFault(eq(1L), eq("误报"));

        mockMvc.perform(post("/admin/faults/1/reject")
                        .param("reason", "误报"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/piles/10"))
                .andExpect(flash().attributeExists("success"));
    }

    // ── resolveFault ──

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("POST /admin/faults/{id}/resolve — 解决故障后重定向到桩详情")
    void resolveFault_Success_Redirects() throws Exception {
        ChargingPile pile = new ChargingPile();
        pile.setId(10L);

        FaultRecord fault = new FaultRecord();
        fault.setId(1L);
        fault.setPile(pile);

        when(faultService.findById(1L)).thenReturn(Optional.of(fault));
        doNothing().when(faultService).resolveFault(1L);
        doNothing().when(schedulingService).scanAndProcessPending();

        mockMvc.perform(post("/admin/faults/1/resolve"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/piles/10"))
                .andExpect(flash().attributeExists("success"));
    }

    // ── 权限验证 ──

    @Test
    @WithMockUser(roles = "OWNER")
    @DisplayName("OWNER 角色访问 /admin/dashboard — 返回 403")
    void dashboard_OwnerAccess_Forbidden() throws Exception {
        mockMvc.perform(get("/admin/dashboard"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("未登录访问 /admin/dashboard — 重定向到登录")
    void dashboard_Unauthenticated_RedirectsToLogin() throws Exception {
        mockMvc.perform(get("/admin/dashboard"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }
}
