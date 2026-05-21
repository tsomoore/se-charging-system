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
    public ChargingConfig setParameters(ChargingConfig setParametersd) {
        ChargingConfig config = configRepository.findAll().get(0);
        config.setFastPileCount(setParametersd.getFastPileCount());
        config.setSlowPileCount(setParametersd.getSlowPileCount());
        config.setSharedWaitingCapacity(setParametersd.getSharedWaitingCapacity());
        config.setMaxQueuePerPile(setParametersd.getMaxQueuePerPile());
        config.setMaxAvailableSlots(setParametersd.getMaxAvailableSlots());
        config.setArrivalDeadlineMinutes(setParametersd.getArrivalDeadlineMinutes());
        config.setFreeLeaveBufferMinutes(setParametersd.getFreeLeaveBufferMinutes());
        config.setOvertimeFeePerMinute(setParametersd.getOvertimeFeePerMinute());
        config.setFaultFreeCharging(setParametersd.isFaultFreeCharging());
        config.setMaxChargingMinutes(setParametersd.getMaxChargingMinutes());
        config.setStationEnabled(setParametersd.isStationEnabled());
        config.setBatchSchedulingEnabled(setParametersd.isBatchSchedulingEnabled());
        config.setFullBatchEnabled(setParametersd.isFullBatchEnabled());
        config.setFullBatchCapacity(setParametersd.getFullBatchCapacity());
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
