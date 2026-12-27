package com.amway.assessment.lottery.interfaces.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record PrizeView(
        @Schema(description = "獎品 ID")
        Long id,
        @Schema(description = "獎品名稱")
        String name,
        @Schema(description = "總庫存")
        Integer totalStock,
        @Schema(description = "剩餘庫存")
        Integer remainingStock,
        @Schema(description = "中獎機率（萬分比基點）")
        Integer probabilityBps
) {
}
