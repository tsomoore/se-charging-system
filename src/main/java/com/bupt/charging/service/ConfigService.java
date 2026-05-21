package com.bupt.charging.service;

import com.bupt.charging.entity.ChargingConfig;
import com.bupt.charging.repository.ChargingConfigRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.PostConstruct;

/**
 * 充电站全局配置服务 — UC_12
 * 单例配置，读多写少
 */
@Service
@RequiredArgsConstructor
public class ConfigService {

    private final ChargingConfigRepository configRepository;
    private volatile ChargingConfig cached;

    @PostConstruct
    public void init() {
        if (configRepository.count() == 0) {
            configRepository.save(new ChargingConfig());
        }
        cached = configRepository.findAll().get(0);
    }

    public ChargingConfig get() {
        if (cached == null) cached = configRepository.findAll().get(0);
        return cached;
    }

    @Transactional
    public ChargingConfig update(ChargingConfig updated) {
        ChargingConfig config = configRepository.findAll().get(0);
        config.setFastPileCount(updated.getFastPileCount());
        config.setSlowPileCount(updated.getSlowPileCount());
        config.setSharedWaitingCapacity(updated.getSharedWaitingCapacity());
        config.setMaxQueuePerPile(updated.getMaxQueuePerPile());
        config.setMaxAvailableSlots(updated.getMaxAvailableSlots());
        config.setArrivalDeadlineMinutes(updated.getArrivalDeadlineMinutes());
        config.setFreeLeaveBufferMinutes(updated.getFreeLeaveBufferMinutes());
        config.setOvertimeFeePerMinute(updated.getOvertimeFeePerMinute());
        config.setFaultFreeCharging(updated.isFaultFreeCharging());
        config.setMaxChargingMinutes(updated.getMaxChargingMinutes());
        config.setStationEnabled(updated.isStationEnabled());
        config.setBatchSchedulingEnabled(updated.isBatchSchedulingEnabled());
        config.setFullBatchEnabled(updated.isFullBatchEnabled());
        config.setFullBatchCapacity(updated.getFullBatchCapacity());
        cached = configRepository.save(config);
        return cached;
    }

    /** 直接保存配置对象（用于station toggle等快速操作） */
    @Transactional
    public ChargingConfig save(ChargingConfig config) {
        cached = configRepository.save(config);
        return cached;
    }
}
