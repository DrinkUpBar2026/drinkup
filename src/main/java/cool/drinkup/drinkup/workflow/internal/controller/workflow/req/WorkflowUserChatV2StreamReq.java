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
}
