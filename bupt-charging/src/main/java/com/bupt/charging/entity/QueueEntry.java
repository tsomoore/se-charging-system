package com.bupt.charging.entity;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import javax.persistence.*;
import java.time.LocalDateTime;

/**
 * 排队条目 — 等待队列中的一条记录
 * 对应用例：UC_03 分配充电桩或队列号、UC_04 管理多级队列
 * 快充队列与慢充队列分开管理
 */
@Entity
@Table(name = "queue_entry")
@Getter
@Setter
@NoArgsConstructor
public class QueueEntry extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 所属队列类型：快充队列 / 慢充队列 */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private PileType queueType;

    /** 当前排队位置（1-based，动态调整） */
    @Column(nullable = false)
    private Integer position;

    /** 关联的充电请求 */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "request_id", nullable = false)
    private ChargingRequest request;

    /** 入队时间 */
    @Column(nullable = false)
    private LocalDateTime joinedAt;

    /** 预计等待时间（分钟） */
    private Integer estimatedWaitMinutes;
}
