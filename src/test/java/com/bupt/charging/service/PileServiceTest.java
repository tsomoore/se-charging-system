package com.bupt.charging.service;

import com.bupt.charging.config.WebSocketPushService;
import com.bupt.charging.entity.*;
import com.bupt.charging.repository.ChargingPileRepository;
import com.bupt.charging.repository.ChargingRequestRepository;
import com.bupt.charging.repository.PileQueueRepository;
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
import static org.mockito.Mockito.*;

/**
 * PileService 单元测试 — 充电桩管理与状态变更
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("PileService — 充电桩管理服务")
class PileServiceTest {

    @Mock private ChargingPileRepository pileRepository;
    @Mock private PileQueueRepository pileQueueRepository;
    @Mock private ChargingRequestRepository requestRepository;
    @Mock private WebSocketPushService pushService;
    @Mock private SchedulingService schedulingService;
    @Mock private ConfigService configService;

    @InjectMocks
    private PileService pileService;

    private ChargingPile fastPile;
    private ChargingPile slowPile;
    private ChargingConfig defaultConfig;

    @BeforeEach
    void setUp() {
        fastPile = new ChargingPile();
        fastPile.setId(1L);
        fastPile.setPileNumber("P01");
        fastPile.setType(PileType.FAST);
        fastPile.setStatus(PileStatus.AVAILABLE);

        slowPile = new ChargingPile();
        slowPile.setId(4L);
        slowPile.setPileNumber("P04");
        slowPile.setType(PileType.SLOW);
        slowPile.setStatus(PileStatus.AVAILABLE);

        defaultConfig = new ChargingConfig();
        defaultConfig.setFastPileCount(3);
        defaultConfig.setSlowPileCount(2);
    }

    // ── initDefaultPiles ──

    @Test
    @DisplayName("初始化 — 按配置建桩（默认3快+2慢）")
    void initDefaultPiles_WhenEmpty_CreatesFivePiles() {
        when(pileRepository.count()).thenReturn(0L);
        when(configService.get()).thenReturn(defaultConfig);
        when(pileRepository.save(any(ChargingPile.class))).thenAnswer(inv -> inv.getArgument(0));

        pileService.initDefaultPiles();

        // 验证保存了 5 个桩（3×快充 + 2×慢充）
        verify(pileRepository, times(5)).save(any(ChargingPile.class));
    }

    @Test
    @DisplayName("初始化 — 按配置建桩（自定义4快+3慢）")
    void initDefaultPiles_CustomConfig_CreatesCorrectPiles() {
        defaultConfig.setFastPileCount(4);
        defaultConfig.setSlowPileCount(3);
        when(pileRepository.count()).thenReturn(0L);
        when(configService.get()).thenReturn(defaultConfig);
        when(pileRepository.save(any(ChargingPile.class))).thenAnswer(inv -> inv.getArgument(0));

        pileService.initDefaultPiles();

        // 4快 + 3慢 = 7
        verify(pileRepository, times(7)).save(any(ChargingPile.class));
    }

    @Test
    @DisplayName("初始化 — 已有数据时跳过")
    void initDefaultPiles_WhenNotEmpty_Skips() {
        when(pileRepository.count()).thenReturn(5L);

        pileService.initDefaultPiles();

        verify(pileRepository, never()).save(any());
    }

    // ── listAll ──

    @Test
    @DisplayName("listAll — 委托 repository.findAll")
    void listAll_DelegatesToRepository() {
        when(pileRepository.findAll()).thenReturn(List.of(fastPile, slowPile));

        List<ChargingPile> result = pileService.listAll();

        assertThat(result).hasSize(2);
    }

    // ── findById / findByNumber ──

    @Test
    @DisplayName("findById — 找到返回 Optional(pile)")
    void findById_Found_ReturnsPile() {
        when(pileRepository.findById(1L)).thenReturn(Optional.of(fastPile));

        Optional<ChargingPile> result = pileService.findById(1L);

        assertThat(result).isPresent();
        assertThat(result.get().getPileNumber()).isEqualTo("P01");
    }

    @Test
    @DisplayName("findById — 找不到返回 Optional.empty()")
    void findById_NotFound_ReturnsEmpty() {
        when(pileRepository.findById(99L)).thenReturn(Optional.empty());

        Optional<ChargingPile> result = pileService.findById(99L);

        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("findByNumber — 按桩编号查找")
    void findByNumber_DelegatesToRepository() {
        when(pileRepository.findByPileNumber("P01")).thenReturn(Optional.of(fastPile));

        Optional<ChargingPile> result = pileService.findByNumber("P01");

        assertThat(result).isPresent();
        assertThat(result.get().getId()).isEqualTo(1L);
    }

    @Test
    @DisplayName("findAvailableByType — 返回指定类型空闲桩")
    void findAvailableByType_ReturnsAvailablePiles() {
        when(pileRepository.findByTypeAndStatus(PileType.FAST, PileStatus.AVAILABLE))
                .thenReturn(List.of(fastPile));

        List<ChargingPile> result = pileService.findAvailableByType(PileType.FAST);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getType()).isEqualTo(PileType.FAST);
    }

    // ── 状态标记 ──

    @Test
    @DisplayName("markOccupied — 桩状态变为 OCCUPIED")
    void markOccupied_ChangesStatus() {
        when(pileRepository.findById(1L)).thenReturn(Optional.of(fastPile));
        when(pileRepository.save(any())).thenReturn(fastPile);

        pileService.markOccupied(1L);

        assertThat(fastPile.getStatus()).isEqualTo(PileStatus.OCCUPIED);
        verify(pileRepository).save(fastPile);
    }

    @Test
    @DisplayName("markAvailable — 桩状态变为 AVAILABLE")
    void markAvailable_ChangesStatus() {
        fastPile.setStatus(PileStatus.OCCUPIED);
        when(pileRepository.findById(1L)).thenReturn(Optional.of(fastPile));
        when(pileRepository.save(any())).thenReturn(fastPile);

        pileService.markAvailable(1L);

        assertThat(fastPile.getStatus()).isEqualTo(PileStatus.AVAILABLE);
    }

    @Test
    @DisplayName("markFault — 桩状态变为 FAULT")
    void markFault_ChangesStatusToFault() {
        when(pileRepository.findById(1L)).thenReturn(Optional.of(fastPile));
        when(pileRepository.save(any())).thenReturn(fastPile);

        pileService.markFault(1L);

        assertThat(fastPile.getStatus()).isEqualTo(PileStatus.FAULT);
    }

    // ── startPile / stopPile ──

    @Test
    @DisplayName("startPile — 从故障恢复为 AVAILABLE 并触发调度")
    void startPile_FromFault_RecoversAndSchedules() {
        fastPile.setStatus(PileStatus.FAULT);
        when(pileRepository.findById(1L)).thenReturn(Optional.of(fastPile));
        when(pileRepository.save(any())).thenReturn(fastPile);
        doNothing().when(schedulingService).triggerNextAssignment(any());

        ChargingPile result = pileService.startPile(1L);

        assertThat(result.getStatus()).isEqualTo(PileStatus.AVAILABLE);
        verify(pushService).pushAllPiles(any());
        verify(schedulingService).triggerNextAssignment(fastPile);
    }

    @Test
    @DisplayName("startPile — 已是可用状态抛异常")
    void startPile_AlreadyAvailable_Throws() {
        when(pileRepository.findById(1L)).thenReturn(Optional.of(fastPile));

        assertThrows(IllegalStateException.class,
                () -> pileService.startPile(1L));
    }

    @Test
    @DisplayName("stopPile — 变为 MAINTENANCE 并推送")
    void stopPile_BecomesMaintenance() {
        when(pileRepository.findById(1L)).thenReturn(Optional.of(fastPile));
        when(pileRepository.save(any())).thenReturn(fastPile);

        ChargingPile result = pileService.stopPile(1L);

        assertThat(result.getStatus()).isEqualTo(PileStatus.MAINTENANCE);
        verify(pushService).pushAllPiles(any());
    }

    @Test
    @DisplayName("stopPile — 已是停用状态抛异常")
    void stopPile_AlreadyMaintenance_Throws() {
        fastPile.setStatus(PileStatus.MAINTENANCE);
        when(pileRepository.findById(1L)).thenReturn(Optional.of(fastPile));

        assertThrows(IllegalStateException.class,
                () -> pileService.stopPile(1L));
    }

    // ── count ──

    @Test
    @DisplayName("countAvailableByType — 统计某类型可用桩数")
    void countAvailableByType_ReturnsCount() {
        when(pileRepository.countByTypeAndStatus(PileType.FAST, PileStatus.AVAILABLE)).thenReturn(3L);

        long result = pileService.countAvailableByType(PileType.FAST);

        assertThat(result).isEqualTo(3L);
    }

    // ── getWaitingVehicles ──

    @Test
    @DisplayName("getWaitingVehicles — 返回桩等候队列详情")
    void getWaitingVehicles_ReturnsQueueDetails() {
        User user = new User();
        user.setId(10L);
        user.setName("张三");
        Vehicle vehicle = new Vehicle();
        vehicle.setPlateNumber("京A12345");
        vehicle.setBatteryCapacity(60.0);
        ChargingRequest req = new ChargingRequest();
        req.setVehicle(vehicle);
        req.setSubmitter(user);
        req.setRequestedKwh(40.0);
        req.setQueueNumber("F1");

        PileQueue pq = new PileQueue();
        pq.setPosition(1);
        pq.setRequest(req);
        pq.setEstimatedWaitMinutes(5);
        pq.setJoinedAt(LocalDateTime.now().minusMinutes(3));

        when(pileQueueRepository.findByPileIdOrderByPositionAsc(1L))
                .thenReturn(List.of(pq));

        var result = pileService.getWaitingVehicles(1L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0)).containsEntry("userId", 10L);
        assertThat(result.get(0)).containsEntry("plateNumber", "京A12345");
        assertThat(result.get(0)).containsEntry("position", 1);
    }
}
