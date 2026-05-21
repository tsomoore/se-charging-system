package com.bupt.charging.entity;

/**
 * 充电桩状态
 */
public enum PileStatus {
    AVAILABLE,    // 空闲可用
    OCCUPIED,     // 充电中
    FAULT,        // 故障
    MAINTENANCE   // 维护中
}
