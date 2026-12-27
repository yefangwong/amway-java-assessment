package com.amway.assessment.lottery.domain.service;

import com.amway.assessment.lottery.domain.exception.InvalidConfigException;
import com.amway.assessment.lottery.domain.model.PrizeCandidate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class WeightedRandomPickerTest {

    @Test
    @DisplayName("Monte Carlo 100,000 draws converge to configured probability distribution (5% / 15% / 30% / 50% No Prize)")
    void shouldMatchConfiguredProbabilityDistribution() {
        WeightedRandomPicker picker = new WeightedRandomPicker(new Random(20261227L));
        List<PrizeCandidate> candidates = List.of(
                new PrizeCandidate(1L, "Prize A", 100_000, 500),
                new PrizeCandidate(2L, "Prize B", 100_000, 1500),
                new PrizeCandidate(3L, "Prize C", 100_000, 3000)
        );

        int trials = 100_000;
        Map<String, Integer> counts = new HashMap<>();
        for (int i = 0; i < trials; i++) {
            String outcome = picker.pick(candidates)
                    .map(PrizeCandidate::name)
                    .orElse(WeightedRandomPicker.NO_PRIZE_LABEL);
            counts.merge(outcome, 1, Integer::sum);
        }

        assertEquals(0.05, counts.getOrDefault("Prize A", 0) / (double) trials, 0.005);
        assertEquals(0.15, counts.getOrDefault("Prize B", 0) / (double) trials, 0.005);
        assertEquals(0.30, counts.getOrDefault("Prize C", 0) / (double) trials, 0.005);
        assertEquals(0.50, counts.getOrDefault(WeightedRandomPicker.NO_PRIZE_LABEL, 0) / (double) trials, 0.005);
    }

    @Test
    @DisplayName("Out-of-stock prize falls back to No Prize even when hit by RNG")
    void shouldFallbackToNoPrizeWhenStockIsZero() {
        WeightedRandomPicker picker = new WeightedRandomPicker();
        List<PrizeCandidate> depleted = List.of(
                new PrizeCandidate(1L, "Zero Weight Prize", 10, 0),
                new PrizeCandidate(2L, "Empty Prize", 0, 10_000)
        );
        assertEquals(Optional.empty(), picker.pick(depleted));
        assertEquals(Optional.empty(), picker.pick(List.of()));
        assertEquals(Optional.empty(), picker.pick(null));
    }

    @Test
    @DisplayName("Validates basis-point probability boundaries and rejects invalid configurations")
    void shouldValidateProbabilityBpsBoundaries() {
        assertEquals(5000, WeightedRandomPicker.calculateNoPrizeBps(List.of(500, 1500, 3000)));
        assertEquals(0, WeightedRandomPicker.calculateNoPrizeBps(List.of(10_000)));

        assertThrows(InvalidConfigException.class, () -> WeightedRandomPicker.validateAndSumBps(List.of()));
        assertThrows(InvalidConfigException.class, () -> WeightedRandomPicker.validateAndSumBps(null));
        assertThrows(InvalidConfigException.class, () -> WeightedRandomPicker.validateAndSumBps(java.util.Arrays.asList(1000, null)));
        assertThrows(InvalidConfigException.class, () -> WeightedRandomPicker.validateAndSumBps(List.of(-1)));
        assertThrows(InvalidConfigException.class, () -> WeightedRandomPicker.validateAndSumBps(List.of(10_001)));
        assertThrows(InvalidConfigException.class, () -> WeightedRandomPicker.validateAndSumBps(List.of(6000, 4001)));
        assertThrows(IllegalArgumentException.class, () -> new WeightedRandomPicker(null));
    }
}

