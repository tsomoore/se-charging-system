package com.bupt.charging.repository;

import com.bupt.charging.entity.Bill;
import com.bupt.charging.entity.BillStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BillRepository extends JpaRepository<Bill, Long> {

    /** 按会话查账单 */
    Optional<Bill> findBySessionId(Long sessionId);

    /** 按状态查 */
    List<Bill> findByStatus(BillStatus status);

    /** 按车主查（通过 Session → Vehicle → Owner） */
    List<Bill> findBySession_Vehicle_Owner_Id(Long ownerId);

    /** 按车辆查（通过 Session → Vehicle） */
    List<Bill> findBySession_Vehicle_Id(Long vehicleId);
}
