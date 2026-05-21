package com.bupt.charging.controller;

import com.bupt.charging.config.CustomUserDetailsService;
import com.bupt.charging.config.SecurityConfig;
import com.bupt.charging.config.WebSocketPushService;
import com.bupt.charging.entity.*;
import com.bupt.charging.repository.ChargingRequestRepository;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * OwnerController 测试 — 车主端接口
 */
@WebMvcTest(OwnerController.class)
@Import(SecurityConfig.class)
@DisplayName("OwnerController — 车主端接口")
class OwnerControllerTest {

    @Autowired private MockMvc mockMvc;

    @MockBean private RequestService requestService;
    @MockBean private SchedulingService schedulingService;
    @MockBean private SessionService sessionService;
    @MockBean private BillingService billingService;
    @MockBean private OvertimeService overtimeService;
    @MockBean private VehicleService vehicleService;
    @MockBean private UserService userService;
    @MockBean private QueueService queueService;
    @MockBean private ChargingRequestRepository requestRepository;
    @MockBean private PileService pileService;
    @MockBean private FaultService faultService;
    @MockBean private CustomUserDetailsService customUserDetailsService;
    @MockBean private WebSocketPushService webSocketPushService;

    private User owner;

    @BeforeEach
    void setUp() {
        owner = new User();
        owner.setId(1L);
        owner.setUsername("user");
        owner.setName("张三");
        owner.setRole(UserRole.OWNER);
    }

    // ── dashboard ──

    @Test
    @WithMockUser(roles = "OWNER")
    @DisplayName("GET /owner/dashboard — 返回仪表盘页面并包含模型属性")
    void dashboard_ReturnsDashboardWithModel() throws Exception {
        when(userService.findByUsername("user")).thenReturn(Optional.of(owner));
        when(vehicleService.findByOwnerId(1L)).thenReturn(List.of());
        when(requestService.findBySubmitter(1L)).thenReturn(List.of());
        when(sessionService.findByOwner(1L)).thenReturn(List.of());
        when(billingService.findByOwner(1L)).thenReturn(List.of());
        when(queueService.sharedWaitingSize(PileType.FAST)).thenReturn(3L);
        when(queueService.sharedWaitingSize(PileType.SLOW)).thenReturn(2L);

        mockMvc.perform(get("/owner/dashboard"))
                .andExpect(status().isOk())
                .andExpect(view().name("owner/dashboard"))
                .andExpect(model().attributeExists("user"))
                .andExpect(model().attributeExists("vehicles"))
                .andExpect(model().attributeExists("requests"))
                .andExpect(model().attributeExists("sessions"))
                .andExpect(model().attributeExists("bills"))
                .andExpect(model().attribute("fastQueueSize", 3L))
                .andExpect(model().attribute("slowQueueSize", 2L));
    }

    // ── submitRequest ──

    @Test
    @WithMockUser(roles = "OWNER")
    @DisplayName("POST /owner/requests — 提交充电请求成功后重定向")
    void submitRequest_Success_Redirects() throws Exception {
        ChargingRequest req = new ChargingRequest();
        req.setId(1L);
        req.setRequestNumber("REQ-001");

        when(userService.findByUsername("user")).thenReturn(Optional.of(owner));
        when(requestService.submitRequest(eq(owner), eq(100L), eq(PileType.FAST), eq(null)))
                .thenReturn(req);
        when(schedulingService.processNewRequest(any())).thenReturn("QUEUED");

        mockMvc.perform(post("/owner/requests")
                        .param("vehicleId", "100")
                        .param("pileType", "FAST"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/owner/dashboard"))
                .andExpect(flash().attributeExists("success"));
    }

    // ── cancelRequest ──

    @Test
    @WithMockUser(roles = "OWNER")
    @DisplayName("POST /owner/requests/{id}/cancel — 取消请求成功重定向")
    void cancelRequest_Success_Redirects() throws Exception {
        when(userService.findByUsername("user")).thenReturn(Optional.of(owner));
        doNothing().when(requestService).cancelRequest(eq(1L), eq(owner));

        mockMvc.perform(post("/owner/requests/1/cancel"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/owner/dashboard"))
                .andExpect(flash().attributeExists("success"));
    }

    // ── endSession ──

    @Test
    @WithMockUser(roles = "OWNER")
    @DisplayName("POST /owner/sessions/{id}/end — 结束充电成功重定向")
    void endSession_Success_Redirects() throws Exception {
        ChargingRequest req = new ChargingRequest();
        User reqOwner = new User();
        reqOwner.setId(1L);
        req.setSubmitter(reqOwner);

        ChargingSession session = new ChargingSession();
        session.setId(10L);
        session.setRequest(req);

        when(userService.findByUsername("user")).thenReturn(Optional.of(owner));
        when(sessionService.findById(10L)).thenReturn(Optional.of(session));
        when(sessionService.endSession(eq(10L), any())).thenReturn(session);

        mockMvc.perform(post("/owner/sessions/10/end"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/owner/dashboard"))
                .andExpect(flash().attributeExists("success"));
    }

    // ── submitFaultReport ──

    @Test
    @WithMockUser(roles = "OWNER")
    @DisplayName("POST /owner/faults/report — 提交故障报告后提示等待确认")
    void submitFaultReport_Success_Redirects() throws Exception {
        FaultRecord fault = new FaultRecord();
        fault.setId(1L);
        fault.setDescription("电源故障");
        fault.setStatus(FaultStatus.PENDING);

        when(userService.findByUsername("user")).thenReturn(Optional.of(owner));
        when(faultService.reportFault(eq(10L), eq("电源故障"), eq(owner)))
                .thenReturn(fault);

        mockMvc.perform(post("/owner/faults/report")
                        .param("pileId", "10")
                        .param("description", "电源故障"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/owner/dashboard"))
                .andExpect(flash().attributeExists("success"));
    }

    // ── modifyMode ──

    @Test
    @WithMockUser(roles = "OWNER")
    @DisplayName("POST /owner/requests/{id}/modify-mode — 修改充电模式成功重定向")
    void modifyMode_Success_Redirects() throws Exception {
        ChargingRequest req = new ChargingRequest();
        req.setId(5L);
        req.setRequestNumber("REQ-005");
        req.setQueueNumber("T3");

        when(userService.findByUsername("user")).thenReturn(Optional.of(owner));
        when(requestService.modifyMode(eq(5L), eq(owner), eq(PileType.FAST)))
                .thenReturn(req);

        mockMvc.perform(post("/owner/requests/5/modify-mode")
                        .param("newType", "FAST"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/owner/dashboard"))
                .andExpect(flash().attributeExists("success"));
    }

    // ── modifyKwh ──

    @Test
    @WithMockUser(roles = "OWNER")
    @DisplayName("POST /owner/requests/{id}/modify-kwh — 修改充电量成功重定向")
    void modifyKwh_Success_Redirects() throws Exception {
        ChargingRequest req = new ChargingRequest();
        req.setId(5L);
        req.setRequestNumber("REQ-005");
        req.setQueueNumber("F2");

        when(userService.findByUsername("user")).thenReturn(Optional.of(owner));
        when(requestService.modifyRequestedKwh(eq(5L), eq(owner), eq(80.0)))
                .thenReturn(req);

        mockMvc.perform(post("/owner/requests/5/modify-kwh")
                        .param("newKwh", "80.0"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/owner/dashboard"))
                .andExpect(flash().attributeExists("success"));
    }

    // ── 权限验证 ──

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("ADMIN 角色访问 /owner/dashboard — 返回 403")
    void dashboard_AdminAccess_Forbidden() throws Exception {
        mockMvc.perform(get("/owner/dashboard"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("未登录访问 /owner/dashboard — 重定向到登录")
    void dashboard_Unauthenticated_RedirectsToLogin() throws Exception {
        mockMvc.perform(get("/owner/dashboard"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }
}
