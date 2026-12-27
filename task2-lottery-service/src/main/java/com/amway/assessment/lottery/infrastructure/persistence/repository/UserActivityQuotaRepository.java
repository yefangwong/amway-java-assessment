package com.amway.assessment.lottery.infrastructure.persistence.repository;

import com.amway.assessment.lottery.infrastructure.persistence.entity.UserActivityQuotaEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UserActivityQuotaRepository extends JpaRepository<UserActivityQuotaEntity, Long> {

       Optional<UserActivityQuotaEntity> findByActivityIdAndUserId(Long activityId, Long userId);

       /**
        * Acquires a fine-grained per-user row lock (SELECT ... FOR UPDATE) to serialize
        * concurrent double-clicks carrying the same Idempotency-Key without blocking other users.
        */
       @Lock(LockModeType.PESSIMISTIC_WRITE)
       @Query("SELECT q FROM UserActivityQuotaEntity q WHERE q.activityId = :activityId AND q.userId = :userId")
       Optional<UserActivityQuotaEntity> findByActivityIdAndUserIdForUpdate(
                     @Param("activityId") Long activityId,
                     @Param("userId") Long userId);

       /**
        * Atomic conditional quota reservation preventing a user from exceeding
        * maxDrawsPerUser
        * under concurrent multi-device / replay requests.
        *
        * @return 1 if quota was reserved, 0 if limit would be exceeded
        */
       @Modifying(clearAutomatically = true, flushAutomatically = true)
       @Query("UPDATE UserActivityQuotaEntity q SET q.usedCount = q.usedCount + :drawCount " +
                     "WHERE q.activityId = :activityId AND q.userId = :userId AND (q.usedCount + :drawCount) <= :maxDraws")
       int incrementQuotaAtomically(@Param("activityId") Long activityId,
                     @Param("userId") Long userId,
                     @Param("drawCount") int drawCount,
                     @Param("maxDraws") int maxDraws);
}
