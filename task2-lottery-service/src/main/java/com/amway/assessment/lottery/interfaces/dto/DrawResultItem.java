package com.amway.assessment.lottery.interfaces.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record DrawResultItem(
        @Schema(description = "中獎獎品 ID（銘謝惠顧時為 null）", nullable = true)
        Long prizeId,
        @Schema(description = "獎品名稱或銘謝惠顧", example = "三獎：購物折價券 NT$200")
        String prizeName,
        @Schema(description = "是否中獎", example = "true")
        Boolean win
) {
}
