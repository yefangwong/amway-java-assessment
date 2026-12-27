package com.amway.assessment.lottery.domain.model;

/**
 * Pure Java Value Object representing a prize slot on the lottery wheel.
 * probabilityBps uses basis points (0..10000 = 0.00%..100.00%) to eliminate
 * floating-point drift.
 */
public record PrizeCandidate(
                Long prizeId,
                String name,
                int remainingStock,
                int probabilityBps) {
}
