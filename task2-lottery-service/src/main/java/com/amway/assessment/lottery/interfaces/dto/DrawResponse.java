package com.amway.assessment.lottery.interfaces.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record DrawResponse(
        @Schema(description = "活動 ID")
        Long activityId,
        @Schema(description = "本次抽獎結果明細")
        List<DrawResultItem> results,
        @Schema(description = "使用者於本活動剩餘可抽次數")
        Integer remainingDraws,
        @Schema(description = "是否為冪等重放回傳之既有結果")
        Boolean idempotentReplay
) {
}
