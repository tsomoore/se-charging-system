package com.bupt.charging.entity;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import javax.persistence.*;
import java.time.LocalDateTime;

/**
 * 充电详单 — 每次充电结束生成的详细记录（用户可见的充电历史）
 * 需求：详单编号、详单生成时间、充电桩编号、充电电量、充电时长、
 *       启动时间、停止时间、充电费用、服务费用、总费用
 * 对应：用例“收费管理”、“查单/对账”
 */
@Entity
@Table(name = "charging_detail")
@Getter
@Setter
@NoArgsConstructor
@JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
public class ChargingDetail extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 详单编号，如 DTL-20260508-001 */
    @Column(nullable = false, unique = true, length = 30)
    private String detailNumber;

    /** 详单生成时间 */
    @Column(nullable = false)
    private LocalDateTime generatedAt;

    /** 关联的充电会话 */
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "session_id", nullable = false, unique = true)
    private ChargingSession session;

    /** 使用的充电桩编号（冗余，方便查询） */
    @Column(nullable = false, length = 20)
    private String pileNumber;

    /** 充电电量（kWh） */
    @Column(nullable = false)
    private Double energyConsumed;

    /** 充电时长（分钟） */
    @Column(nullable = false)
    private Integer durationMinutes;

    /** 充电启动时间 */
    @Column(nullable = false)
    private LocalDateTime startTime;

    /** 充电停止时间 */
    @Column(nullable = false)
    private LocalDateTime endTime;

    /** 充电费用（元） */
    @Column(nullable = false)
    private Double chargingFee;

    /** 服务费用（元） */
    @Column(nullable = false)
    private Double serviceFee;

    /** 总费用（元）= 充电费 + 服务费 */
    @Column(nullable = false)
    private Double totalFee;

    /** 结束方式：NORMAL（正常结束）、USER_END（用户主动结束）、FAULT（故障终止） */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DetailEndType endType;

    /** 充电请求编号（冗余） */
    @Column(length = 30)
    private String requestNumber;

    // ======== 枚举 ========

    public enum DetailEndType {
        NORMAL,    // 正常充电完成
        USER_END,  // 用户主动结束
        FAULT      // 故障终止
    }
}
