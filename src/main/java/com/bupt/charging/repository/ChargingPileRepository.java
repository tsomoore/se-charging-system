package com.bupt.charging.repository;

import com.bupt.charging.entity.ChargingPile;
import com.bupt.charging.entity.PileStatus;
import com.bupt.charging.entity.PileType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ChargingPileRepository extends JpaRepository<ChargingPile, Long> {

    /** 按桩编号查 */
    Optional<ChargingPile> findByPileNumber(String pileNumber);

    /** 按状态查所有桩（如查所有空闲桩） */
    List<ChargingPile> findByStatus(PileStatus status);

    /** 按类型查 */
    List<ChargingPile> findByType(PileType type);

    /** 按类型+状态查（如查空闲快充桩） */
    List<ChargingPile> findByTypeAndStatus(PileType type, PileStatus status);

    /** 统计某类型可用桩数（用于调度判断） */
    long countByTypeAndStatus(PileType type, PileStatus status);

    /** 统计某状态的全部桩数 */
    long countByStatus(PileStatus status);
}
