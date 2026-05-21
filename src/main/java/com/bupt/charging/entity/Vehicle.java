package com.bupt.charging.entity;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import javax.persistence.*;
import com.fasterxml.jackson.annotation.JsonIgnore;

/**
 * 车辆 — 车主的充电载体
 * 对应领域模型：Vehicle
 */
@Entity
@Table(name = "vehicle")
@Getter
@Setter
@NoArgsConstructor
public class Vehicle extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 车牌号 */
    @Column(nullable = false, unique = true, length = 20)
    private String plateNumber;

    /** 车型（可选） */
    @Column(length = 50)
    private String vehicleModel;

    /** 电池总容量（kWh） */
    @Column
    private Double batteryCapacity;

    /** 所属车主 */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id", nullable = false)
    @JsonIgnore
    private User owner;
}
