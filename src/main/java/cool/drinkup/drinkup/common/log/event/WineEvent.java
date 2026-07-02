package cool.drinkup.drinkup.common.log.event;

public class WineEvent {
    public static final String WINE = "WINE";

    public static class BehaviorEvent {
        public static final String WINE_RANDOM = "WINE_RANDOM";
        public static final String COCKTAIL_REQUEST = "COCKTAIL_REQUEST";
        public static final String FAVORITE_ADD = "FAVORITE_ADD";
        public static final String FAVORITE_REMOVE = "FAVORITE_REMOVE";
        public static final String MADE_ADD = "MADE_ADD";
        public static final String MADE_REMOVE = "MADE_REMOVE";
        // 前端埋点：用户查看某杯酒详情（用于"查看最多酒单"排行），bizNo=wineId
        public static final String WINE_VIEW = "WINE_VIEW";
    }
}
