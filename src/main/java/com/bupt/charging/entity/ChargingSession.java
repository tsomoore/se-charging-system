package com.bupt.charging.entity;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import javax.persistence.*;
import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * 充电会话 — 车辆在充电桩上的一次充电过程
 * 对应用例：UC_05 按时到场开始充电、UC_07 结束充电并生成账单
 * 对应异常：UC_08 故障处理、UC_09 收取超时停车费
 */
@Entity
@Table(name = "charging_session")
@Getter
@Setter
@NoArgsConstructor
public class ChargingSession extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 会话编号，如 SES-20260410-001 */
    @Column(nullable = false, unique = true, length = 30)
    private String sessionNumber;

    /** 使用的充电桩 */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "pile_id", nullable = false)
    @JsonIgnoreProperties({"hibernateLazyInitializer", "handler", "sessions"})
    private ChargingPile pile;

    /** 关联的充电请求 */
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "request_id", nullable = false, unique = true)
    @JsonIgnoreProperties({"hibernateLazyInitializer", "handler", "session", "vehicle", "submitter", "assignedPile"})
    private ChargingRequest request;

    /** 充电车辆 */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "vehicle_id", nullable = false)
    private Vehicle vehicle;

    /** 充电开始时间 */
    @Column(nullable = false)
    private LocalDateTime startTime;

    /** 预计结束时间（根据充电模式估算） */
    private LocalDateTime estimatedEndTime;

    /** 实际结束时间 */
    private LocalDateTime endTime;

    /** 实际充电时长（分钟） */
    private Integer actualDurationMinutes;

    /** 消耗电量（kWh） */
    private Double energyConsumed;

    /** 充电费用 */
    private Double chargingCost;

    /** 会话结束原因（手动结束可为null，自动结束记录原因） */
    private String reason;

    /** 会话状态 */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SessionStatus status = SessionStatus.CHARGING;

    /** 对应的账单（一对一） */
    @OneToOne(mappedBy = "session")
    @JsonIgnoreProperties({"session"})
    private Bill bill;

    /** 超时停车记录 */
    @OneToOne(mappedBy = "session")
    @JsonIgnoreProperties({"session"})
    private ParkingOvertimeRecord overtimeRecord;

    /** 实时电量 (kWh) — 充电中计算，结束时为 energyConsumed */
    @Transient
    private Double liveEnergy;

    /** 实时费用 (元) — 充电中计算，结束时为 chargingCost */
    @Transient
    private Double liveCost;

    /** 已充电时长 (分钟) */
    @Transient
    private Long liveMinutes;
}
