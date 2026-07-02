package cool.drinkup.drinkup.stats.internal.controller;

import cool.drinkup.drinkup.shared.spi.CommonResp;
import cool.drinkup.drinkup.stats.internal.controller.resp.StatsOverviewVo;
import cool.drinkup.drinkup.stats.internal.service.StatsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/stats")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "管理后台-数据看板", description = "活跃/生成酒单/小票/酒柜/查看排行等基础运营数据")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasRole('ADMIN')")
public class AdminStatsController {

    private final StatsService statsService;

    @Operation(summary = "数据看板总览", description = "关键数字卡片 + 趋势曲线 + 最受欢迎酒单排行")
    @GetMapping("/overview")
    public ResponseEntity<CommonResp<StatsOverviewVo>> overview(
            @RequestParam(name = "days", defaultValue = "30") int days) {
        return ResponseEntity.ok(CommonResp.success(statsService.overview(days)));
    }
}
