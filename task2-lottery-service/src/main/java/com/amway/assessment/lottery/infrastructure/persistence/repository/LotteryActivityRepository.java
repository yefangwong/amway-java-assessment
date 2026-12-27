package com.amway.assessment.lottery.infrastructure.persistence.repository;

import com.amway.assessment.lottery.infrastructure.persistence.entity.LotteryActivityEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LotteryActivityRepository extends JpaRepository<LotteryActivityEntity, Long> {
    List<LotteryActivityEntity> findByStatusOrderByIdAsc(String status);
}

