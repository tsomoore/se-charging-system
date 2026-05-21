package com.bupt.charging.repository;

import com.bupt.charging.entity.ChargingRequest;
import com.bupt.charging.entity.PileType;
import com.bupt.charging.entity.RequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface ChargingRequestRepository extends JpaRepository<ChargingRequest, Long> {

    /** 按状态查请求 */
    List<ChargingRequest> findByStatus(RequestStatus status);

    /** 按车主查所有请求 */
    List<ChargingRequest> findBySubmitterId(Long submitterId);

    /** 按车主+状态查（如某车主进行中的请求） */
    List<ChargingRequest> findBySubmitterIdAndStatus(Long submitterId, RequestStatus status);

    /** 按充电类型+状态查（用于调度扫描：快充队列中有多少待处理） */
    List<ChargingRequest> findByRequestedPileTypeAndStatus(PileType type, RequestStatus status);

    /** 查某桩当前关联的请求（ASSIGNED/IN_PROGRESS） */
    @Query("SELECT r FROM ChargingRequest r WHERE r.assignedPile.id = :pileId " +
           "AND r.status IN ('ASSIGNED', 'IN_PROGRESS')")
    List<ChargingRequest> findActiveByPileId(@Param("pileId") Long pileId);

    /** 查超时未分配的请求（超过 N 分钟仍为 PENDING/QUEUED） */
    List<ChargingRequest> findByStatusAndCreatedAtBefore(RequestStatus status, LocalDateTime time);

    /** 按请求编号查 */
    Optional<ChargingRequest> findByRequestNumber(String requestNumber);

    /** 统计某车主未完成的请求数 */
    long countBySubmitterIdAndStatusIn(Long submitterId, List<RequestStatus> activeStatuses);

    /** 统计某类型在共享等候区的人数 */
    long countByRequestedPileTypeAndStatus(PileType type, RequestStatus status);

    /** 统计某状态的请求数（用于 §8b 全量批触发检测） */
    long countByStatus(RequestStatus status);
}
