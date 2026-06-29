package cool.drinkup.drinkup.wine.internal.service;

import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * 后台「AI 起草」:把一句酒名/一段酒谱丢给大模型,产出符合饮品表单结构的 JSON 字符串。
 * 只负责出 JSON,解析/填表由前端复用 quickfill 逻辑完成。
 */
@Slf4j
@Service
public class AdminAiDraftService {

    private final ChatModel chatModel;

    @Value("${drinkup.admin.ai-draft.model:deepseek/deepseek-chat-v3-0324}")
    private String model;

    public AdminAiDraftService(@Qualifier("openAiChatModel") ChatModel chatModel) {
        this.chatModel = chatModel;
    }

    public String draft(String text) {
        var prompt = new Prompt(
                List.of(new SystemMessage(SYSTEM_PROMPT), new UserMessage(text)),
                ChatOptions.builder().model(model).build());
        var response = chatModel.call(prompt);
        String out = response.getResult().getOutput().getText();
        log.info("AI draft generated for input length {}", text.length());
        return out;
    }

    // 与前端 quickfill 的允许值保持一致:标了「只能从…选」的字段必须用给定英文值。
    private static final String SYSTEM_PROMPT =
            """
            你是「开喝」的调酒数据助手。根据用户给的酒名或酒谱,只输出一个严格符合下面结构的 JSON,
            不要任何多余文字、不要 markdown 代码块。标了「只能从…选」的字段必须严格用给定英文值之一,
            不要自创、不要翻译、不要改大小写;拿不准就留空字符串或空数组。

            {
              "name": "中文名(必填)",
              "name_en": "英文名",
              "description": "一两句吸引人的介绍",
              "base_ingredient": "主基酒中文展示(如:金酒)",
              "ingredients": [
                {"ingredient_name": "配料中文", "ingredient_name_en": "英文", "ingredient_icon_type": "只能从这些选: baseSpirit, liqueur, syrups, bitter, acidicFlavor, seasoning, blendingLiquid, fruitsJuice, fruits, garnish, dairy, wine", "ml": "用量数字,如45"}
              ],
              "method": "做法步骤",
              "garnish": "装饰物",
              "glassware": "杯具中文(如:高球杯)",
              "preparation_time": "如:3分钟",
              "tag_main_base_spirit": "只能从这些选: Gin, Rum, Vodka, Whiskey, Tequila, Brandy, Cognac, Liqueur, Mezcal, Pisco, Cachaca, Beer, Soju, NonAlcoholic",
              "tag_base_spirit": ["数组,优先从这些选: Absinthe, Amaro, Beer, Bitter, Bourbon, Brandy, Champagne, Cognac, Gin, Herbal, Liqueur, Mezcal, Pisco, Rum, Soda, Soju, Tequila, Vermouth, Vodka, Whiskey, Wine"],
              "tag_flavor": ["数组,优先从这些选: anise, balance, bitter, citrus, complex, creamy, crisp, dry, fizzy, floral, fresh, fruity, herbal, light, nutty, refreshing, salty, smoky, sour, spicy, strong, sweet, tropical, umami, woody"],
              "tags_others": ["其它自由标签,可留空数组"],
              "tag_cocktail_type": "只能从这些选: classic, modern, traditional, longdrink, short, sparkling, martini, hot, frozen, layered, shooter, tropical, creamy, smoothie",
              "tag_mixology": "只能从这些选: Shaken, Stirred, BuiltInGlass, Layered, Muddled, Blended",
              "tag_glass": "杯型图标,只能从这些选: icon_highball, icon_rocks, icon_martini, icon_cocktail, icon_collins, icon_champagne, icon_wine, icon_shot, icon_brandy, icon_hurricane, icon_irish",
              "tag_iba": "只能从这些选: ContemporaryClassics, NewEra, TheUnforgettables, MakemeaCocktail, NotIBA",
              "tag_abv": "只能从这些选: weak, light, medium, strong, extremely_strong",
              "tag_complexity": "只能从这些选: easy, moderate, difficult, expert",
              "alcohol_content": "如:约12%",
              "calories": "如:150",
              "primary_taste": "主要味道",
              "aroma_profile": "香气",
              "mouthfeel": "口感"
            }
            """;
}
