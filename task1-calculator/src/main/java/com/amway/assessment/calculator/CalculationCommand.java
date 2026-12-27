package com.amway.assessment.calculator;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Command + Immutable Memento Pattern.
 * Captures immutable before/after BigDecimal snapshots so undo/redo never suffers
 * from floating-point or inverse-operation hysteresis drift (e.g., 1 / 3 * 3 != 1).
 */
public final class CalculationCommand {

    private final BigDecimal previousValue;
    private final BigDecimal nextValue;
    private final String description;

    public CalculationCommand(BigDecimal previousValue, BigDecimal nextValue, String description) {
        this.previousValue = Objects.requireNonNull(previousValue, "previousValue must not be null");
        this.nextValue = Objects.requireNonNull(nextValue, "nextValue must not be null");
        this.description = Objects.requireNonNull(description, "description must not be null");
    }

    public BigDecimal getPreviousValue() {
        return previousValue;
    }

    public BigDecimal getNextValue() {
        return nextValue;
    }

    public String getDescription() {
        return description;
    }

    /**
     * GoF Reversible check: a command with zero net effect (e.g., clearing 0)
     * does not need to pollute the undo stack.
     */
    public boolean isReversible() {
        return previousValue.compareTo(nextValue) != 0;
    }
}
