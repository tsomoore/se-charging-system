package com.bupt.charging.repository;

import com.bupt.charging.entity.BillItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BillItemRepository extends JpaRepository<BillItem, Long> {

    /** 查某账单的所有明细 */
    List<BillItem> findByBillId(Long billId);
}
