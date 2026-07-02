package cool.drinkup.drinkup.stats.internal.service;

import cool.drinkup.drinkup.stats.internal.controller.resp.StatsOverviewVo;

public interface StatsService {

    /**
     * 数据看板总览。
     *
     * @param days 趋势曲线回看天数（如 7 / 30）
     */
    StatsOverviewVo overview(int days);
}
