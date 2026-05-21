package com.bupt.charging.entity;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import javax.persistence.*;
import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * 充电请求 — 车主发起的一次充电申请
 * 对应用例：UC_01 提交充电请求、UC_02 校验请求有效性
 */
@Entity
@Table(name = "charging_request")
@Getter
@Setter
@NoArgsConstructor
public class ChargingRequest extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 请求编号，如 REQ-20260410-001 */
    @Column(nullable = false, unique = true, length = 30)
    private String requestNumber;

    /** 请求的充电类型：快充 or 慢充 */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private PileType requestedPileType;

    /** 请求状态 */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RequestStatus status = RequestStatus.PENDING;

    /** 排队号码（QUEUED/ASSIGNED 时有值） */
    private Integer queueNumber;

    /** 预计等待时间（分钟） */
    private Integer estimatedWaitMinutes;

    /** 提交请求的车主 */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "submitter_id", nullable = false)
    private User submitter;

    /** 关联的车辆 */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "vehicle_id", nullable = false)
    private Vehicle vehicle;

    /** 被分配到的充电桩（ASSIGNED 之后有值） */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_pile_id")
    private ChargingPile assignedPile;

    /** 分配时间 */
    private LocalDateTime assignedAt;

    /** 对应的充电会话（进入充电后创建，一对一） */
    @OneToOne(mappedBy = "request")
    @JsonIgnoreProperties({"request"})
    private ChargingSession session;
}
