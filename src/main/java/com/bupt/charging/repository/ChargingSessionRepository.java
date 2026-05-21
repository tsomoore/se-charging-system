package com.bupt.charging.repository;

import com.bupt.charging.entity.ChargingSession;
import com.bupt.charging.entity.SessionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface ChargingSessionRepository extends JpaRepository<ChargingSession, Long> {

    /** 按状态查 */
    List<ChargingSession> findByStatus(SessionStatus status);

    /** 查某桩当前活跃的会话（CHARGING） */
    Optional<ChargingSession> findByPileIdAndStatus(Long pileId, SessionStatus status);

    /** 查某车主的全部会话 */
    List<ChargingSession> findByVehicle_Owner_Id(Long ownerId);

    /** 查某车主指定状态的会话 */
    List<ChargingSession> findByVehicle_Owner_IdAndStatus(Long ownerId, SessionStatus status);

    /** 查某桩的全部历史会话（按时间倒序） */
    List<ChargingSession> findByPileIdOrderByStartTimeDesc(Long pileId);

    /** 查某车辆的全部会话 */
    List<ChargingSession> findByVehicleIdOrderByStartTimeDesc(Long vehicleId);

    /** 查超时仍在充电的会话（estimatedEndTime 已过但未结束） */
    @Query("SELECT s FROM ChargingSession s WHERE s.status = 'CHARGING' AND s.estimatedEndTime < :now")
    List<ChargingSession> findOverdueCharging(@Param("now") LocalDateTime now);

    /** 按请求查会话 */
    Optional<ChargingSession> findByRequestId(Long requestId);

    /** 统计某时间段内的会话数 */
    long countByStartTimeBetween(LocalDateTime start, LocalDateTime end);
}
