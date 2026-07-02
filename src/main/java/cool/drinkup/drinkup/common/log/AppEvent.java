package cool.drinkup.drinkup.common.log;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

/**
 * 应用行为事件流水表（app_event）。
 *
 * <p>把「用户干了什么、什么时候、是谁」镜像成一张普通 MySQL 表，专门给管理后台看板做统计。
 * 两个来源都会写入：① 后端 {@code @LogRecord} 业务日志（source=BACKEND）；② 前端埋点 /api/v1/trace（source=CLIENT）。
 * 看板全部走普通 SQL 聚合这张表，不依赖 Elasticsearch 健康。
 */
@Entity
@Table(
        name = "app_event",
        indexes = {
            @Index(name = "idx_app_event_sub_time", columnList = "sub_type,created_at"),
            @Index(name = "idx_app_event_time", columnList = "created_at"),
            @Index(name = "idx_app_event_operator", columnList = "operator")
        })
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AppEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 事件大类，如 USER / WINE / AI_CHAT */
    @Column(name = "type", length = 64)
    private String type;

    /** 事件子类，如 LOGIN / WINE_VIEW / BARTENDER_CHAT / MOMENTS */
    @Column(name = "sub_type", length = 64)
    private String subType;

    /** 业务编号，如 wineId（查看酒单排行用）；无则存 null 字符串 */
    @Column(name = "biz_no", length = 128)
    private String bizNo;

    /** 操作人：登录用户为其 userId（纯数字字符串），未登录为 anonymous */
    @Column(name = "operator", length = 64)
    private String operator;

    /** 来源：BACKEND=后端业务日志，CLIENT=前端埋点 */
    @Column(name = "source", length = 16)
    private String source;

    /** 扩展属性（JSON 文本） */
    @Column(name = "extra", columnDefinition = "TEXT")
    private String extra;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false, columnDefinition = "DATETIME")
    private ZonedDateTime createdAt = ZonedDateTime.now(ZoneOffset.UTC);
}
