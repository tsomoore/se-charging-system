package com.bupt.charging.entity;

/**
 * 账单明细类型
 */
public enum BillItemType {
    CHARGING_FEE,   // 充电费（电量 × 分时电价）
    SERVICE_FEE,    // 服务费（电量 × 服务费率）
    OVERTIME_FEE,   // 超时停车费
    OTHER           // 其他费用
}
