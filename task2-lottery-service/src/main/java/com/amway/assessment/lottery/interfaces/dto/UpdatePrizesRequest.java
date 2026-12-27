package com.amway.assessment.lottery.interfaces.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public record UpdatePrizesRequest(
        @Schema(description = "更新後之完整獎品配置清單（總機率不可超過 10000 bps）")
        @NotEmpty(message = "prizes must not be empty")
        @Valid
        List<PrizeConfigItem> prizes
) {
}
