package com.bupt.charging.repository;

import com.bupt.charging.entity.ParkingOvertimeRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ParkingOvertimeRecordRepository extends JpaRepository<ParkingOvertimeRecord, Long> {

    /** 按会话查超时记录 */
    Optional<ParkingOvertimeRecord> findBySessionId(Long sessionId);

    /** 查未缴费的超时记录 */
    List<ParkingOvertimeRecord> findByPaidFalse();
}
