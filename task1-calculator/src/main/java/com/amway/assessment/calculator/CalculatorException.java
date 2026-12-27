package com.amway.assessment.calculator;

/**
 * Domain exception for invalid calculator operations or arguments.
 */
public class CalculatorException extends RuntimeException {

    public CalculatorException(String message) {
        super(message);
    }
}
