package com.amway.assessment.lottery.interfaces.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record LoginResponse(
        @Schema(description = "JWT Bearer Token")
        String accessToken,
        @Schema(description = "Token 類型", example = "Bearer")
        String tokenType,
        @Schema(description = "有效毫秒數", example = "3600000")
        Long expiresInMs,
        @Schema(description = "角色權限", example = "USER")
        String role
) {
}
