package com.amway.assessment.lottery.domain.service;

import com.amway.assessment.lottery.domain.exception.InvalidConfigException;
import com.amway.assessment.lottery.domain.model.PrizeCandidate;

import java.security.SecureRandom;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.random.RandomGenerator;

/**
 * Pure Java Domain Service (Zero Spring dependencies) implementing exact
 * basis-point
 * weighted lottery sampling (10,000 bps = 100.00%).
 * Uses SecureRandom by default to prevent RNG prediction attacks (OWASP A02).
 */
public class WeightedRandomPicker {

    public static final int TOTAL_BASIS_POINTS = 10_000;
    public static final String NO_PRIZE_LABEL = "銘謝惠顧";

    private final RandomGenerator randomGenerator;

    public WeightedRandomPicker() {
        this(new SecureRandom());
    }

    public WeightedRandomPicker(RandomGenerator randomGenerator) {
        if (randomGenerator == null) {
            throw new IllegalArgumentException("randomGenerator must not be null");
        }
        this.randomGenerator = randomGenerator;
    }

    /**
     * Validates that each prize probability is in [0, 10000] and their sum <=
     * 10000.
     * The remainder (10000 - sum) automatically represents "銘謝惠顧" (No Prize).
     */
    public static int validateAndSumBps(Collection<Integer> probabilityBpsList) {
        if (probabilityBpsList == null || probabilityBpsList.isEmpty()) {
            throw new InvalidConfigException("At least one prize must be configured.");
        }
        int sum = 0;
        for (Integer bps : probabilityBpsList) {
            if (bps == null || bps < 0 || bps > TOTAL_BASIS_POINTS) {
                throw new InvalidConfigException("Prize probabilityBps must be between 0 and 10000.");
            }
            sum += bps;
            if (sum > TOTAL_BASIS_POINTS) {
                throw new InvalidConfigException("Total prize probability exceeds 100% (10000 bps).");
            }
        }
        return sum;
    }

    public static int calculateNoPrizeBps(Collection<Integer> probabilityBpsList) {
        return TOTAL_BASIS_POINTS - validateAndSumBps(probabilityBpsList);
    }

    /**
     * Draws one outcome from the configured wheel.
     * Prizes with remainingStock <= 0 are skipped and implicitly fall back to
     * "銘謝惠顧".
     *
     * @return selected PrizeCandidate, or Optional.empty() for "銘謝惠顧"
     */
    public Optional<PrizeCandidate> pick(List<PrizeCandidate> candidates) {
        if (candidates == null || candidates.isEmpty()) {
            return Optional.empty();
        }
        int roll = randomGenerator.nextInt(TOTAL_BASIS_POINTS);
        int cursor = 0;
        for (PrizeCandidate candidate : candidates) {
            int weight = candidate.probabilityBps();
            if (weight <= 0) {
                continue;
            }
            cursor += weight;
            if (roll < cursor) {
                if (candidate.remainingStock() <= 0) {
                    return Optional.empty();
                }
                return Optional.of(candidate);
            }
        }
        return Optional.empty();
    }
}
