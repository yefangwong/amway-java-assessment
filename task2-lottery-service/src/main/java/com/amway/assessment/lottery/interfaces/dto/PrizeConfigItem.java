package com.amway.assessment.lottery.interfaces.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record PrizeConfigItem(
        @Schema(description = "獎品名稱", example = "頭獎：空氣清淨機")
        @NotBlank(message = "prize name is required")
        String name,

        @Schema(description = "獎品庫存數量", example = "10", minimum = "0")
        @NotNull(message = "stock is required")
        @Min(value = 0, message = "stock must be >= 0")
        Integer stock,

        @Schema(description = "中獎機率（萬分比基點 0..10000，例如 500 = 5.00%）", example = "500", minimum = "0", maximum = "10000")
        @NotNull(message = "probabilityBps is required")
        @Min(value = 0, message = "probabilityBps must be >= 0")
        @Max(value = 10000, message = "probabilityBps must be <= 10000")
        Integer probabilityBps
) {
}
