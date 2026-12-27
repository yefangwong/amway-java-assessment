package com.amway.assessment.lottery.application.command;

import com.amway.assessment.lottery.domain.exception.ActivityNotAvailableException;
import com.amway.assessment.lottery.domain.exception.DrawLimitExceededException;
import com.amway.assessment.lottery.domain.exception.ResourceNotFoundException;
import com.amway.assessment.lottery.domain.model.PrizeCandidate;
import com.amway.assessment.lottery.domain.service.WeightedRandomPicker;
import com.amway.assessment.lottery.infrastructure.persistence.entity.DrawRecordEntity;
import com.amway.assessment.lottery.infrastructure.persistence.entity.LotteryActivityEntity;
import com.amway.assessment.lottery.infrastructure.persistence.entity.PrizeEntity;
import com.amway.assessment.lottery.infrastructure.persistence.entity.UserActivityQuotaEntity;
import com.amway.assessment.lottery.infrastructure.persistence.repository.DrawRecordRepository;
import com.amway.assessment.lottery.infrastructure.persistence.repository.LotteryActivityRepository;
import com.amway.assessment.lottery.infrastructure.persistence.repository.PrizeRepository;
import com.amway.assessment.lottery.infrastructure.persistence.repository.UserActivityQuotaRepository;
import com.amway.assessment.lottery.interfaces.dto.DrawResponse;
import com.amway.assessment.lottery.interfaces.dto.DrawResultItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * CQRS Command Service handling single and multi-draw lottery execution with:
 * 1) Idempotency-Key replay defense
 * 2) Activity availability window gate
 * 3) Atomic per-user quota reservation
 * 4) Basis-point SecureRandom weighted sampling
 * 5) Atomic DB stock deduction with Fail-Closed fallback to "銘謝惠顧"
 */
@Service
public class DrawLotteryCommandService {

    private static final Logger log = LoggerFactory.getLogger(DrawLotteryCommandService.class);

    private final LotteryActivityRepository activityRepository;
    private final PrizeRepository prizeRepository;
    private final UserActivityQuotaRepository quotaRepository;
    private final DrawRecordRepository drawRecordRepository;
    private final QuotaRowInitializer quotaRowInitializer;
    private final TransactionTemplate transactionTemplate;
    private final WeightedRandomPicker picker;

    public DrawLotteryCommandService(LotteryActivityRepository activityRepository,
                                     PrizeRepository prizeRepository,
                                     UserActivityQuotaRepository quotaRepository,
                                     DrawRecordRepository drawRecordRepository,
                                     QuotaRowInitializer quotaRowInitializer,
                                     TransactionTemplate transactionTemplate) {
        this.activityRepository = activityRepository;
        this.prizeRepository = prizeRepository;
        this.quotaRepository = quotaRepository;
        this.drawRecordRepository = drawRecordRepository;
        this.quotaRowInitializer = quotaRowInitializer;
        this.transactionTemplate = transactionTemplate;
        this.picker = new WeightedRandomPicker();
    }

    public DrawResponse execute(Long userId, Long activityId, int drawCount, String rawIdempotencyKey) {
        String idempotencyKey = normalizeKey(rawIdempotencyKey);

        // Fail fast before creating quota rows to avoid orphan quota records for non-existent activities
        if (!activityRepository.existsById(activityId)) {
            throw new ResourceNotFoundException("Lottery activity not found: " + activityId);
        }

        // Pre-create quota row outside the draw transaction to avoid HikariCP nested-connection starvation
        quotaRowInitializer.ensureExists(activityId, userId);

        return transactionTemplate.execute(status -> executeInTransaction(userId, activityId, drawCount, idempotencyKey));
    }

    private DrawResponse executeInTransaction(Long userId, Long activityId, int drawCount, String idempotencyKey) {
        LotteryActivityEntity activity = activityRepository.findById(activityId)
                .orElseThrow(() -> new ResourceNotFoundException("Lottery activity not found: " + activityId));

        // Acquire per-user row lock first so concurrent double-clicks with the same Idempotency-Key serialize safely
        quotaRepository.findByActivityIdAndUserIdForUpdate(activityId, userId);

        if (idempotencyKey != null) {
            List<DrawRecordEntity> existing = drawRecordRepository
                    .findByActivityIdAndUserIdAndIdempotencyKeyOrderByIdAsc(activityId, userId, idempotencyKey);
            if (!existing.isEmpty()) {
                int used = quotaRepository.findByActivityIdAndUserId(activityId, userId)
                        .map(UserActivityQuotaEntity::getUsedCount)
                        .orElse(0);
                List<DrawResultItem> replayItems = existing.stream()
                        .map(r -> new DrawResultItem(r.getPrizeId(), r.getPrizeName(), r.getWin()))
                        .toList();
                return new DrawResponse(activityId, replayItems, Math.max(0, activity.getMaxDrawsPerUser() - used), Boolean.TRUE);
            }
        }

        validateActivityWindow(activity);

        int quotaUpdated = quotaRepository.incrementQuotaAtomically(
                activityId, userId, drawCount, activity.getMaxDrawsPerUser());
        if (quotaUpdated == 0) {
            throw new DrawLimitExceededException(
                    "User exceeded maximum allowed draws (" + activity.getMaxDrawsPerUser() + ") for activity " + activityId);
        }

        List<PrizeEntity> prizeEntities = prizeRepository.findByActivityIdOrderByIdAsc(activityId);
        Map<Long, Integer> localStockCache = new HashMap<>();
        for (PrizeEntity entity : prizeEntities) {
            localStockCache.put(entity.getId(), entity.getRemainingStock());
        }

        List<DrawResultItem> results = new ArrayList<>(drawCount);
        for (int i = 0; i < drawCount; i++) {
            List<PrizeCandidate> candidates = prizeEntities.stream()
                    .map(p -> new PrizeCandidate(
                            p.getId(),
                            p.getName(),
                            localStockCache.getOrDefault(p.getId(), 0),
                            p.getProbabilityBps()))
                    .toList();

            Optional<PrizeCandidate> picked = picker.pick(candidates);
            if (picked.isPresent()) {
                PrizeCandidate winner = picked.get();
                int stockUpdated = prizeRepository.decrementStockAtomically(winner.prizeId());
                if (stockUpdated == 1) {
                    localStockCache.merge(winner.prizeId(), -1, Integer::sum);
                    drawRecordRepository.save(new DrawRecordEntity(
                            activityId, userId, winner.prizeId(), winner.name(), Boolean.TRUE, idempotencyKey));
                    results.add(new DrawResultItem(winner.prizeId(), winner.name(), Boolean.TRUE));
                    continue;
                }
                // Concurrent depletion detected -> Fail-Closed fallback to No Prize
                localStockCache.put(winner.prizeId(), 0);
                log.info("Prize id={} depleted under concurrency; falling back to {}", winner.prizeId(), WeightedRandomPicker.NO_PRIZE_LABEL);
            }

            drawRecordRepository.save(new DrawRecordEntity(
                    activityId, userId, null, WeightedRandomPicker.NO_PRIZE_LABEL, Boolean.FALSE, idempotencyKey));
            results.add(new DrawResultItem(null, WeightedRandomPicker.NO_PRIZE_LABEL, Boolean.FALSE));
        }

        int finalUsed = quotaRepository.findByActivityIdAndUserId(activityId, userId)
                .map(UserActivityQuotaEntity::getUsedCount)
                .orElse(activity.getMaxDrawsPerUser());
        int remaining = Math.max(0, activity.getMaxDrawsPerUser() - finalUsed);

        return new DrawResponse(activityId, results, remaining, Boolean.FALSE);
    }

    private void validateActivityWindow(LotteryActivityEntity activity) {
        if (!LotteryActivityEntity.STATUS_ACTIVE.equals(activity.getStatus())) {
            throw new ActivityNotAvailableException("Lottery activity is not active: " + activity.getId());
        }
        Instant now = Instant.now();
        if (now.isBefore(activity.getStartTime()) || now.isAfter(activity.getEndTime())) {
            throw new ActivityNotAvailableException("Lottery activity is outside its active schedule window.");
        }
    }

    private String normalizeKey(String key) {
        if (key == null || key.isBlank()) {
            return null;
        }
        String trimmed = key.trim();
        return trimmed.length() > 128 ? trimmed.substring(0, 128) : trimmed;
    }
}
