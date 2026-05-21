package com.bupt.charging.entity;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import javax.persistence.*;
import java.time.LocalDateTime;

/**
 * 故障记录 — 充电桩故障的报告与处理
 * 对应用例：UC_08 故障处理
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
    private ChargingPile pile;

    /** 故障发生 / 被报告的时间 */
    @Column(nullable = false)
    private LocalDateTime reportedAt;

    /** 故障解决时间 */
    private LocalDateTime resolvedAt;

    /** 故障描述 */
    @Column(nullable = false, length = 500)
    private String description;

    /** 是否已解决 */
    @Column(nullable = false)
    private Boolean resolved = false;

    /** 报告人（管理员） */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reported_by_id", nullable = false)
    private User reportedBy;
}
