package com.bupt.charging.entity;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import javax.persistence.*;
import java.util.ArrayList;
import java.util.List;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * 充电桩 — 物理设备
 * 对应领域模型：ChargingPile/FastPile/SlowPile
 * 快充/慢充通过 type 字段区分，继承关系扁平化为一表
 */
@Entity
@Table(name = "charging_pile")
@Getter
@Setter
@NoArgsConstructor
@JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
public class ChargingPile extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 桩编号，如 P01 */
    @Column(nullable = false, unique = true, length = 10)
    private String pileNumber;

    /** 桩类型：快充 / 慢充 */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private PileType type;

    /** 当前状态 */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PileStatus status = PileStatus.AVAILABLE;

    /** 位置描述（可选） */
    @Column(length = 100)
    private String location;

    /** 累计充电次数（系统启动后） */
    @Column(nullable = false)
    private int cumulativeChargeCount = 0;

    /** 累计充电总时长（分钟） */
    @Column(nullable = false)
    private long cumulativeChargeTimeMinutes = 0;

    /** 累计充电电量（度） */
    @Column(nullable = false)
    private double cumulativeChargePower = 0.0;

    /** 该桩上的充电会话 */
    @OneToMany(mappedBy = "pile")
    @JsonIgnore
    private List<ChargingSession> sessions = new ArrayList<>();

    /** 该桩的故障记录 */
    @OneToMany(mappedBy = "pile")
    @JsonIgnore
    private List<FaultRecord> faultRecords = new ArrayList<>();
}
