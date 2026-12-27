package com.amway.assessment.lottery.interfaces.rest;

import com.amway.assessment.lottery.application.command.DrawLotteryCommandService;
import com.amway.assessment.lottery.application.query.LotteryQueryService;
import com.amway.assessment.lottery.infrastructure.security.AuthenticatedUser;
import com.amway.assessment.lottery.interfaces.dto.ActivityDetailResponse;
import com.amway.assessment.lottery.interfaces.dto.DrawRequest;
import com.amway.assessment.lottery.interfaces.dto.DrawResponse;
import com.amway.assessment.lottery.interfaces.dto.PagedDrawRecordsResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/activities")
@Tag(name = "Lottery (User)", description = "前台抽獎活動查詢、單次/連抽執行與個人紀錄查詢（防 IDOR）")
public class LotteryController {

    private final DrawLotteryCommandService drawCommandService;
    private final LotteryQueryService queryService;

    public LotteryController(DrawLotteryCommandService drawCommandService,
                             LotteryQueryService queryService) {
        this.drawCommandService = drawCommandService;
        this.queryService = queryService;
    }

    @GetMapping
    @Operation(summary = "查詢抽獎活動清單", description = "依狀態查詢活動與獎池配置（預設 ACTIVE）")
    public ResponseEntity<List<ActivityDetailResponse>> listActivities(
            @Parameter(description = "活動狀態篩選 (ACTIVE / INACTIVE)")
            @RequestParam(name = "status", required = false, defaultValue = "ACTIVE") String status,
            @AuthenticationPrincipal AuthenticatedUser currentUser) {
        return ResponseEntity.ok(queryService.listActivities(status, currentUser.userId()));
    }

    @GetMapping("/{activityId}")
    @Operation(summary = "查詢單一活動轉盤詳情", description = "一次取得獎品清單、自動計算之銘謝惠顧比例與本人剩餘可抽次數")
    public ResponseEntity<ActivityDetailResponse> getActivityDetail(
            @PathVariable("activityId") Long activityId,
            @AuthenticationPrincipal AuthenticatedUser currentUser) {
        return ResponseEntity.ok(queryService.getActivityDetail(activityId, currentUser.userId()));
    }

    @PostMapping("/{activityId}/draw")
    @Operation(summary = "執行單次或多次連續抽獎", description = "支援 Idempotency-Key Header 防止連點重放，高併發下保證零超抽與零超次")
    public ResponseEntity<DrawResponse> draw(
            @PathVariable("activityId") Long activityId,
            @Parameter(description = "可選之冪等鍵（防止網路重試或連點重複抽獎）")
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody DrawRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser) {
        DrawResponse response = drawCommandService.execute(
                currentUser.userId(), activityId, request.drawCount(), idempotencyKey);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{activityId}/my-records")
    @Operation(summary = "查詢本人中獎紀錄", description = "userId 強制自 JWT Token 取得（OWASP A01 防 IDOR 越權查詢）")
    public ResponseEntity<PagedDrawRecordsResponse> getMyRecords(
            @PathVariable("activityId") Long activityId,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size,
            @AuthenticationPrincipal AuthenticatedUser currentUser) {
        return ResponseEntity.ok(queryService.getMyDrawRecords(activityId, currentUser.userId(), page, size));
    }
}
