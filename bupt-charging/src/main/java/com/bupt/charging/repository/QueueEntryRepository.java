package com.bupt.charging.repository;

import com.bupt.charging.entity.PileType;
import com.bupt.charging.entity.QueueEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface QueueEntryRepository extends JpaRepository<QueueEntry, Long> {

    /** 查某队列类型的所有排队员（按位置升序） */
    List<QueueEntry> findByQueueTypeOrderByPositionAsc(PileType queueType);

    /** 查某请求的排队记录 */
    Optional<QueueEntry> findByRequestId(Long requestId);

    /** 统计某队列当前人数 */
    long countByQueueType(PileType queueType);

    /** 查某队列中位置 >= 给定值的所有条目（用于出队后前移） */
    List<QueueEntry> findByQueueTypeAndPositionGreaterThanOrderByPositionAsc(PileType queueType, Integer position);

    /** 删除某请求的排队记录（出队用） */
    void deleteByRequestId(Long requestId);

    /** 更新位置（前移一位） */
    @Modifying
    @Query("UPDATE QueueEntry q SET q.position = q.position - 1 " +
           "WHERE q.queueType = :queueType AND q.position > :position")
    void shiftPositionsDown(@Param("queueType") PileType queueType, @Param("position") Integer position);
}
