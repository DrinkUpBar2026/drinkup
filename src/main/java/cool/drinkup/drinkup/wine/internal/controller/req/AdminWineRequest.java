package cool.drinkup.drinkup.wine.internal.controller.req;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import lombok.Data;

/**
 * 管理后台「新建 / 编辑饮品」的请求体。
 * 新建与编辑共用同一份结构;列表型字段(配料、风味标签等)以数组形式传入,
 * 由 service 序列化为数据库里的 JSON 列。
 */
@Data
@Schema(description = "管理后台饮品新建/编辑请求")
public class AdminWineRequest {

    @NotBlank(message = "饮品名称不能为空")
    @Schema(description = "中文名", example = "金汤力")
    private String name;

    @Schema(description = "英文名", example = "Gin & Tonic")
    private String nameEn;

    @Schema(description = "饮品描述")
    private String description;

    @Schema(description = "主基酒(文本)", example = "金酒")
    private String baseIngredient;

    @Schema(description = "配料清单")
    private List<Ingredient> ingredients;

    @Schema(description = "配料总览")
    private String ingredientOverview;

    @Schema(description = "含酒精配料总览")
    private String ingredientAlcoholOverview;

    @Schema(description = "做法")
    private String method;

    @Schema(description = "装饰物")
    private String garnish;

    @Schema(description = "杯具")
    private String glassware;

    @Schema(description = "风味描述")
    private String flavor;

    @Schema(description = "调酒手法描述")
    private String mixology;

    @Schema(description = "制作时长")
    private String preparationTime;

    @Schema(description = "酒精度")
    private String alcoholContent;

    @Schema(description = "卡路里")
    private String calories;

    @Schema(description = "起源")
    private String invented;

    @Schema(description = "主基酒标签", example = "gin")
    private String tagMainBaseSpirit;

    @Schema(description = "基酒标签(多选)")
    private List<String> tagBaseSpirit;

    @Schema(description = "杯具标签")
    private String tagGlass;

    @Schema(description = "调酒手法标签")
    private String tagMixology;

    @Schema(description = "鸡尾酒类型标签")
    private String tagCocktailType;

    @Schema(description = "风味标签(多选)")
    private List<String> tagFlavor;

    @Schema(description = "复杂度标签")
    private String tagComplexity;

    @Schema(description = "ABV 标签")
    private String tagAbv;

    @Schema(description = "IBA 标签")
    private String tagIba;

    @Schema(description = "其它标签(多选)")
    private List<String> tagsOthers;

    @Schema(description = "主要味道")
    private String primaryTaste;

    @Schema(description = "香气特征")
    private String aromaProfile;

    @Schema(description = "口感")
    private String mouthfeel;

    @Schema(description = "原图地址/key")
    private String image;

    @Schema(description = "卡片图地址/key")
    private String cardImage;

    @Schema(description = "处理后图地址/key")
    private String processedImage;

    @Schema(description = "卡片样式枚举名,如 CLASSIC_1;留空则随机")
    private String cardStyle;

    @Schema(description = "要挂载的分类 ID 列表(已存在的分类)")
    private List<Long> categoryIds;

    /**
     * 配料项。JSON 键采用下划线风格,与库内既有数据及读取侧(WorkflowWineVo.Ingredient)保持一致。
     */
    @Data
    @Schema(description = "配料项")
    public static class Ingredient {
        @JsonProperty("ingredient_name")
        private String ingredientName;

        @JsonProperty("ingredient_name_en")
        private String ingredientNameEn;

        @JsonProperty("ingredient_icon_type")
        private String ingredientIconType;

        private String ml;
        private String oz;
        private String cl;
    }
}
