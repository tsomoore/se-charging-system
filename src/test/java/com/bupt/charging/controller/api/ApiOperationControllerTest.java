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
 * API 运维操作测试 — ApiPileController + ApiFaultController + ApiQueueController
 */
@WebMvcTest({ApiPileController.class, ApiFaultController.class, ApiQueueController.class})
@Import(SecurityConfig.class)
@DisplayName("ApiOperation — 运维操作 REST 控制器")
class ApiOperationControllerTest {

    @Autowired private MockMvc mockMvc;

    @MockBean private PileService pileService;
    @MockBean private FaultService faultService;
    @MockBean private UserService userService;
    @MockBean private QueueService queueService;
    @MockBean private CustomUserDetailsService customUserDetailsService;

    private User admin;
    private ChargingPile pile;
    private FaultRecord fault;

    @BeforeEach
    void setUp() {
        admin = new User();
        admin.setId(1L);
        admin.setUsername("admin");
        admin.setName("管理员");
        admin.setRole(UserRole.ADMIN);

        pile = new ChargingPile();
        pile.setId(10L);
        pile.setPileNumber("P01");
        pile.setType(PileType.FAST);
        pile.setStatus(PileStatus.AVAILABLE);

        fault = new FaultRecord();
        fault.setId(100L);
        fault.setPile(pile);
        fault.setDescription("过热");
        fault.setStatus(FaultStatus.PENDING);

        lenient().when(userService.findByUsername("admin")).thenReturn(Optional.of(admin));
        lenient().when(userService.findByUsername("user")).thenReturn(Optional.of(admin));
    }

    // ==================== ApiPileController ====================

    @Test
    @WithMockUser
    @DisplayName("GET /api/piles — 查询所有充电桩")
    void testListAll_Success_ReturnsPileList() throws Exception {
        when(pileService.listAll()).thenReturn(java.util.List.of(pile));

        mockMvc.perform(get("/api/piles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].pileNumber").value("P01"));
    }

    @Test
    @WithMockUser
    @DisplayName("POST /api/piles/{id}/toggle — 切换桩状态成功")
    void testToggle_Success_ReturnsNewStatus() throws Exception {
        pile.setStatus(PileStatus.MAINTENANCE);
        when(pileService.togglePile(10L)).thenReturn(pile);

        mockMvc.perform(post("/api/piles/10/toggle"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("MAINTENANCE"));

        verify(pileService).togglePile(10L);
    }

    @Test
    @WithMockUser
    @DisplayName("POST /api/piles/{id}/toggle — 切换失败返回400")
    void testToggle_ServiceError_ReturnsBadRequest() throws Exception {
        when(pileService.togglePile(10L))
                .thenThrow(new IllegalStateException("充电桩不存在"));

        mockMvc.perform(post("/api/piles/10/toggle"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("充电桩不存在"));
    }

    // ==================== ApiFaultController ====================

    @Test
    @WithMockUser
    @DisplayName("POST /api/faults — 报告故障成功")
    void testReportFault_Success_ReturnsFault() throws Exception {
        when(faultService.reportFault(eq(10L), eq("过热"), eq(admin)))
                .thenReturn(fault);

        mockMvc.perform(post("/api/faults")
                        .param("pileId", "10")
                        .param("description", "过热"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.faultId").value(100))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    @WithMockUser
    @DisplayName("POST /api/faults/{id}/confirm — 确认故障成功")
    void testConfirmFault_Success_ReturnsOk() throws Exception {
        doNothing().when(faultService).confirmFault(100L);

        mockMvc.perform(post("/api/faults/100/confirm"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("故障已确认"));

        verify(faultService).confirmFault(100L);
    }

    @Test
    @WithMockUser
    @DisplayName("POST /api/faults/{id}/reject — 驳回故障成功")
    void testRejectFault_Success_ReturnsOk() throws Exception {
        doNothing().when(faultService).rejectFault(eq(100L), eq("误报"));

        mockMvc.perform(post("/api/faults/100/reject")
                        .param("reason", "误报"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("故障已驳回"));

        verify(faultService).rejectFault(100L, "误报");
    }

    // ==================== ApiQueueController ====================

    @Test
    @WithMockUser
    @DisplayName("GET /api/queue — 查看队列详情")
    void testViewQueue_Success_ReturnsQueues() throws Exception {
        when(queueService.getSharedWaiting(PileType.FAST)).thenReturn(java.util.List.of());
        when(queueService.getSharedWaiting(PileType.SLOW)).thenReturn(java.util.List.of());
        when(queueService.sharedWaitingSize(any())).thenReturn(0L);

        mockMvc.perform(get("/api/queue"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fastQueueSize").value(0));
    }
}
