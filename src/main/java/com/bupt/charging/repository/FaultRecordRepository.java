package com.bupt.charging.repository;

import com.bupt.charging.entity.FaultRecord;
import com.bupt.charging.entity.FaultStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface FaultRecordRepository extends JpaRepository<FaultRecord, Long> {

    /** 查某桩的所有故障记录 */
    List<FaultRecord> findByPileIdOrderByReportedAtDesc(Long pileId);

    /** 查未解决的故障（兼容旧接口：PENDING + CONFIRMED） */
    List<FaultRecord> findByResolvedFalse();

    /** 查某管理员报告的故障 */
    List<FaultRecord> findByReportedById(Long adminId);

    /** 全部故障（按时间倒序） */
    List<FaultRecord> findAllByOrderByReportedAtDesc();

    /** 查指定状态的故障 */
    List<FaultRecord> findByStatus(FaultStatus status);

    /** 查待确认或已确认的故障（管理面板用） */
    List<FaultRecord> findByStatusIn(List<FaultStatus> statuses);
}
