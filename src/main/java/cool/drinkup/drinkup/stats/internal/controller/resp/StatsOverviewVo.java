package cool.drinkup.drinkup.stats.internal.controller.resp;

import java.util.List;

/**
 * 管理后台数据看板总览。一次性返回：关键数字卡片 + 趋势曲线 + 最受欢迎酒单排行。
 */
public record StatsOverviewVo(Summary summary, Trends trends, List<TopWine> topWines) {

    /** 顶部关键数字卡片 */
    public record Summary(
            long totalUsers, // 累计用户
            long newUsersToday, // 今日新增用户
            long newUsers7d, // 近7日新增用户
            long activeMembers, // 当前有效会员
            long activeToday, // 今日活跃用户（有任意行为）
            long active7d, // 近7日活跃用户
            long loginsToday, // 今日登录次数
            long cocktailsTotal, // 累计生成酒单
            long cocktailsToday, // 今日生成酒单
            long momentsTotal, // 累计生成小票（开喝时刻）
            long momentsToday, // 今日生成小票
            long barUsers, // 建了酒柜的人数
            long barStockItems, // 酒柜物品总数
            long tastingTotal, // 品鉴记录数
            long aiChatTotal // 累计 AI 聊天次数
            ) {}

    /** 趋势曲线（按北京时间的天聚合） */
    public record Trends(List<DailyCount> active, List<DailyCount> newUsers, List<DailyCount> cocktails) {}

    public record DailyCount(String date, long count) {}

    /** 查看最多的酒单 Top 榜 */
    public record TopWine(long id, String name, long views) {}
}
