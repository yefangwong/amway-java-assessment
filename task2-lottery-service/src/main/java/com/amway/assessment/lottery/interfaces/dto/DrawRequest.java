package com.amway.assessment.lottery.interfaces.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record DrawRequest(
        @Schema(description = "本次連續抽獎次數（1 表示單次抽獎，2~10 表示多次連抽）", example = "1", minimum = "1", maximum = "10")
        @NotNull(message = "drawCount is required")
        @Min(value = 1, message = "drawCount must be at least 1")
        @Max(value = 10, message = "drawCount must not exceed 10 per request")
        Integer drawCount
) {
}
