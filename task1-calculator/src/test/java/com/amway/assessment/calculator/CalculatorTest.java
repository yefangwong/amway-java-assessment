package com.amway.assessment.calculator;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.math.RoundingMode;

import static org.junit.jupiter.api.Assertions.*;

class CalculatorTest {

    @ParameterizedTest(name = "{0} + {1} = {2}")
    @CsvSource({
            "0, 5.5, 5.500000",
            "10.123456, 0.000004, 10.123460",
            "-15.25, 5.25, -10.000000",
            "-3.5, -2.5, -6.000000"
    })
    @DisplayName("Addition supports positive, negative, and 6-decimal precision")
    void shouldAddCorrectly(String initial, String operand, String expected) {
        Calculator calc = new Calculator(new BigDecimal(initial));
        assertEquals(new BigDecimal(expected), calc.add(new BigDecimal(operand)));
        assertEquals(expected, calc.getDisplayString());
    }

    @Test
    @DisplayName("Subtraction, multiplication, and division handle negatives and precision >= 6")
    void shouldPerformBasicArithmeticAndNegatives() {
        Calculator calc = new Calculator(new BigDecimal("10"));
        assertEquals(new BigDecimal("15.500000"), calc.subtract(new BigDecimal("-5.5")));
        assertEquals(new BigDecimal("-31.000000"), calc.multiply(new BigDecimal("-2")));
        assertEquals(new BigDecimal("10.333333"), calc.divide(new BigDecimal("-3")));
    }

    @Test
    @DisplayName("Internal high precision avoids cumulative rounding error on 1 / 3 * 3")
    void shouldMaintainPrecisionAcrossChainedDivisionAndMultiplication() {
        Calculator calc = new Calculator(BigDecimal.ONE);
        assertEquals(new BigDecimal("0.333333"), calc.divide(new BigDecimal("3")));
        assertEquals(new BigDecimal("1.000000"), calc.multiply(new BigDecimal("3")));
    }

    @Test
    @DisplayName("Negative zero (-0.000000) is normalized to 0.000000")
    void shouldNormalizeNegativeZero() {
        Calculator calc = new Calculator(new BigDecimal("-5"));
        assertEquals("0.000000", calc.multiply(BigDecimal.ZERO).toPlainString());
        assertEquals("0.000000", calc.getDisplayString());
    }

    @Test
    @DisplayName("LIFO undo and redo preserve exact state without hysteresis drift")
    void shouldUndoAndRedoWithoutHysteresisDrift() {
        Calculator calc = new Calculator(BigDecimal.ONE);
        calc.divide(new BigDecimal("3")); // 0.333333...
        calc.multiply(BigDecimal.ZERO);   // 0

        assertTrue(calc.canUndo());
        assertFalse(calc.canRedo());

        // Undo multiply-by-zero restores exact 1/3 (impossible with inverse division)
        assertTrue(calc.undo());
        assertEquals("0.333333", calc.getDisplayString());
        assertTrue(calc.canRedo());

        // Undo divide-by-3 restores exact 1.000000 (not 0.999999 hysteresis)
        assertTrue(calc.undo());
        assertEquals("1.000000", calc.getDisplayString());
        assertFalse(calc.canUndo());

        // Empty undo stack safely returns false
        assertFalse(calc.undo());
        assertEquals("1.000000", calc.getDisplayString());

        // Redo replays in LIFO order
        assertTrue(calc.redo());
        assertEquals("0.333333", calc.getDisplayString());
        assertTrue(calc.redo());
        assertEquals("0.000000", calc.getDisplayString());
        assertFalse(calc.redo());
    }

    @Test
    @DisplayName("Executing a new operation after undo truncates the redo history")
    void shouldClearRedoStackWhenNewOperationExecutedAfterUndo() {
        Calculator calc = new Calculator();
        calc.add(new BigDecimal("10"));
        calc.add(new BigDecimal("5"));
        calc.multiply(new BigDecimal("2")); // 30

        assertTrue(calc.undo()); // 15
        assertTrue(calc.undo()); // 10
        assertTrue(calc.canRedo());

        // New branch: 10 - 3 = 7
        calc.subtract(new BigDecimal("3"));
        assertEquals("7.000000", calc.getDisplayString());
        assertFalse(calc.canRedo());
        assertFalse(calc.redo());
    }

    @Test
    @DisplayName("Clear is undoable when non-zero, and no-op (non-reversible) when already zero")
    void shouldHandleClearUndoability() {
        Calculator calc = new Calculator();
        // Clearing 0 has zero net effect -> should not pollute undo stack
        calc.clear();
        assertFalse(calc.canUndo());

        calc.add(new BigDecimal("42.5"));
        calc.clear();
        assertEquals("0.000000", calc.getDisplayString());
        assertTrue(calc.canUndo());

        assertTrue(calc.undo());
        assertEquals("42.500000", calc.getDisplayString());
        assertTrue(calc.redo());
        assertEquals("0.000000", calc.getDisplayString());
    }

    @Test
    @DisplayName("Supports custom BinaryOperation strategy via Open-Closed Principle")
    void shouldSupportCustomBinaryOperation() {
        Calculator calc = new Calculator(new BigDecimal("10"));
        BinaryOperation remainderOp = (left, right, scale, mode) -> left.remainder(right);
        assertEquals(new BigDecimal("1.000000"), calc.apply(remainderOp, new BigDecimal("3")));
        assertTrue(calc.undo());
        assertEquals(new BigDecimal("10.000000"), calc.getCurrentValue());
    }

    @Test
    @DisplayName("Throws CalculatorException on division by zero and invalid inputs")
    void shouldRejectInvalidInputsAndDivisionByZero() {
        Calculator calc = new Calculator(new BigDecimal("10"));

        assertThrows(CalculatorException.class, () -> calc.divide(BigDecimal.ZERO));
        assertThrows(CalculatorException.class, () -> calc.divide(new BigDecimal("0.000000")));
        assertThrows(CalculatorException.class, () -> calc.add(null));
        assertThrows(CalculatorException.class, () -> calc.apply(null, BigDecimal.ONE));
        assertThrows(CalculatorException.class, () -> new Calculator(null));
        assertThrows(CalculatorException.class, () -> new Calculator(BigDecimal.ZERO, 5, 10, RoundingMode.HALF_UP));
        assertThrows(CalculatorException.class, () -> new Calculator(BigDecimal.ZERO, 6, 4, RoundingMode.HALF_UP));
        assertThrows(CalculatorException.class, () -> new Calculator(BigDecimal.ZERO, 6, 10, null));
    }

    @Test
    @DisplayName("CommandHistory reports sizes accurately and ignores null commands")
    void shouldTrackCommandHistorySizes() {
        CommandHistory history = new CommandHistory();
        history.record(null);
        assertEquals(0, history.undoSize());
        assertEquals(0, history.redoSize());

        CalculationCommand cmd = new CalculationCommand(BigDecimal.ZERO, BigDecimal.TEN, "ADD 10");
        assertEquals("ADD 10", cmd.getDescription());
        history.record(cmd);
        assertEquals(1, history.undoSize());
        assertEquals(0, history.redoSize());

        assertTrue(history.undo().isPresent());
        assertEquals(0, history.undoSize());
        assertEquals(1, history.redoSize());
    }
}
