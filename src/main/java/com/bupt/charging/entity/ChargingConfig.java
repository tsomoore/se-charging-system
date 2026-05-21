package com.bupt.charging.entity;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import javax.persistence.*;

/**
 * 充电站全局配置 — UC_12 配置充电桩参数
 * 单例表，只有一行记录
 */
@Entity
@Table(name = "charging_config")
@Getter
@Setter
@NoArgsConstructor
public class ChargingConfig extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // ── 充电桩比例 ──
    @Column(nullable = false)
    private int fastPileCount = 3;
    @Column(nullable = false)
    private int slowPileCount = 2;

    // ── 共享等候区容量 ──
    @Column(nullable = false)
    private int sharedWaitingCapacity = 20;

    // ── 排队策略 ──
    @Column(nullable = false)
    private int maxQueuePerPile = 2;
    @Column(nullable = false)
    private int maxAvailableSlots = 25;

    // ── 到场时限（分钟） ──
    @Column(nullable = false)
    private int arrivalDeadlineMinutes = 30;

    // ── 免费驶离缓冲（分钟） ──
    @Column(nullable = false)
    private int freeLeaveBufferMinutes = 10;

    // ── 超时停车费率（元/分钟） ──
    @Column(nullable = false)
    private double overtimeFeePerMinute = 0.5;

    // ── 故障不收费开关 ──
    @Column(nullable = false)
    private boolean faultFreeCharging = true;

    // ── 最长充电时间限制（分钟） ──
    @Column(nullable = false)
    private int maxChargingMinutes = 120;

    // ── 充电站全局启停开关 ──
    @Column(nullable = false)
    private boolean stationEnabled = true;

    // ── 扩展调度 §8a：单次批量调度（多空位时同时分配） ──
    @Column(nullable = false)
    private boolean batchSchedulingEnabled = false;

    // ── 扩展调度 §8b：全量批量调度（满容量时触发，不区分快慢模式和顺序） ──
    @Column(nullable = false)
    private boolean fullBatchEnabled = false;
    /** 触发全量批的阈值；默认 = maxAvailableSlots */
    @Column(nullable = false)
    private int fullBatchCapacity = 25;
}
