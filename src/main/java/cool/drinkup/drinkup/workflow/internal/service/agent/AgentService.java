package cool.drinkup.drinkup.workflow.internal.service.agent;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import cool.drinkup.drinkup.workflow.internal.controller.workflow.resp.WorkflowMomentsResp;
import cool.drinkup.drinkup.workflow.internal.controller.workflow.resp.WorkflowUserChatV2StreamResp;
import cool.drinkup.drinkup.workflow.internal.service.agent.dto.AgentStreamRequest;
import cool.drinkup.drinkup.workflow.internal.service.agent.dto.AgentStreamResponse;
import jakarta.annotation.PostConstruct;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import reactor.core.publisher.Flux;
import reactor.core.scheduler.Schedulers;

@Slf4j
@Service
public class AgentService {

    @Autowired
    private ObjectMapper objectMapper;

    private RestClient restClient;

    @Value("${drinkup.agent.base-url:http://drinkup-agent}")
    private String agentBaseUrl;

    @Value("${drinkup.agent.connect-timeout:30000}")
    private int connectTimeout;

    @Value("${drinkup.agent.read-timeout:300000}")
    private int readTimeout;

    @PostConstruct
    public void init() {
        HttpClient jdk = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1) // 关键：强制 HTTP/1.1
                .build();

        RestClient client = RestClient.builder()
                .requestFactory(new JdkClientHttpRequestFactory(jdk))
                .baseUrl(agentBaseUrl)
                .build();
        this.restClient = client;
    }

    /**
     * 调用 Python Agent 流式接口 - 使用 HttpURLConnection 实现真正的 SSE 流式处理
     */
    public Flux<String> chatStream(AgentStreamRequest request) {
        log.info(
                "Calling Python Agent stream API - userId: {}, traceId: {}, conversationId: {}",
                request.getUserId(),
                request.getClientTraceId(),
                request.getConversationId());

        return Flux.create(sink -> {
                    HttpURLConnection connection = null;
                    try {
                        String requestJson = objectMapper.writeValueAsString(request);

                        // 使用 HttpURLConnection 实现 SSE 流式读取
                        URI uri = URI.create(agentBaseUrl + "/api/workflow/chat/v2/stream");
                        URL url = uri.toURL();
                        connection = (HttpURLConnection) url.openConnection();
                        connection.setRequestMethod("POST");
                        connection.setRequestProperty("Content-Type", "application/json");
                        connection.setRequestProperty("Accept", "text/event-stream");
                        connection.setDoOutput(true);
                        connection.setDoInput(true);
                        connection.setConnectTimeout(connectTimeout);
                        connection.setReadTimeout(readTimeout);

                        // 发送请求体 - 使用 try-with-resources 自动关闭输出流
                        try (var outputStream = connection.getOutputStream()) {
                            outputStream.write(requestJson.getBytes(StandardCharsets.UTF_8));
                            outputStream.flush();
                        }

                        // 检查响应码
                        int responseCode = connection.getResponseCode();
                        if (responseCode == HttpURLConnection.HTTP_OK) {
                            // 读取 SSE 流 - 使用 try-with-resources 自动管理资源
                            try (InputStream inputStream = connection.getInputStream();
                                    BufferedReader reader = new BufferedReader(
                                            new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {

                                StringBuilder eventBuffer = new StringBuilder();
                                String line;

                                while ((line = reader.readLine()) != null) {
                                    if (line.isEmpty()) {
                                        // 空行表示一个事件结束
                                        if (eventBuffer.length() > 0) {
                                            String eventData = eventBuffer.toString();
                                            log.debug("Received SSE event: {}", eventData);
                                            logAgentStreamEvent(request, eventData);
                                            sink.next(eventData);
                                            eventBuffer = new StringBuilder();
                                        }
                                    } else {
                                        // 累积事件数据
                                        eventBuffer.append(line).append("\n");
                                    }
                                }

                                // 处理最后可能的事件
                                if (eventBuffer.length() > 0) {
                                    String eventData = eventBuffer.toString();
                                    logAgentStreamEvent(request, eventData);
                                    sink.next(eventData);
                                }
                            }

                            sink.complete();

                        } else {
                            // 读取错误流以获取更多错误信息
                            String errorMessage = "";
                            try (InputStream errorStream = connection.getErrorStream()) {
                                if (errorStream != null) {
                                    try (BufferedReader errorReader = new BufferedReader(
                                            new InputStreamReader(errorStream, StandardCharsets.UTF_8))) {
                                        errorMessage = errorReader.lines().reduce("", (a, b) -> a + "\n" + b);
                                    }
                                }
                            } catch (Exception e) {
                                log.debug("Could not read error stream", e);
                            }

                            log.error(
                                    "Failed to connect to Python Agent, response code: {}," + " error: {}",
                                    responseCode,
                                    errorMessage);
                            sink.error(new RuntimeException(
                                    "Failed to connect to Python Agent: " + responseCode + ", error: " + errorMessage));
                        }

                    } catch (Exception e) {
                        log.error("Error calling Python Agent", e);
                        sink.error(e);
                    } finally {
                        // 确保连接被断开
                        if (connection != null) {
                            try {
                                connection.disconnect();
                            } catch (Exception e) {
                                log.debug("Error disconnecting connection", e);
                            }
                        }
                    }
                })
                .<String>cast(String.class)
                .subscribeOn(Schedulers.fromExecutor(Executors.newVirtualThreadPerTaskExecutor())); // 使用虚拟线程执行，提高并发性能
    }

    /**
     * 解析 Server-Sent Events 数据
     */
    public AgentStreamResponse parseSSEData(String rawData) {
        try {
            // 解析 SSE 格式: event: xxx\ndata: {...}
            String[] lines = rawData.split("\n");
            String event = null;
            String data = null;

            for (String line : lines) {
                if (line.startsWith("event: ")) {
                    event = line.substring(7).trim();
                } else if (line.startsWith("data: ")) {
                    data = line.substring(6).trim();
                }
            }

            if (event != null) {
                AgentStreamResponse response = new AgentStreamResponse();
                response.setEvent(event);

                // 对于没有data字段的事件（如纯event通知），也返回response
                if (data != null && !data.isEmpty() && !data.equals("null")) {
                    try {
                        // 尝试解析为JSON对象
                        com.fasterxml.jackson.databind.JsonNode jsonNode = objectMapper.readTree(data);
                        response.setData(jsonNode);
                    } catch (Exception jsonEx) {
                        // 如果不是JSON，就作为字符串保存
                        response.setData(data);
                    }
                } else {
                    // 对于streaming_content事件，可能data为单个字符
                    response.setData(data != null ? data : "");
                }

                return response;
            }

        } catch (Exception e) {
            log.error("Error parsing SSE data: {}", rawData, e);
        }

        return null;
    }

    private void logAgentStreamEvent(AgentStreamRequest request, String rawData) {
        AgentStreamResponse response = parseSSEData(rawData);
        if (response == null || response.getEvent() == null) {
            return;
        }

        String event = response.getEvent();
        if ("streaming_content".equals(event)) {
            return;
        }

        JsonNode data = toJsonNode(response.getData());
        String conversationId = firstText(data, "conversation_id", "conversationId");
        if (conversationId == null) {
            conversationId = request.getConversationId();
        }

        switch (event) {
            case "agent_thinking":
                log.info(
                        "AI_STREAM_IN traceId: {}, conversationId: {}, event: {}, tools: {}",
                        request.getClientTraceId(),
                        conversationId,
                        event,
                        summarizeToolCalls(data));
                break;
            case "tool_result":
                String result = textField(data, "result");
                log.info(
                        "AI_STREAM_IN traceId: {}, conversationId: {}, event: {}, tool: {}, resultLength: {}, resultPreview: {}",
                        request.getClientTraceId(),
                        conversationId,
                        event,
                        textField(data, "tool"),
                        result != null ? result.length() : 0,
                        preview(result));
                break;
            case "final_message":
                String content = textField(data, "content");
                log.info(
                        "AI_STREAM_IN traceId: {}, conversationId: {}, event: {}, contentLength: {}, preview: {}",
                        request.getClientTraceId(),
                        conversationId,
                        event,
                        content != null ? content.length() : 0,
                        preview(content));
                break;
            case "final_response":
                String finalContent = textField(data, "content");
                JsonNode usage = data != null ? data.get("usage") : null;
                log.info(
                        "AI_STREAM_IN traceId: {}, conversationId: {}, event: {}, contentLength: {}, usage: {}, preview: {}",
                        request.getClientTraceId(),
                        conversationId,
                        event,
                        finalContent != null ? finalContent.length() : 0,
                        usage != null ? usage.toString() : null,
                        preview(finalContent));
                break;
            case "error":
                log.warn(
                        "AI_STREAM_IN traceId: {}, conversationId: {}, event: {}, message: {}, error: {}",
                        request.getClientTraceId(),
                        conversationId,
                        event,
                        textField(data, "message"),
                        firstText(data, "error", "content"));
                break;
            default:
                log.info(
                        "AI_STREAM_IN traceId: {}, conversationId: {}, event: {}",
                        request.getClientTraceId(),
                        conversationId,
                        event);
                break;
        }
    }

    private JsonNode toJsonNode(Object data) {
        if (data instanceof JsonNode node) {
            return node;
        }
        return data == null ? null : objectMapper.valueToTree(data);
    }

    private String firstText(JsonNode data, String... fields) {
        if (data == null || !data.isObject()) {
            return null;
        }
        for (String field : fields) {
            String value = textField(data, field);
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    private String textField(JsonNode data, String field) {
        if (data == null || !data.has(field) || data.get(field).isNull()) {
            return null;
        }
        return data.get(field).asText();
    }

    private String summarizeToolCalls(JsonNode data) {
        if (data == null || !data.has("tool_calls") || !data.get("tool_calls").isArray()) {
            return null;
        }
        return java.util.stream.StreamSupport.stream(data.get("tool_calls").spliterator(), false)
                .map(toolCall -> textField(toolCall, "name"))
                .filter(name -> name != null && !name.isBlank())
                .collect(Collectors.joining(","));
    }

    private String preview(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.replaceAll("\\s+", " ").trim();
        if (normalized.length() <= 160) {
            return normalized;
        }
        return normalized.substring(0, 160) + "...";
    }

    /**
     * 将 Agent 响应转换为流式响应格式
     */
    public WorkflowUserChatV2StreamResp convertToStreamResponse(AgentStreamResponse agentResponse) {
        var builder = WorkflowUserChatV2StreamResp.builder()
                .event(agentResponse.getEvent())
                .conversationId(agentResponse.getConversationId());

        switch (agentResponse.getEvent()) {
            case "streaming_content":
                // 处理streaming_content事件，data可能是字符串或JSON对象
                Object data = agentResponse.getData();
                if (data instanceof String) {
                    // 如果data是字符串，直接作为content
                    builder.content((String) data);
                } else if (data != null) {
                    // 如果data是JSON对象，尝试提取content字段
                    var contentData = objectMapper.convertValue(data, com.fasterxml.jackson.databind.JsonNode.class);
                    if (contentData.has("content")) {
                        builder.content(contentData.get("content").asText());
                    } else {
                        // 如果没有content字段，将整个data作为字符串
                        builder.content(contentData.asText());
                    }
                }
                break;

            case "agent_thinking":
                var thinkingData = objectMapper.convertValue(
                        agentResponse.getData(), com.fasterxml.jackson.databind.JsonNode.class);
                if (thinkingData != null && thinkingData.has("tool_calls")) {
                    var toolCallsArray = thinkingData.get("tool_calls");
                    var toolCalls = new WorkflowUserChatV2StreamResp.ToolCall[toolCallsArray.size()];
                    for (int i = 0; i < toolCallsArray.size(); i++) {
                        var toolCall = toolCallsArray.get(i);
                        toolCalls[i] = WorkflowUserChatV2StreamResp.ToolCall.builder()
                                .name(
                                        toolCall.has("name")
                                                ? toolCall.get("name").asText()
                                                : null)
                                .args(
                                        toolCall.has("args")
                                                ? objectMapper.convertValue(toolCall.get("args"), Object.class)
                                                : null)
                                .build();
                    }
                    builder.toolCalls(toolCalls);
                }
                break;

            case "tool_result":
                var toolResultData = objectMapper.convertValue(
                        agentResponse.getData(), com.fasterxml.jackson.databind.JsonNode.class);
                if (toolResultData != null) {
                    builder.toolResult(WorkflowUserChatV2StreamResp.ToolResult.builder()
                            .tool(
                                    toolResultData.has("tool")
                                            ? toolResultData.get("tool").asText()
                                            : null)
                            .result(
                                    toolResultData.has("result")
                                            ? toolResultData.get("result").asText()
                                            : null)
                            .build());
                }
                break;

            case "final_response":
                var finalData = objectMapper.convertValue(
                        agentResponse.getData(), com.fasterxml.jackson.databind.JsonNode.class);
                if (finalData != null) {
                    var usageBuilder = WorkflowUserChatV2StreamResp.Usage.builder();
                    if (finalData.has("usage")) {
                        var usage = finalData.get("usage");
                        usageBuilder
                                .promptTokens(
                                        usage.has("prompt_tokens")
                                                ? usage.get("prompt_tokens").asInt()
                                                : null)
                                .completionTokens(
                                        usage.has("completion_tokens")
                                                ? usage.get("completion_tokens").asInt()
                                                : null)
                                .totalTokens(
                                        usage.has("total_tokens")
                                                ? usage.get("total_tokens").asInt()
                                                : null);
                    }

                    builder.finalResponse(WorkflowUserChatV2StreamResp.FinalResponse.builder()
                            .conversationId(
                                    finalData.has("conversation_id")
                                            ? finalData.get("conversation_id").asText()
                                            : null)
                            .content(
                                    finalData.has("content")
                                            ? finalData.get("content").asText()
                                            : null)
                            .usage(usageBuilder.build())
                            .build());
                }
                break;

            case "error":
                var errorData = objectMapper.convertValue(
                        agentResponse.getData(), com.fasterxml.jackson.databind.JsonNode.class);
                if (errorData != null) {
                    builder.error(WorkflowUserChatV2StreamResp.ErrorInfo.builder()
                            .message(
                                    errorData.has("message")
                                            ? errorData.get("message").asText()
                                            : (errorData.has("error")
                                                    ? errorData.get("error").asText()
                                                    : "Unknown error"))
                            .conversationId(
                                    errorData.has("conversation_id")
                                            ? errorData.get("conversation_id").asText()
                                            : null)
                            .build());
                }
                break;

            default:
                // 未知事件类型，保留原始数据
                builder.data(agentResponse.getData());
                break;
        }

        return builder.build();
    }

    /**
     * 异步保存会话记忆到Python Agent
     * 使用虚拟线程池执行，不阻塞调用方
     */
    public void saveConversationMemoryAsync(String conversationId, String userId) {
        log.info(
                "Starting async save conversation memory to Python Agent - conversationId: {}," + " userId: {}",
                conversationId,
                userId);

        // 使用虚拟线程池异步执行
        CompletableFuture.runAsync(
                () -> {
                    try {
                        // 构建请求体 - Python端期望的是snake_case格式
                        Map<String, String> requestBody = new HashMap<>();
                        requestBody.put("conversation_id", conversationId);
                        requestBody.put("user_id", userId);

                        // 使用 RestClient 发送请求
                        String response = restClient
                                .post()
                                .uri(agentBaseUrl + "/api/workflow/conversation/save-to-memory")
                                .contentType(MediaType.APPLICATION_JSON)
                                .body(requestBody)
                                .retrieve()
                                .body(String.class);

                        log.info(
                                "Successfully saved conversation memory to Python Agent -"
                                        + " conversationId: {}, response: {}",
                                conversationId,
                                response);

                    } catch (Exception e) {
                        log.error(
                                "Error saving conversation memory to Python Agent - conversationId:" + " {}",
                                conversationId,
                                e);
                    }
                },
                Executors.newVirtualThreadPerTaskExecutor());

        log.info("Async save conversation memory task submitted - conversationId: {}", conversationId);
    }

    /**
     * 同步调用 Python Agent 的「开喝时刻」场景总结接口（非流式，一次拿完整 JSON）。
     * 失败时返回空场景，由上层决定是否保留前端缓存。
     */
    public WorkflowMomentsResp analyzeMoments(
            String userId, String periodLabel, List<Map<String, String>> history) {
        try {
            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("user_id", userId);
            requestBody.put("history", history == null ? List.of() : history);
            requestBody.put("period_label", periodLabel == null ? "本月" : periodLabel);

            String response = restClient
                    .post()
                    .uri(agentBaseUrl + "/api/insights/moments")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(requestBody)
                    .retrieve()
                    .body(String.class);

            if (response == null || response.isBlank()) {
                return new WorkflowMomentsResp();
            }
            return objectMapper.readValue(response, WorkflowMomentsResp.class);
        } catch (Exception e) {
            log.error("Error analyzing moments from Python Agent - userId: {}", userId, e);
            return new WorkflowMomentsResp();
        }
    }
}
