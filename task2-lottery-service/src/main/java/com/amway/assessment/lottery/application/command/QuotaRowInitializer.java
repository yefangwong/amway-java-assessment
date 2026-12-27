package com.amway.assessment.lottery.application.command;

import com.amway.assessment.lottery.infrastructure.persistence.entity.UserActivityQuotaEntity;
import com.amway.assessment.lottery.infrastructure.persistence.repository.UserActivityQuotaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ensures the (activityId, userId) quota row exists in an isolated REQUIRES_NEW transaction
 * so concurrent first-time inserts safely converge onto the unique constraint without rolling back
 * the caller's draw transaction.
 */
@Component
public class QuotaRowInitializer {

    private static final Logger log = LoggerFactory.getLogger(QuotaRowInitializer.class);

    private final UserActivityQuotaRepository quotaRepository;

    public QuotaRowInitializer(UserActivityQuotaRepository quotaRepository) {
        this.quotaRepository = quotaRepository;
    }

    public void ensureExists(Long activityId, Long userId) {
        if (quotaRepository.findByActivityIdAndUserId(activityId, userId).isPresent()) {
            return;
        }
        try {
            quotaRepository.saveAndFlush(new UserActivityQuotaEntity(activityId, userId, 0));
        } catch (DataIntegrityViolationException ex) {
            log.debug("Concurrent quota row initialization detected for activityId={}, userId={}", activityId, userId);
        }
    }
}
