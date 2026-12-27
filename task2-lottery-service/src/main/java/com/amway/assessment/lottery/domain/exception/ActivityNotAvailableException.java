package com.amway.assessment.lottery.domain.exception;

public class ActivityNotAvailableException extends LotteryDomainException {

    public ActivityNotAvailableException(String message) {
        super("ACTIVITY_NOT_AVAILABLE", message);
    }
}
