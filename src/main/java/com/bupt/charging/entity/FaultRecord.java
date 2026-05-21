package com.bupt.charging.entity;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import javax.persistence.*;
import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonIgnore;

/**
 * 故障记录 — 充电桩故障的报告与处理（确认制）
 * 对应用例：UC_08 故障处理
 * <p>
 * 流程：用户上报 → PENDING（待确认）→ 管理员确认（CONFIRMED，桩进入 FAULT）
 *       → 解决（RESOLVED） / 驳回（REJECTED）
 */
@Entity
@Table(name = "fault_record")
@Getter
@Setter
@NoArgsConstructor
public class FaultRecord extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 发生故障的充电桩 */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pile_id", nullable = false)
    @JsonIgnore
    private ChargingPile pile;

    /** 故障发生 / 被报告的时间 */
    @Column(nullable = false)
    private LocalDateTime reportedAt;

    /** 故障解决时间 */
    private LocalDateTime resolvedAt;

    /** 故障描述 */
    @Column(nullable = false, length = 500)
    private String description;

    /** 是否已解决（保留兼容） */
    @Column(nullable = false)
    private Boolean resolved = false;

    /** 故障处理状态 */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private FaultStatus status = FaultStatus.PENDING;

    /** 驳回原因（仅 REJECTED 状态时有值） */
    @Column(length = 500)
    private String rejectReason;

    /** 报告人（管理员） */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reported_by_id", nullable = false)
    @JsonIgnore
    private User reportedBy;
}
