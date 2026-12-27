package com.amway.assessment.lottery.domain.exception;

public abstract class LotteryDomainException extends RuntimeException {

    private final String errorCode;

    protected LotteryDomainException(String errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public String getErrorCode() {
        return errorCode;
    }
}
