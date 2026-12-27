package com.amway.assessment.lottery.interfaces.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

public record ActivityDetailResponse(
        @Schema(description = "活動 ID")
        Long id,
        @Schema(description = "活動名稱")
        String name,
        @Schema(description = "狀態 (ACTIVE/INACTIVE)")
        String status,
        @Schema(description = "每人最多可抽次數")
        Integer maxDrawsPerUser,
        @Schema(description = "登入者目前剩餘可抽次數")
        Integer remainingDraws,
        @Schema(description = "開始時間")
        Instant startTime,
        @Schema(description = "結束時間")
        Instant endTime,
        @Schema(description = "獎品清單")
        List<PrizeView> prizes,
        @Schema(description = "銘謝惠顧機率（萬分比基點，自動補齊至 10000）")
        Integer noPrizeProbabilityBps
) {
}
