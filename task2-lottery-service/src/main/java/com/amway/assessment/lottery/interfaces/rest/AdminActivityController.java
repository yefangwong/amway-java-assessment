package com.amway.assessment.lottery.interfaces.rest;

import com.amway.assessment.lottery.application.command.ManageActivityCommandService;
import com.amway.assessment.lottery.interfaces.dto.ActivityDetailResponse;
import com.amway.assessment.lottery.interfaces.dto.CreateActivityRequest;
import com.amway.assessment.lottery.interfaces.dto.UpdatePrizesRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@RestController
@RequestMapping("/api/v1/admin/activities")
@Tag(name = "Lottery Admin (ROLE_ADMIN)", description = "後台動態建立活動與調整獎品庫存／中獎機率")
public class AdminActivityController {

    private final ManageActivityCommandService manageActivityCommandService;

    public AdminActivityController(ManageActivityCommandService manageActivityCommandService) {
        this.manageActivityCommandService = manageActivityCommandService;
    }

    @PostMapping
    @Operation(summary = "建立新抽獎活動", description = "須具備 ADMIN 權限；所有獎品機率總和須 <= 10000 bps，差額自動為銘謝惠顧")
    public ResponseEntity<ActivityDetailResponse> createActivity(@Valid @RequestBody CreateActivityRequest request) {
        ActivityDetailResponse created = manageActivityCommandService.createActivity(request);
        return ResponseEntity.created(URI.create("/api/v1/activities/" + created.id())).body(created);
    }

    @PutMapping("/{activityId}/prizes")
    @Operation(summary = "動態修改活動獎品與機率", description = "須具備 ADMIN 權限；即時更新獎品名稱、庫存與中獎機率（總和 <= 100%）")
    public ResponseEntity<ActivityDetailResponse> updatePrizes(
            @PathVariable("activityId") Long activityId,
            @Valid @RequestBody UpdatePrizesRequest request) {
        return ResponseEntity.ok(manageActivityCommandService.updatePrizes(activityId, request));
    }
}
