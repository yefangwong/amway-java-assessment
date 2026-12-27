package com.amway.assessment.lottery.domain.exception;

public class ResourceNotFoundException extends LotteryDomainException {

    public ResourceNotFoundException(String message) {
        super("RESOURCE_NOT_FOUND", message);
    }
}
