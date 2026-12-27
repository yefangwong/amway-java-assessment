package com.amway.assessment.lottery.infrastructure.persistence.repository;

import com.amway.assessment.lottery.infrastructure.persistence.entity.PrizeEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface PrizeRepository extends JpaRepository<PrizeEntity, Long> {

    List<PrizeEntity> findByActivityIdOrderByIdAsc(Long activityId);

    void deleteByActivityId(Long activityId);

    /**
     * Atomic conditional stock deduction to prevent over-drawing across horizontal
     * instances.
     *
     * @return 1 if stock was decremented, 0 if stock was already depleted
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE PrizeEntity p SET p.remainingStock = p.remainingStock - 1 " +
            "WHERE p.id = :prizeId AND p.remainingStock > 0")
    int decrementStockAtomically(@Param("prizeId") Long prizeId);
}
