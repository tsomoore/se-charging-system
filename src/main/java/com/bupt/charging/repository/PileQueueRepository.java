package com.bupt.charging.repository;

import com.bupt.charging.entity.PileQueue;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PileQueueRepository extends JpaRepository<PileQueue, Long> {

    /** 查某桩队列（按位序升序） */
    List<PileQueue> findByPileIdOrderByPositionAsc(Long pileId);

    /** 统计某桩队列当前人数 */
    long countByPileId(Long pileId);

    /** 查某请求在哪个桩队列中 */
    Optional<PileQueue> findByRequestId(Long requestId);

    /** 删除某桩队列中位置 >= 给定值的所有记录（出队后前移用） */
    @Modifying
    @Query("UPDATE PileQueue pq SET pq.position = pq.position - 1 " +
           "WHERE pq.pile.id = :pileId AND pq.position > :position")
    void shiftPositionsDown(@Param("pileId") Long pileId, @Param("position") Integer position);
}
