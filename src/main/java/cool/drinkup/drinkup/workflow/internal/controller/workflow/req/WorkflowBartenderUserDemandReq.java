package cool.drinkup.drinkup.workflow.internal.controller.workflow.req;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

/**
 * Public bartender chat request with only user demand and user id.
 */
@Data
public class WorkflowBartenderUserDemandReq {
    @JsonAlias("client_trace_id")
    private String clientTraceId;

    private String userDemand;

    @JsonProperty("user_id")
    private Long userId;

    /** Target drink-card language propagated by the Agent: zh/en/ja/ko. */
    private String language;
}
