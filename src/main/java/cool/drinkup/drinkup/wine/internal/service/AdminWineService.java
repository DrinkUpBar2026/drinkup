package cool.drinkup.drinkup.wine.internal.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import cool.drinkup.drinkup.shared.enums.CardStyleEnum;
import cool.drinkup.drinkup.wine.internal.controller.req.AdminWineRequest;
import cool.drinkup.drinkup.wine.internal.model.Wine;
import cool.drinkup.drinkup.wine.internal.model.WineCategoryMapping;
import cool.drinkup.drinkup.wine.internal.rag.DataLoaderService;
import cool.drinkup.drinkup.wine.internal.repository.WineCategoryMappingRepository;
import cool.drinkup.drinkup.wine.internal.repository.WineRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Caching;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;
import org.springframework.stereotype.Service;

/**
 * 管理后台:饮品的增删改查 + 分类挂载 + 发布同步(向量库)。
 * 仅供 ADMIN 在后台「持续上新」使用,与 C 端读取链路解耦。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminWineService {

    private final WineRepository wineRepository;
    private final WineCategoryMappingRepository mappingRepository;
    private final DataLoaderService dataLoaderService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /** 后台列表:按名称模糊搜索,默认 id 倒序(最新在前)。 */
    public Page<Wine> listWines(String keyword, Pageable pageable) {
        String kw = StringUtils.hasText(keyword) ? keyword.trim() : null;
        return wineRepository.searchByKeyword(kw, pageable);
    }

    /** 取单条(不走缓存,保证编辑时拿到最新)。 */
    public Wine getById(Long id) {
        return wineRepository.findById(id).orElse(null);
    }

    /** 新建并发布:写库 → 挂分类 → 同步向量库。 */
    @Transactional
    @CacheEvict(value = "wine:categories", allEntries = true, cacheManager = "categoryCacheManager")
    public Wine createWine(AdminWineRequest req) {
        Wine wine = new Wine();
        applyRequest(wine, req);
        wine = wineRepository.save(wine);

        Long wineId = Long.valueOf(wine.getId());
        replaceMappings(wineId, req.getCategoryIds());
        syncVectorStore(wineId);
        log.info("Admin created wine id={}, name={}", wineId, wine.getName());
        return wine;
    }

    /** 编辑:更新字段 → 重挂分类 → 重新同步向量库。 */
    @Transactional
    @Caching(
            evict = {
                @CacheEvict(value = "wine", key = "#id", cacheManager = "cacheManager"),
                @CacheEvict(value = "wine:categories", allEntries = true, cacheManager = "categoryCacheManager")
            })
    public Wine updateWine(Long id, AdminWineRequest req) {
        Wine wine = wineRepository.findById(id).orElseThrow(() -> new RuntimeException("饮品不存在,ID: " + id));
        applyRequest(wine, req);
        wine = wineRepository.save(wine);

        replaceMappings(id, req.getCategoryIds());
        syncVectorStore(id);
        log.info("Admin updated wine id={}, name={}", id, wine.getName());
        return wine;
    }

    /** 删除:清分类映射 → 清向量库 → 删饮品。 */
    @Transactional
    @Caching(
            evict = {
                @CacheEvict(value = "wine", key = "#id", cacheManager = "cacheManager"),
                @CacheEvict(value = "wine:categories", allEntries = true, cacheManager = "categoryCacheManager")
            })
    public void deleteWine(Long id) {
        if (!wineRepository.existsById(id)) {
            throw new RuntimeException("饮品不存在,ID: " + id);
        }
        List<WineCategoryMapping> existing = mappingRepository.findByWineId(id);
        if (!existing.isEmpty()) {
            mappingRepository.deleteAll(existing);
        }
        try {
            dataLoaderService.clearDataByWineId(id);
        } catch (Exception e) {
            log.warn("Clear vector store for wine {} failed (ignored): {}", id, e.getMessage());
        }
        wineRepository.deleteById(id);
        log.info("Admin deleted wine id={}", id);
    }

    /** 把请求字段写入实体(列表型字段序列化为 JSON 字符串)。 */
    private void applyRequest(Wine wine, AdminWineRequest req) {
        wine.setName(req.getName());
        wine.setNameEn(req.getNameEn());
        wine.setDescription(req.getDescription());
        wine.setBaseIngredient(req.getBaseIngredient());
        wine.setIngredients(toJson(req.getIngredients()));
        wine.setIngredientOverview(req.getIngredientOverview());
        wine.setIngredientAlcoholOverview(req.getIngredientAlcoholOverview());
        wine.setMethod(req.getMethod());
        wine.setGarnish(req.getGarnish());
        wine.setGlassware(req.getGlassware());
        wine.setFlavor(req.getFlavor());
        wine.setMixology(req.getMixology());
        wine.setPreparationTime(req.getPreparationTime());
        wine.setAlcoholContent(req.getAlcoholContent());
        wine.setCalories(req.getCalories());
        wine.setInvented(req.getInvented());
        wine.setTagMainBaseSpirit(req.getTagMainBaseSpirit());
        wine.setTagBaseSpirit(toJson(req.getTagBaseSpirit()));
        wine.setTagGlass(req.getTagGlass());
        wine.setTagMixology(req.getTagMixology());
        wine.setTagCocktailType(req.getTagCocktailType());
        wine.setTagFlavor(toJson(req.getTagFlavor()));
        wine.setTagComplexity(req.getTagComplexity());
        wine.setTagAbv(req.getTagAbv());
        wine.setTagIba(req.getTagIba());
        wine.setTagsOthers(toJson(req.getTagsOthers()));
        wine.setPrimaryTaste(req.getPrimaryTaste());
        wine.setAromaProfile(req.getAromaProfile());
        wine.setMouthfeel(req.getMouthfeel());
        wine.setImage(req.getImage());
        wine.setCardImage(req.getCardImage());
        wine.setProcessedImage(req.getProcessedImage());
        wine.setCardStyle(resolveCardStyle(req.getCardStyle()));
    }

    private CardStyleEnum resolveCardStyle(String cardStyle) {
        if (!StringUtils.hasText(cardStyle)) {
            return CardStyleEnum.getRandomCardStyle();
        }
        try {
            return CardStyleEnum.valueOf(cardStyle.trim());
        } catch (IllegalArgumentException e) {
            log.warn("Unknown cardStyle '{}', fallback to random", cardStyle);
            return CardStyleEnum.getRandomCardStyle();
        }
    }

    /** 先删后插,把饮品重新挂到给定分类上。 */
    private void replaceMappings(Long wineId, List<Long> categoryIds) {
        List<WineCategoryMapping> existing = mappingRepository.findByWineId(wineId);
        if (!existing.isEmpty()) {
            mappingRepository.deleteAll(existing);
        }
        if (CollectionUtils.isEmpty(categoryIds)) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        List<WineCategoryMapping> toSave = new ArrayList<>();
        for (Long categoryId : categoryIds) {
            if (categoryId == null) {
                continue;
            }
            WineCategoryMapping mapping = new WineCategoryMapping();
            mapping.setWineId(wineId);
            mapping.setCategoryId(categoryId);
            mapping.setWeight(BigDecimal.ONE);
            mapping.setCreatedAt(now);
            mapping.setUpdatedAt(now);
            toSave.add(mapping);
        }
        mappingRepository.saveAll(toSave);
    }

    /** 把饮品写入向量库,让 AI 聊天能检索到。失败不阻断主流程(本地 Milvus 可能没开)。 */
    private void syncVectorStore(Long wineId) {
        try {
            dataLoaderService.addData(wineId);
        } catch (Exception e) {
            log.warn("Sync vector store for wine {} failed (ignored): {}", wineId, e.getMessage());
        }
    }

    private String toJson(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            log.warn("Serialize to JSON failed: {}", e.getMessage());
            return null;
        }
    }
}
