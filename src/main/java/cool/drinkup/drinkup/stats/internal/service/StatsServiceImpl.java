package cool.drinkup.drinkup.stats.internal.service;

import cool.drinkup.drinkup.stats.internal.controller.resp.StatsOverviewVo;
import cool.drinkup.drinkup.stats.internal.controller.resp.StatsOverviewVo.DailyCount;
import cool.drinkup.drinkup.stats.internal.controller.resp.StatsOverviewVo.Summary;
import cool.drinkup.drinkup.stats.internal.controller.resp.StatsOverviewVo.TopWine;
import cool.drinkup.drinkup.stats.internal.controller.resp.StatsOverviewVo.Trends;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * 看板统计实现：全部走原生 SQL 聚合 {@code app_event} 流水表 + 各业务实体表。
 * 时间统一 UTC 存储，按北京时间（+08:00）分天。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StatsServiceImpl implements StatsService {

    private static final ZoneId BEIJING = ZoneId.of("Asia/Shanghai");
    private static final String BJ_DAY = "DATE(CONVERT_TZ(%s,'+00:00','+08:00'))";
    private static final String NUMERIC_OPERATOR = "operator REGEXP '^[0-9]+$'";

    private final JdbcTemplate jdbc;

    @Override
    public StatsOverviewVo overview(int days) {
        int span = Math.max(1, Math.min(days, 90));
        LocalDate today = LocalDate.now(BEIJING);
        Timestamp todayStart = utcStartOf(today);
        Timestamp weekStart = utcStartOf(today.minusDays(6));
        Timestamp trendStart = utcStartOf(today.minusDays(span - 1L));
        Timestamp nowUtc = Timestamp.valueOf(LocalDateTime.now(ZoneOffset.UTC));

        Summary summary = buildSummary(todayStart, weekStart, nowUtc);
        Trends trends = buildTrends(trendStart, today, span);
        List<TopWine> topWines = buildTopWines();
        return new StatsOverviewVo(summary, trends, topWines);
    }

    private Summary buildSummary(Timestamp todayStart, Timestamp weekStart, Timestamp nowUtc) {
        return new Summary(
                count("SELECT COUNT(*) FROM users"),
                count("SELECT COUNT(*) FROM users WHERE create_date >= ?", todayStart),
                count("SELECT COUNT(*) FROM users WHERE create_date >= ?", weekStart),
                count("SELECT COUNT(*) FROM users WHERE pro_expire_at IS NOT NULL AND pro_expire_at > ?", nowUtc),
                count(
                        "SELECT COUNT(DISTINCT operator) FROM app_event WHERE created_at >= ? AND " + NUMERIC_OPERATOR,
                        todayStart),
                count(
                        "SELECT COUNT(DISTINCT operator) FROM app_event WHERE created_at >= ? AND " + NUMERIC_OPERATOR,
                        weekStart),
                count("SELECT COUNT(*) FROM app_event WHERE sub_type = 'LOGIN' AND created_at >= ?", todayStart),
                count("SELECT COUNT(*) FROM user_wine"),
                count("SELECT COUNT(*) FROM user_wine WHERE create_date >= ?", todayStart),
                count("SELECT COUNT(*) FROM app_event WHERE sub_type = 'MOMENTS'"),
                count("SELECT COUNT(*) FROM app_event WHERE sub_type = 'MOMENTS' AND created_at >= ?", todayStart),
                count("SELECT COUNT(DISTINCT user_id) FROM bar"),
                count("SELECT COUNT(*) FROM bar_stock"),
                count("SELECT COUNT(*) FROM tasting_record WHERE status = 1"),
                count("SELECT COUNT(*) FROM app_event WHERE sub_type = 'AI_CHAT'"));
    }

    private Trends buildTrends(Timestamp trendStart, LocalDate today, int span) {
        String dayExpr = String.format(BJ_DAY, "created_at");
        Map<String, Long> active = dailyMap(
                "SELECT " + dayExpr + " d, COUNT(DISTINCT operator) c FROM app_event"
                        + " WHERE created_at >= ? AND " + NUMERIC_OPERATOR + " GROUP BY d",
                trendStart);
        Map<String, Long> newUsers = dailyMap(
                "SELECT " + String.format(BJ_DAY, "create_date") + " d, COUNT(*) c FROM users"
                        + " WHERE create_date >= ? GROUP BY d",
                trendStart);
        Map<String, Long> cocktails = dailyMap(
                "SELECT " + String.format(BJ_DAY, "create_date") + " d, COUNT(*) c FROM user_wine"
                        + " WHERE create_date >= ? GROUP BY d",
                trendStart);
        return new Trends(
                fillDays(active, today, span), fillDays(newUsers, today, span), fillDays(cocktails, today, span));
    }

    private List<TopWine> buildTopWines() {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT biz_no, COUNT(*) c FROM app_event WHERE sub_type = 'WINE_VIEW'"
                        + " AND biz_no REGEXP '^[0-9]+$' GROUP BY biz_no ORDER BY c DESC LIMIT 10");
        if (rows.isEmpty()) {
            return List.of();
        }
        List<Long> ids =
                rows.stream().map(r -> Long.valueOf(r.get("biz_no").toString())).collect(Collectors.toList());
        Map<Long, String> names = wineNames(ids);
        List<TopWine> result = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            long id = Long.parseLong(r.get("biz_no").toString());
            long views = ((Number) r.get("c")).longValue();
            result.add(new TopWine(id, names.getOrDefault(id, "#" + id), views));
        }
        return result;
    }

    private Map<Long, String> wineNames(List<Long> ids) {
        String placeholders = ids.stream().map(x -> "?").collect(Collectors.joining(","));
        Map<Long, String> names = new LinkedHashMap<>();
        jdbc.query(
                "SELECT id, name FROM wine WHERE id IN (" + placeholders + ")",
                rs -> {
                    names.put(rs.getLong("id"), rs.getString("name"));
                },
                ids.toArray());
        return names;
    }

    private long count(String sql, Object... args) {
        Long v = jdbc.queryForObject(sql, Long.class, args);
        return v == null ? 0L : v;
    }

    private Map<String, Long> dailyMap(String sql, Timestamp since) {
        Map<String, Long> map = new LinkedHashMap<>();
        jdbc.query(sql, ps -> ps.setTimestamp(1, since), rs -> {
            String date = rs.getString("d");
            if (date != null) {
                map.put(date, rs.getLong("c"));
            }
        });
        return map;
    }

    /** 补齐区间内每一天（缺的填 0），保证曲线连续 */
    private List<DailyCount> fillDays(Map<String, Long> raw, LocalDate today, int span) {
        List<DailyCount> list = new ArrayList<>(span);
        for (int i = span - 1; i >= 0; i--) {
            String date = today.minusDays(i).toString();
            list.add(new DailyCount(date, raw.getOrDefault(date, 0L)));
        }
        return list;
    }

    private Timestamp utcStartOf(LocalDate beijingDate) {
        Instant instant = beijingDate.atStartOfDay(BEIJING).toInstant();
        return Timestamp.valueOf(LocalDateTime.ofInstant(instant, ZoneOffset.UTC));
    }
}
