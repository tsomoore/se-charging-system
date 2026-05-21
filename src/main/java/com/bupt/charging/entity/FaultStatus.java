package com.bupt.charging.entity;

/**
 * 故障处理状态 — UC_08 确认制流程
 */
public enum FaultStatus {
    /** 待管理员确认 */
    PENDING,

    /** 管理员已确认（桩进入 FAULT，中断充电） */
    CONFIRMED,

    /** 管理员已驳回（误报，不影响桩） */
    REJECTED,

    /** 已解决（桩恢复可用） */
    RESOLVED
}
