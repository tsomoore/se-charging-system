package com.bupt.charging.repository;

import com.bupt.charging.entity.ChargingDetail;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface ChargingDetailRepository extends JpaRepository<ChargingDetail, Long> {

    List<ChargingDetail> findBySession_Vehicle_Owner_IdOrderByGeneratedAtDesc(Long ownerId);

    List<ChargingDetail> findBySession_Pile_IdAndGeneratedAtBetween(
            Long pileId, LocalDateTime start, LocalDateTime end);

    List<ChargingDetail> findByGeneratedAtBetweenOrderByGeneratedAtDesc(
            LocalDateTime start, LocalDateTime end);

    long countBySession_Pile_IdAndGeneratedAtBetween(Long pileId, LocalDateTime start, LocalDateTime end);

    @Query(value = "SELECT COALESCE(MAX(CAST(SUBSTRING(detail_number, 15) AS INT)), 0) FROM charging_detail WHERE detail_number LIKE :prefix", nativeQuery = true)
    int findMaxSeqByPrefix(@Param("prefix") String prefix);
}
