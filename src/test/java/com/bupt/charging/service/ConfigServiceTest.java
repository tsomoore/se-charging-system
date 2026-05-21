package com.bupt.charging.service;

import com.bupt.charging.entity.ChargingConfig;
import com.bupt.charging.repository.ChargingConfigRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * ConfigService 单元测试 — 充电站全局配置
 * 零覆盖基线，全新测试类
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ConfigService — 充电站全局配置")
class ConfigServiceTest {

    @Mock private ChargingConfigRepository configRepository;

    @InjectMocks private ConfigService configService;

    private ChargingConfig defaultConfig;

    @BeforeEach
    void setUp() {
        defaultConfig = new ChargingConfig();
        defaultConfig.setId(1L);
        defaultConfig.setFastPileCount(10);
        defaultConfig.setSlowPileCount(10);
        defaultConfig.setSharedWaitingCapacity(30);
        defaultConfig.setMaxQueuePerPile(5);
        defaultConfig.setMaxAvailableSlots(15);
        defaultConfig.setArrivalDeadlineMinutes(15);
        defaultConfig.setFreeLeaveBufferMinutes(10);
        defaultConfig.setOvertimeFeePerMinute(2.0);
        defaultConfig.setFaultFreeCharging(true);
        defaultConfig.setMaxChargingMinutes(120);
        defaultConfig.setStationEnabled(true);
        defaultConfig.setBatchSchedulingEnabled(false);
        defaultConfig.setFullBatchEnabled(false);
        defaultConfig.setFullBatchCapacity(5);
    }

    // ==================== init ====================

    @Test
    @DisplayName("init — 数据库无配置时自动创建默认配置")
    void testInit_NoConfig_CreatesDefault() {
        when(configRepository.count()).thenReturn(0L);
        when(configRepository.save(any(ChargingConfig.class))).thenAnswer(inv -> inv.getArgument(0));
        when(configRepository.findAll()).thenReturn(List.of(defaultConfig));

        configService.init();

        verify(configRepository).save(any(ChargingConfig.class));
        ChargingConfig result = configService.get();
        assertThat(result).isNotNull();
    }

    @Test
    @DisplayName("init — 数据库已有配置时直接加载")
    void testInit_HasConfig_LoadsExisting() {
        when(configRepository.count()).thenReturn(1L);
        when(configRepository.findAll()).thenReturn(List.of(defaultConfig));

        configService.init();

        verify(configRepository, never()).save(any());
        assertThat(configService.get()).isSameAs(defaultConfig);
    }

    // ==================== get ====================

    @Test
    @DisplayName("get — 缓存为空时从数据库加载")
    void testGet_CacheNull_LoadsFromDb() {
        when(configRepository.findAll()).thenReturn(List.of(defaultConfig));

        ChargingConfig result = configService.get();

        assertThat(result).isSameAs(defaultConfig);
    }

    @Test
    @DisplayName("get — 缓存存在时直接返回（不查询数据库）")
    void testGet_CacheExists_ReturnsCached() {
        // 先通过 init 加载缓存
        when(configRepository.count()).thenReturn(1L);
        when(configRepository.findAll()).thenReturn(List.of(defaultConfig));
        configService.init();

        // 再次调用 get() 不应查询数据库
        ChargingConfig result = configService.get();

        assertThat(result).isSameAs(defaultConfig);
        // 在 init 之后，findAll 只应被调用一次
        verify(configRepository, times(1)).findAll();
    }

    // ==================== update ====================

    @Test
    @DisplayName("update — 更新指定字段并刷新缓存")
    void testUpdate_ChangesApplied() {
        when(configRepository.findAll()).thenReturn(List.of(defaultConfig));
        when(configRepository.save(any(ChargingConfig.class))).thenAnswer(inv -> inv.getArgument(0));

        ChargingConfig updates = new ChargingConfig();
        updates.setStationEnabled(false);
        updates.setFastPileCount(5);
        updates.setSlowPileCount(10);
        updates.setFullBatchEnabled(true);
        updates.setFullBatchCapacity(10);

        ChargingConfig result = configService.update(updates);

        assertThat(result.isStationEnabled()).isFalse();
        assertThat(result.getFastPileCount()).isEqualTo(5);
        assertThat(result.getSlowPileCount()).isEqualTo(10);
        assertThat(result.isFullBatchEnabled()).isTrue();
        assertThat(result.getFullBatchCapacity()).isEqualTo(10);
        // 缓存已刷新
        assertThat(configService.get()).isSameAs(result);
    }

    // ==================== save ====================

    @Test
    @DisplayName("save — 直接保存并刷新缓存")
    void testSave_DirectSave_RefreshesCache() {
        when(configRepository.save(defaultConfig)).thenReturn(defaultConfig);

        ChargingConfig result = configService.save(defaultConfig);

        assertThat(result).isSameAs(defaultConfig);
        assertThat(configService.get()).isSameAs(defaultConfig);
        verify(configRepository, times(1)).save(defaultConfig);
    }
}
