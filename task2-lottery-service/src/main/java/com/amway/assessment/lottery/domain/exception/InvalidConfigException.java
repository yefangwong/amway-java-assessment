package com.amway.assessment.lottery.domain.exception;

public class InvalidConfigException extends LotteryDomainException {

    public InvalidConfigException(String message) {
        super("INVALID_CONFIG", message);
    }
}
