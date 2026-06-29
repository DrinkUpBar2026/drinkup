package cool.drinkup.drinkup.wine.internal.controller;

import cool.drinkup.drinkup.shared.spi.CommonResp;
import cool.drinkup.drinkup.wine.internal.controller.req.AdminWineRequest;
import cool.drinkup.drinkup.wine.internal.controller.resp.AdminWineVo;
import cool.drinkup.drinkup.wine.internal.controller.resp.WorkflowWineVo;
import cool.drinkup.drinkup.wine.internal.model.Wine;
import cool.drinkup.drinkup.wine.internal.service.AdminAiDraftService;
import cool.drinkup.drinkup.wine.internal.service.AdminWineService;
import cool.drinkup.drinkup.wine.internal.service.WineService;
import java.util.Map;
import org.springframework.util.StringUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/wines")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "管理后台-饮品管理", description = "管理员持续上新:饮品的增删改查与分类挂载")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasRole('ADMIN')")
public class AdminWineController {

    private final AdminWineService adminWineService;
    private final AdminAiDraftService adminAiDraftService;
    private final WineService wineService;

    @GetMapping
    @Operation(summary = "饮品列表", description = "按名称模糊搜索,分页,默认最新在前")
    public ResponseEntity<CommonResp<Page<WorkflowWineVo>>> list(
            @Parameter(description = "名称关键词") @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        PageRequest pageRequest = PageRequest.of(page, size, Sort.by("id").descending());
        Page<Wine> wines = adminWineService.listWines(keyword, pageRequest);
        Page<WorkflowWineVo> vos = wines.map(wineService::toWineVo);
        return ResponseEntity.ok(CommonResp.success(vos));
    }

    @GetMapping("/{id}")
    @Operation(summary = "饮品详情", description = "供编辑回填:图片字段返回原始 key + 预览 URL,不走缓存")
    public ResponseEntity<CommonResp<AdminWineVo>> detail(@PathVariable Long id) {
        Wine wine = adminWineService.getById(id);
        if (wine == null) {
            return ResponseEntity.notFound().build();
        }
        WorkflowWineVo base = wineService.toWineVo(wine); // 图片字段此时是完整 URL
        AdminWineVo vo = new AdminWineVo();
        BeanUtils.copyProperties(base, vo);
        // 预览用 URL
        vo.setImageUrl(base.getImage());
        vo.setCardImageUrl(base.getCardImage());
        vo.setProcessedImageUrl(base.getProcessedImage());
        // 表单回传用原始 key(避免被二次拼接成坏 URL)
        vo.setImage(wine.getImage());
        vo.setCardImage(wine.getCardImage());
        vo.setProcessedImage(wine.getProcessedImage());
        return ResponseEntity.ok(CommonResp.success(vo));
    }

    @PostMapping("/ai-draft")
    @Operation(summary = "AI 起草", description = "输入酒名/酒谱,返回符合表单结构的 JSON 字符串,前端解析后填表")
    public ResponseEntity<CommonResp<String>> aiDraft(@RequestBody Map<String, String> body) {
        String text = body.get("text");
        if (!StringUtils.hasText(text)) {
            return ResponseEntity.ok(CommonResp.error("请输入酒名或酒谱"));
        }
        try {
            return ResponseEntity.ok(CommonResp.success(adminAiDraftService.draft(text.trim())));
        } catch (Exception e) {
            log.error("AI draft failed", e);
            return ResponseEntity.ok(CommonResp.error("AI 生成失败:" + e.getMessage()));
        }
    }

    @PostMapping
    @Operation(summary = "新建饮品", description = "写库 + 挂分类 + 同步向量库")
    public ResponseEntity<CommonResp<WorkflowWineVo>> create(@Valid @RequestBody AdminWineRequest request) {
        try {
            Wine wine = adminWineService.createWine(request);
            return ResponseEntity.ok(CommonResp.success(wineService.toWineVo(wine)));
        } catch (RuntimeException e) {
            log.error("Create wine failed", e);
            return ResponseEntity.ok(CommonResp.error(e.getMessage()));
        }
    }

    @PutMapping("/{id}")
    @Operation(summary = "编辑饮品", description = "更新字段 + 重挂分类 + 重新同步向量库")
    public ResponseEntity<CommonResp<WorkflowWineVo>> update(
            @PathVariable Long id, @Valid @RequestBody AdminWineRequest request) {
        try {
            Wine wine = adminWineService.updateWine(id, request);
            return ResponseEntity.ok(CommonResp.success(wineService.toWineVo(wine)));
        } catch (RuntimeException e) {
            log.error("Update wine {} failed", id, e);
            return ResponseEntity.ok(CommonResp.error(e.getMessage()));
        }
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除饮品", description = "删饮品 + 清分类映射 + 清向量库")
    public ResponseEntity<CommonResp<Void>> delete(@PathVariable Long id) {
        try {
            adminWineService.deleteWine(id);
            return ResponseEntity.ok(CommonResp.success(null));
        } catch (RuntimeException e) {
            log.error("Delete wine {} failed", id, e);
            return ResponseEntity.ok(CommonResp.error(e.getMessage()));
        }
    }
}
