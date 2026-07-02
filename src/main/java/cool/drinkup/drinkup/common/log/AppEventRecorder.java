package cool.drinkup.drinkup.common.log;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 把行为事件异步写入 {@link AppEvent} 表。
 *
 * <p>后端业务日志（{@code DbLogRecordServiceImpl}）和前端埋点（{@code DefaultTraceServiceImpl}）都调用这里。
 * 全部异步 + 吞异常：埋点失败绝不影响主流程/日志本身。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AppEventRecorder {

    private final AppEventRepository appEventRepository;

    private final ExecutorService executorService = Executors.newVirtualThreadPerTaskExecutor();

    public static final String SOURCE_BACKEND = "BACKEND";
    public static final String SOURCE_CLIENT = "CLIENT";

    public void record(String type, String subType, String bizNo, String operator, String extra, String source) {
        executorService.submit(() -> {
            try {
                AppEvent event = AppEvent.builder()
                        .type(truncate(type, 64))
                        .subType(truncate(subType, 64))
                        .bizNo(truncate(bizNo, 128))
                        .operator(truncate(operator, 64))
                        .extra(extra)
                        .source(source)
                        .build();
                appEventRepository.save(event);
            } catch (Exception e) {
                log.warn("保存 app_event 失败(不影响主流程): type={}, subType={}", type, subType, e);
            }
        });
    }

    private String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() > max ? value.substring(0, max) : value;
    }
}
