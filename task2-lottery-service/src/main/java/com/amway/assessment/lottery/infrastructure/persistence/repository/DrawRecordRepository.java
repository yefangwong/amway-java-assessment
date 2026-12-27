package com.amway.assessment.lottery.infrastructure.persistence.repository;

import com.amway.assessment.lottery.infrastructure.persistence.entity.DrawRecordEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DrawRecordRepository extends JpaRepository<DrawRecordEntity, Long> {

        List<DrawRecordEntity> findByActivityIdAndUserIdAndIdempotencyKeyOrderByIdAsc(
                        Long activityId, Long userId, String idempotencyKey);

        Page<DrawRecordEntity> findByActivityIdAndUserIdOrderByDrawnAtDesc(
                        Long activityId, Long userId, Pageable pageable);
}
