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

import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * API 核心操作测试 — ApiRequestController + ApiSessionController
 */
@WebMvcTest({ApiRequestController.class, ApiSessionController.class})
@Import(SecurityConfig.class)
@DisplayName("ApiCore — 请求与会话 REST 控制器")
class ApiCoreControllerTest {

    @Autowired private MockMvc mockMvc;

    @MockBean private RequestService requestService;
    @MockBean private SchedulingService schedulingService;
    @MockBean private SessionService sessionService;
    @MockBean private UserService userService;
    @MockBean private CustomUserDetailsService customUserDetailsService;

    private User owner;
    private ChargingRequest request;
    private ChargingSession session;

    @BeforeEach
    void setUp() {
        owner = new User();
        owner.setId(1L);
        owner.setUsername("user");
        owner.setName("张三");
        owner.setRole(UserRole.OWNER);

        request = new ChargingRequest();
        request.setId(100L);
        request.setRequestNumber("API-REQ-001");
        request.setSubmitter(owner);
        request.setStatus(RequestStatus.QUEUED);
        request.setQueueNumber("F001");

        session = new ChargingSession();
        session.setId(200L);
        session.setSessionNumber("API-SES-001");
        session.setStatus(SessionStatus.CHARGING);

        lenient().when(userService.findByUsername("user")).thenReturn(Optional.of(owner));
    }

    // ==================== ApiRequestController ====================

    @Test
    @WithMockUser(roles = "OWNER")
    @DisplayName("POST /api/requests — 提交充电请求成功")
    void testSubmit_Success_ReturnsRequestInfo() throws Exception {
        when(requestService.submitRequest(eq(owner), eq(10L), eq(PileType.FAST), isNull()))
                .thenReturn(request);
        when(schedulingService.processNewRequest(request)).thenReturn("QUEUED");

        mockMvc.perform(post("/api/requests")
                        .param("vehicleId", "10")
                        .param("pileType", "FAST"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requestId").value(100))
                .andExpect(jsonPath("$.status").value("QUEUED"));

        verify(requestService).submitRequest(eq(owner), eq(10L), eq(PileType.FAST), isNull());
        verify(schedulingService).processNewRequest(request);
    }

    @Test
    @WithMockUser(roles = "OWNER")
    @DisplayName("POST /api/requests — 提交失败返回400")
    void testSubmit_ServiceError_ReturnsBadRequest() throws Exception {
        when(requestService.submitRequest(any(), anyLong(), any(), any()))
                .thenThrow(new IllegalStateException("充电站已暂停服务"));

        mockMvc.perform(post("/api/requests")
                        .param("vehicleId", "10")
                        .param("pileType", "FAST"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("充电站已暂停服务"));
    }

    @Test
    @WithMockUser(roles = "OWNER")
    @DisplayName("POST /api/requests/{id}/cancel — 取消请求成功")
    void testCancel_Success_ReturnsOk() throws Exception {
        doNothing().when(requestService).cancelRequest(100L, owner);

        mockMvc.perform(post("/api/requests/100/cancel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("请求已取消"));

        verify(requestService).cancelRequest(100L, owner);
    }

    @Test
    @WithMockUser(roles = "OWNER")
    @DisplayName("POST /api/requests/{id}/modify-mode — 修改充电模式成功")
    void testModifyMode_Success_ReturnsQueueNumber() throws Exception {
        when(requestService.modifyMode(eq(100L), eq(owner), eq(PileType.SLOW)))
                .thenReturn(request);

        mockMvc.perform(post("/api/requests/100/modify-mode")
                        .param("newType", "SLOW"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.queueNumber").value("F001"));
    }

    @Test
    @WithMockUser(roles = "OWNER")
    @DisplayName("POST /api/requests/{id}/end — 结束充电成功")
    void testEndCharging_Success_ReturnsOk() throws Exception {
        doNothing().when(requestService).endCharging(100L, owner);

        mockMvc.perform(post("/api/requests/100/end"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("充电已结束"));

        verify(requestService).endCharging(100L, owner);
    }

    // ==================== ApiSessionController ====================

    @Test
    @WithMockUser
    @DisplayName("GET /api/sessions/{id} — 查询会话详情成功")
    void testFindSessionById_Success_ReturnsSession() throws Exception {
        when(sessionService.findById(200L)).thenReturn(Optional.of(session));

        mockMvc.perform(get("/api/sessions/200"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(200));
    }

    @Test
    @WithMockUser
    @DisplayName("GET /api/sessions/{id} — 会话不存在返回404")
    void testFindSessionById_NotFound_Returns404() throws Exception {
        when(sessionService.findById(999L)).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/sessions/999"))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser
    @DisplayName("POST /api/sessions/{id}/end — 结束会话成功")
    void testEndSession_Success_ReturnsSessionStatus() throws Exception {
        when(sessionService.endSession(eq(200L), eq("用户手动结束"))).thenReturn(session);

        mockMvc.perform(post("/api/sessions/200/end")
                        .param("reason", "用户手动结束"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CHARGING"));
    }

    @Test
    @WithMockUser
    @DisplayName("POST /api/sessions/{id}/terminate — 终止会话成功")
    void testTerminateSession_Success_ReturnsSessionStatus() throws Exception {
        session.setStatus(SessionStatus.TERMINATED);
        when(sessionService.terminateSession(200L)).thenReturn(session);

        mockMvc.perform(post("/api/sessions/200/terminate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("TERMINATED"));

        verify(sessionService).terminateSession(200L);
    }

    @Test
    @WithMockUser
    @DisplayName("POST /api/sessions/{id}/end — 结束会话失败返回400")
    void testEndSession_ServiceError_ReturnsBadRequest() throws Exception {
        when(sessionService.endSession(anyLong(), any()))
                .thenThrow(new IllegalStateException("会话已结束"));

        mockMvc.perform(post("/api/sessions/200/end")
                        .param("reason", "手动结束"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("会话已结束"));
    }
}
