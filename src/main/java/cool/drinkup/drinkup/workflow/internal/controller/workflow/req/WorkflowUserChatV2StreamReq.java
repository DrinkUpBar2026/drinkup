package cool.drinkup.drinkup.workflow.internal.controller.workflow.req;

import com.fasterxml.jackson.annotation.JsonAlias;
import cool.drinkup.drinkup.workflow.internal.controller.workflow.req.info.Attachment;
import lombok.Data;

@Data
public class WorkflowUserChatV2StreamReq {
    @JsonAlias("client_trace_id")
    private String clientTraceId;

    private String conversationId;
    private String userMessage;
    private Attachment attachment = new Attachment();

    // 客户端回灌的历史对话（后端 24h 上下文过期时用来重建上下文），透传给 Python Agent。
    // 每项形如 {"role": "user"|"assistant", "content": "..."}。
    private java.util.List<java.util.Map<String, String>> history;
}
