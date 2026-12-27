package com.amway.assessment.lottery.interfaces.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record PagedDrawRecordsResponse(
        @Schema(description = "紀錄清單")
        List<DrawRecordResponse> content,
        @Schema(description = "目前頁碼 (0-based)")
        Integer page,
        @Schema(description = "每頁筆數")
        Integer size,
        @Schema(description = "總筆數")
        Long totalElements,
        @Schema(description = "總頁數")
        Integer totalPages
) {
}
