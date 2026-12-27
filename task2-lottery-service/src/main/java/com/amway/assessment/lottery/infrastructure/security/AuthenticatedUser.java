package com.amway.assessment.lottery.infrastructure.security;

public record AuthenticatedUser(Long userId, String username, String role) {
}

