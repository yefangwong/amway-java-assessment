package com.amway.assessment.lottery.interfaces.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

public record DrawRecordResponse(
        @Schema(description = "抽獎紀錄 ID")
        Long id,
        @Schema(description = "活動 ID")
        Long activityId,
        @Schema(description = "獎品 ID（銘謝惠顧為 null）", nullable = true)
        Long prizeId,
        @Schema(description = "獎品名稱")
        String prizeName,
        @Schema(description = "是否中獎")
        Boolean win,
        @Schema(description = "抽獎時間")
        Instant drawnAt
) {
}
