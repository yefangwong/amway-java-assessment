package com.amway.assessment.calculator;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;

/**
 * High-precision Calculator supporting +, -, *, /, clear, and arbitrary-level LIFO undo/redo.
 *
 * <p>Design Highlights:
 * <ul>
 *   <li>Strategy Pattern ({@link BinaryOperation}) for OCP-compliant arithmetic extensibility.</li>
 *   <li>Command + Immutable Memento ({@link CalculationCommand}) to prevent hysteresis drift.</li>
 *   <li>LIFO {@link CommandHistory} using {@code ArrayDeque}, clearing redo on new operations.</li>
 *   <li>Internal high precision (scale >= 10) with display precision >= 6 decimal places.</li>
 * </ul>
 */
public class Calculator {

    public static final int MIN_DISPLAY_SCALE = 6;
    public static final int DEFAULT_INTERNAL_SCALE = 10;

    private final int displayScale;
    private final int internalScale;
    private final RoundingMode roundingMode;
    private final CommandHistory history;
    private BigDecimal currentValue;

    public Calculator() {
        this(BigDecimal.ZERO, MIN_DISPLAY_SCALE, DEFAULT_INTERNAL_SCALE, RoundingMode.HALF_UP);
    }

    public Calculator(BigDecimal initialValue) {
        this(initialValue, MIN_DISPLAY_SCALE, DEFAULT_INTERNAL_SCALE, RoundingMode.HALF_UP);
    }

    public Calculator(BigDecimal initialValue, int displayScale, int internalScale, RoundingMode roundingMode) {
        if (initialValue == null) {
            throw new CalculatorException("Initial value must not be null.");
        }
        if (displayScale < MIN_DISPLAY_SCALE) {
            throw new CalculatorException("Display scale must be at least " + MIN_DISPLAY_SCALE + ".");
        }
        if (internalScale < displayScale) {
            throw new CalculatorException("Internal scale must be >= display scale.");
        }
        if (roundingMode == null) {
            throw new CalculatorException("RoundingMode must not be null.");
        }
        this.displayScale = displayScale;
        this.internalScale = internalScale;
        this.roundingMode = roundingMode;
        this.history = new CommandHistory();
        this.currentValue = normalizeZero(initialValue);
    }

    public BigDecimal add(BigDecimal operand) {
        return apply(StandardOperation.ADD, operand, "ADD " + operand);
    }

    public BigDecimal subtract(BigDecimal operand) {
        return apply(StandardOperation.SUBTRACT, operand, "SUBTRACT " + operand);
    }

    public BigDecimal multiply(BigDecimal operand) {
        return apply(StandardOperation.MULTIPLY, operand, "MULTIPLY " + operand);
    }

    public BigDecimal divide(BigDecimal operand) {
        return apply(StandardOperation.DIVIDE, operand, "DIVIDE " + operand);
    }

    /**
     * Executes any custom {@link BinaryOperation} strategy (Open-Closed Principle).
     */
    public BigDecimal apply(BinaryOperation operation, BigDecimal operand) {
        return apply(operation, operand, "CUSTOM " + operand);
    }

    private BigDecimal apply(BinaryOperation operation, BigDecimal operand, String description) {
        if (operation == null) {
            throw new CalculatorException("Operation must not be null.");
        }
        if (operand == null) {
            throw new CalculatorException("Operand must not be null.");
        }
        BigDecimal previous = this.currentValue;
        BigDecimal next = normalizeZero(operation.apply(previous, operand, internalScale, roundingMode));
        CalculationCommand command = new CalculationCommand(previous, next, description);
        this.currentValue = next;
        this.history.record(command);
        return getCurrentValue();
    }

    /**
     * Resets the current value to zero. Recorded as an undoable command if current value was non-zero.
     */
    public BigDecimal clear() {
        BigDecimal previous = this.currentValue;
        BigDecimal next = BigDecimal.ZERO;
        CalculationCommand command = new CalculationCommand(previous, next, "CLEAR");
        this.currentValue = next;
        this.history.record(command);
        return getCurrentValue();
    }

    /**
     * Reverts the most recent reversible operation (LIFO).
     *
     * @return true if an operation was undone, false if undo stack is empty
     */
    public boolean undo() {
        Optional<CalculationCommand> command = history.undo();
        if (command.isEmpty()) {
            return false;
        }
        this.currentValue = command.get().getPreviousValue();
        return true;
    }

    /**
     * Re-applies the most recently undone operation (LIFO).
     *
     * @return true if an operation was redone, false if redo stack is empty
     */
    public boolean redo() {
        Optional<CalculationCommand> command = history.redo();
        if (command.isEmpty()) {
            return false;
        }
        this.currentValue = command.get().getNextValue();
        return true;
    }

    /**
     * Returns the current result rounded to at least 6 decimal places with -0 normalized to 0.
     */
    public BigDecimal getCurrentValue() {
        BigDecimal scaled = currentValue.setScale(displayScale, roundingMode);
        return normalizeZero(scaled).setScale(displayScale, roundingMode);
    }

    /**
     * Returns a plain string representation (never scientific notation) at display scale.
     */
    public String getDisplayString() {
        return getCurrentValue().toPlainString();
    }

    public boolean canUndo() {
        return history.canUndo();
    }

    public boolean canRedo() {
        return history.canRedo();
    }

    private BigDecimal normalizeZero(BigDecimal value) {
        return value.compareTo(BigDecimal.ZERO) == 0 ? BigDecimal.ZERO : value;
    }
}
