package cool.drinkup.drinkup.common.log.event;

public class AIChatEvent {
    public static final String AI_CHAT = "AI_CHAT";

    public static class BehaviorEvent {
        public static final String AI_CHAT = "AI_CHAT";
        public static final String BARTENDER_CHAT = "BARTENDER_CHAT";
        public static final String IMAGE_UPLOAD = "IMAGE_UPLOAD";
        public static final String STOCK_RECOGNITION = "STOCK_RECOGNITION";
        public static final String AI_TRANSLATE = "AI_TRANSLATE";
        public static final String SAVE_MEMORY = "SAVE_MEMORY";
        // 开喝时刻·场景总结（即"小票"生成），bizNo=userId
        public static final String MOMENTS = "MOMENTS";
    }

    public static class MaterialEvent {
        public static final String MATERIAL_ANALYSIS = "MATERIAL_ANALYSIS";
    }
}
