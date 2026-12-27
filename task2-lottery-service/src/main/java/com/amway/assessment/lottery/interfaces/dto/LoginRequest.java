package com.amway.assessment.lottery.interfaces.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @Schema(description = "帳號名稱", example = "user1")
        @NotBlank(message = "username is required")
        String username,

        @Schema(description = "密碼", example = "user123")
        @NotBlank(message = "password is required")
        String password
) {
}
