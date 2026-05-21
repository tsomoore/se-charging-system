package com.bupt.charging.entity;

/**
 * 充电会话状态
 */
public enum SessionStatus {
    CHARGING,           // 充电中
    COMPLETED,          // 正常完成
    TERMINATED,         // 用户提前终止
    FAULT_INTERRUPTED   // 因故障中断
}
