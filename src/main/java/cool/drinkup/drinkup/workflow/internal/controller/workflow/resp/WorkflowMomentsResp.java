package cool.drinkup.drinkup.workflow.internal.controller.workflow.resp;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;

@Data
@Schema(description = "开喝时刻·场景总结响应")
public class WorkflowMomentsResp {

    @Schema(description = "提炼出的开喝场景列表")
    private List<Scene> scenes = new ArrayList<>();

    @Data
    @Schema(description = "单个开喝场景")
    public static class Scene {

        @Schema(description = "中文场景短语", example = "在家独饮")
        private String label;

        @Schema(description = "英文小标", example = "SOLO NIGHTS")
        private String en;

        @Schema(description = "大致次数")
        private int count;

        @Schema(description = "氛围/心情", example = "放松")
        private String vibe;
    }
}
