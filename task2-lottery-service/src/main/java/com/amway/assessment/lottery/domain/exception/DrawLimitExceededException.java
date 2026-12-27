package com.amway.assessment.lottery.domain.exception;

public class DrawLimitExceededException extends LotteryDomainException {

    public DrawLimitExceededException(String message) {
        super("DRAW_LIMIT_EXCEEDED", message);
    }
}
