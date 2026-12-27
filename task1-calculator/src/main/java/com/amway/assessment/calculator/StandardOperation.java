package com.amway.assessment.calculator;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Built-in arithmetic strategies supporting arbitrary-precision BigDecimal calculation.
 */
public enum StandardOperation implements BinaryOperation {

    ADD {
        @Override
        public BigDecimal apply(BigDecimal left, BigDecimal right, int internalScale, RoundingMode roundingMode) {
            return left.add(right);
        }
    },
    SUBTRACT {
        @Override
        public BigDecimal apply(BigDecimal left, BigDecimal right, int internalScale, RoundingMode roundingMode) {
            return left.subtract(right);
        }
    },
    MULTIPLY {
        @Override
        public BigDecimal apply(BigDecimal left, BigDecimal right, int internalScale, RoundingMode roundingMode) {
            return left.multiply(right);
        }
    },
    DIVIDE {
        @Override
        public BigDecimal apply(BigDecimal left, BigDecimal right, int internalScale, RoundingMode roundingMode) {
            if (right.compareTo(BigDecimal.ZERO) == 0) {
                throw new CalculatorException("Division by zero is not allowed.");
            }
            return left.divide(right, internalScale, roundingMode);
        }
    }
}
