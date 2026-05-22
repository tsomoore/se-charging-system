package com.bupt.charging.entity;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import javax.persistence.*;
import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * 桩队列 — 每桩独立队列中的一条记录
 * 每桩最多容纳 M 辆车排队（M 可配置，默认 5）
 * 车从共享等候区被调度算法分配到某桩的队列后，在此等待该桩空闲
 */
@Entity
@Table(name = "pile_queue")
@Getter
@Setter
@NoArgsConstructor
public class PileQueue extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 所属充电桩 */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pile_id", nullable = false)
    @JsonIgnoreProperties({"hibernateLazyInitializer", "handler", "sessions"})
    private ChargingPile pile;

    /** 在该桩队列中的位置（1-based） */
    @Column(nullable = false)
    private Integer position;

    /** 关联的充电请求 */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "request_id", nullable = false)
    @JsonIgnoreProperties({"hibernateLazyInitializer", "handler", "session", "submitter"})
    private ChargingRequest request;

    /** 进入该桩队列的时间 */
    @Column(nullable = false)
    private LocalDateTime joinedAt;

    /** 预估等待时间（分钟） */
    private Integer estimatedWaitMinutes;
}
