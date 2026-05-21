package com.bupt.charging.entity;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import javax.persistence.*;

/**
 * 账单明细 — 账单中的一项费用
 * 对应用例：UC_12 出具账单/详单
 */
@Entity
@Table(name = "bill_item")
@Getter
@Setter
@NoArgsConstructor
public class BillItem extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 所属账单 */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "bill_id", nullable = false)
    private Bill bill;

    /** 费用类型：充电费 / 超时费 / 其他 */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BillItemType itemType;

    /** 费用描述 */
    @Column(nullable = false, length = 200)
    private String description;

    /** 金额 */
    @Column(nullable = false)
    private Double amount;
}
