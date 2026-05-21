package com.bupt.charging.repository;

import com.bupt.charging.entity.FaultRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface FaultRecordRepository extends JpaRepository<FaultRecord, Long> {

    /** 查某桩的所有故障记录 */
    List<FaultRecord> findByPileIdOrderByReportedAtDesc(Long pileId);

    /** 查未解决的故障 */
    List<FaultRecord> findByResolvedFalse();

    /** 查某管理员报告的故障 */
    List<FaultRecord> findByReportedById(Long adminId);
}
