package com.bupt.charging.repository;

import com.bupt.charging.entity.ChargingDetail;
import org.springframework.data.jpa.repository.JpaRepository;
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
}
