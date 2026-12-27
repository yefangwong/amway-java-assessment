package com.amway.assessment.calculator;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Strategy Pattern interface for binary arithmetic operations.
 * Open for extension (new operations like power, modulo) without modifying Calculator.
 */
@FunctionalInterface
public interface BinaryOperation {

    /**
     * Applies this operation to left and right operands with explicit precision rules.
     *
     * @param left          current accumulator value
     * @param right         incoming operand
     * @param internalScale minimum scale used for non-terminating operations (e.g. division)
     * @param roundingMode  rounding strategy
     * @return exact or scaled immutable BigDecimal result
     */
    BigDecimal apply(BigDecimal left, BigDecimal right, int internalScale, RoundingMode roundingMode);
}
