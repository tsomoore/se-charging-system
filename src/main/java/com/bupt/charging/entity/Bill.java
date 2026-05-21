package com.bupt.charging.entity;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import javax.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * 账单 — 一次充电会话的费用结算单
 * 对应用例：UC_07 结束充电并生成账单、UC_12 出具账单/详单
 */
@Entity
@Table(name = "bill")
@Getter
@Setter
@NoArgsConstructor
public class Bill extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 账单编号，如 BIL-20260410-001 */
    @Column(nullable = false, unique = true, length = 30)
    private String billNumber;

    /** 关联的充电会话 */
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "session_id", nullable = false, unique = true)
    @JsonIgnoreProperties({"bill", "overtimeRecord"})
    private ChargingSession session;

    /** 总金额 */
    @Column(nullable = false)
    private Double totalAmount = 0.0;

    /** 已支付金额 */
    private Double paidAmount = 0.0;

    /** 账单状态 */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BillStatus status = BillStatus.UNPAID;

    /** 支付时间 */
    private LocalDateTime paidAt;

    /** 账单明细项 */
    @OneToMany(mappedBy = "bill", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonIgnoreProperties({"bill"})
    private List<BillItem> items = new ArrayList<>();
}
