package com.amway.assessment.lottery.interfaces.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.List;

public record CreateActivityRequest(
        @Schema(description = "活動名稱", example = "春季會員轉盤活動")
        @NotBlank(message = "name is required")
        String name,

        @Schema(description = "每人最多可抽次數", example = "5", minimum = "1")
        @NotNull(message = "maxDrawsPerUser is required")
        @Min(value = 1, message = "maxDrawsPerUser must be >= 1")
        Integer maxDrawsPerUser,

        @Schema(description = "活動開始時間 (ISO-8601 UTC)")
        @NotNull(message = "startTime is required")
        Instant startTime,

        @Schema(description = "活動結束時間 (ISO-8601 UTC)")
        @NotNull(message = "endTime is required")
        Instant endTime,

        @Schema(description = "獎品清單（總機率不可超過 10000 bps，剩餘自動為銘謝惠顧）")
        @NotEmpty(message = "prizes must not be empty")
        @Valid
        List<PrizeConfigItem> prizes
) {
}
