package com.bupt.charging.entity;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import javax.persistence.*;
import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * 超时停车记录 — 充电完成后未及时离开产生的费用
 * 对应用例：UC_09 收取超时停车费
 * 对应异常流程三：完成充电后无法按时离开
 */
@Entity
@Table(name = "parking_overtime_record")
@Getter
@Setter
@NoArgsConstructor
public class ParkingOvertimeRecord extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 关联的充电会话 */
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "session_id", nullable = false, unique = true)
    @JsonIgnoreProperties({"overtimeRecord", "bill"})
    private ChargingSession session;

    /** 应当离开的时间 */
    @Column(nullable = false)
    private LocalDateTime shouldLeaveAt;

    /** 实际离开时间 */
    private LocalDateTime actualLeaveAt;

    /** 超时分钟数 */
    private Integer overtimeMinutes;

    /** 超时费用 */
    private Double overtimeFee;

    /** 是否已缴费 */
    @Column(nullable = false)
    private Boolean paid = false;
}
