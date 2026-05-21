package com.bupt.charging.entity;

/**
 * 充电请求状态
 */
public enum RequestStatus {
    PENDING,      // 待处理
    QUEUED,       // 已排队
    ASSIGNED,     // 已分配充电桩，等待入场
    IN_PROGRESS,  // 充电中
    COMPLETED,    // 已完成
    CANCELLED,    // 已取消
    TIMEOUT       // 到场超时
}
