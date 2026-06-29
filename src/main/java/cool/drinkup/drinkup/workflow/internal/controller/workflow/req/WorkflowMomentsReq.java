package cool.drinkup.drinkup.workflow.internal.controller.workflow.req;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.Map;
import lombok.Data;

@Data
@Schema(description = "开喝时刻·场景总结请求")
public class WorkflowMomentsReq {

    @Schema(description = "客户端压缩后的近期聊天，每项 {role, content}")
    private List<Map<String, String>> history;

    @Schema(description = "展示口径标签，如「本月」", example = "本月")
    private String periodLabel;
}
