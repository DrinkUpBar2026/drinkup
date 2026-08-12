package cool.drinkup.drinkup.workflow.internal.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import cool.drinkup.drinkup.shared.dto.UserWine;
import cool.drinkup.drinkup.shared.dto.WorkflowBartenderChatDto;
import cool.drinkup.drinkup.shared.enums.ThemeEnum;
import cool.drinkup.drinkup.wine.spi.UserWineServiceFacade;
import cool.drinkup.drinkup.wine.spi.WineServiceFacade;
import cool.drinkup.drinkup.wine.spi.WorkflowWineResp;
import cool.drinkup.drinkup.wine.spi.dto.ProcessCocktailRequestDto;
import cool.drinkup.drinkup.workflow.internal.constant.WorkflowConstant;
import cool.drinkup.drinkup.workflow.internal.controller.workflow.req.WorkflowBartenderChatReq;
import cool.drinkup.drinkup.workflow.internal.controller.workflow.req.WorkflowBartenderChatV2Req;
import cool.drinkup.drinkup.workflow.internal.controller.workflow.req.WorkflowMaterialAnalysisReq;
import cool.drinkup.drinkup.workflow.internal.controller.workflow.req.WorkflowMomentsReq;
import cool.drinkup.drinkup.workflow.internal.controller.workflow.req.WorkflowStockRecognitionReq;
import cool.drinkup.drinkup.workflow.internal.controller.workflow.req.WorkflowStockRecognitionStreamReq;
import cool.drinkup.drinkup.workflow.internal.controller.workflow.req.WorkflowTranslateReq;
import cool.drinkup.drinkup.workflow.internal.controller.workflow.req.WorkflowUserChatReq;
import cool.drinkup.drinkup.workflow.internal.controller.workflow.req.WorkflowUserChatV2Req;
import cool.drinkup.drinkup.workflow.internal.controller.workflow.req.WorkflowUserChatV2StreamReq;
import cool.drinkup.drinkup.workflow.internal.controller.workflow.req.WorkflowUserReq;
import cool.drinkup.drinkup.workflow.internal.controller.workflow.req.info.Attachment;
import cool.drinkup.drinkup.workflow.internal.controller.workflow.req.info.BarAttachment;
import cool.drinkup.drinkup.workflow.internal.controller.workflow.req.info.ImageAttachment;
import cool.drinkup.drinkup.workflow.internal.controller.workflow.req.info.MaterialAttachment;
import cool.drinkup.drinkup.workflow.internal.controller.workflow.resp.WorkflowMaterialAnalysisResp;
import cool.drinkup.drinkup.workflow.internal.controller.workflow.resp.WorkflowMomentsResp;
import cool.drinkup.drinkup.workflow.internal.controller.workflow.resp.WorkflowStockRecognitionResp;
import cool.drinkup.drinkup.workflow.internal.controller.workflow.resp.WorkflowStockRecognitionStreamResp;
import cool.drinkup.drinkup.workflow.internal.controller.workflow.resp.WorkflowTranslateResp;
import cool.drinkup.drinkup.workflow.internal.controller.workflow.resp.WorkflowUserChatResp;
import cool.drinkup.drinkup.workflow.internal.controller.workflow.resp.WorkflowUserChatV2Resp;
import cool.drinkup.drinkup.workflow.internal.controller.workflow.resp.WorkflowUserChatV2StreamResp;
import cool.drinkup.drinkup.workflow.internal.model.Bar;
import cool.drinkup.drinkup.workflow.internal.model.BarStock;
import cool.drinkup.drinkup.workflow.internal.model.Material;
import cool.drinkup.drinkup.workflow.internal.model.MaterialAiCache;
import cool.drinkup.drinkup.workflow.internal.repository.MaterialAiCacheRepository;
import cool.drinkup.drinkup.workflow.internal.service.agent.AgentService;
import cool.drinkup.drinkup.workflow.internal.service.agent.dto.AgentStreamRequest;
import cool.drinkup.drinkup.workflow.internal.service.bar.BarService;
import cool.drinkup.drinkup.workflow.internal.service.bartender.BartenderService;
import cool.drinkup.drinkup.workflow.internal.service.bartender.dto.BartenderParams;
import cool.drinkup.drinkup.workflow.internal.service.chat.ChatBotService;
import cool.drinkup.drinkup.workflow.internal.service.chat.dto.ChatParams;
import cool.drinkup.drinkup.workflow.internal.service.image.ImageGenerateService;
import cool.drinkup.drinkup.workflow.internal.service.image.ImageProcessService;
import cool.drinkup.drinkup.workflow.internal.service.image.ImageRecognitionService;
import cool.drinkup.drinkup.workflow.internal.service.image.ImageService;
import cool.drinkup.drinkup.workflow.internal.service.material.MaterialAnalysisService;
import cool.drinkup.drinkup.workflow.internal.service.material.MaterialAnalysisService.MaterialAnalysisResult;
import cool.drinkup.drinkup.workflow.internal.service.material.MaterialService;
import cool.drinkup.drinkup.workflow.internal.service.stock.BarStockService;
import cool.drinkup.drinkup.workflow.internal.service.theme.Theme;
import cool.drinkup.drinkup.workflow.internal.service.theme.ThemeFactory;
import cool.drinkup.drinkup.workflow.internal.service.translate.TranslateService;
import cool.drinkup.drinkup.workflow.internal.util.ContentTypeUtil;
import cool.drinkup.drinkup.workflow.internal.util.StockDescriptionUtil;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;
import reactor.core.publisher.Flux;

@Slf4j
@Service
@RequiredArgsConstructor
public class WorkflowService {

    @org.springframework.beans.factory.annotation.Value("${drinkup.agent.base-url:http://drinkup-agent}")
    private String agentBaseUrl;

    private final WineServiceFacade wineServiceFacade;
    private final UserWineServiceFacade userWineServiceFacade;
    private final ChatBotService chatBotService;
    private final BartenderService bartenderService;
    private final BarStockService barStockService;
    private final BarService barService;
    private final ObjectMapper objectMapper;
    private final ImageRecognitionService imageRecognitionService;
    private final ImageService imageService;
    private final ThemeFactory themeFactory;
    private final ImageGenerateService imageGenerateService;
    private final TranslateService translateService;
    private final MaterialAnalysisService materialAnalysisService;
    private final MaterialAiCacheRepository materialAiCacheRepository;
    private final MaterialService materialService;
    private final StockDescriptionUtil stockDescriptionUtil;
    private final ContentTypeUtil contentTypeUtil;
    private final ImageProcessService imageProcessService;
    private final AgentService agentService;

    public WorkflowWineResp processCocktailRequest(WorkflowUserReq userInput) {
        ProcessCocktailRequestDto request = new ProcessCocktailRequestDto();
        request.setUserInput(userInput.getUserInput());
        request.setCategoryIds(userInput.getCategoryIds());
        return wineServiceFacade.processCocktailRequest(request);
    }

    public WorkflowUserChatResp chat(WorkflowUserChatReq userInput) {
        List<Bar> bars = barService.getUserBarByBarIds(userInput.getBarIds());
        ChatParams chatParams = buildChatParams(bars, userInput.getImageId());
        var chatWithUser = chatBotService.chat(userInput.getMessages(), chatParams);
        var json = extractJson(chatWithUser);
        try {
            var chatBotResponse = objectMapper.readValue(json, WorkflowUserChatResp.class);
            return chatBotResponse;
        } catch (JsonProcessingException e) {
            log.error("Error parsing JSON: {}", e.getMessage(), e);
            return null;
        }
    }

    private String extractJson(String chatWithUser) {
        if (chatWithUser == null) {
            return null;
        }
        if (!chatWithUser.contains("```json")) {
            return chatWithUser;
        }
        // Extract JSON content between ```json and ``` markers
        String jsonPattern = "```json\s*(.*?)\s*```";
        Pattern pattern = Pattern.compile(jsonPattern, Pattern.DOTALL);
        Matcher matcher = pattern.matcher(chatWithUser);

        if (matcher.find()) {
            return matcher.group(1).trim();
        }

        // If no JSON found in the expected format, return the original string
        // This handles cases where the response might not be properly formatted
        return chatWithUser;
    }

    /**
     * 解析AI返回的JSON，支持数组和对象两种格式
     * @param json JSON字符串
     * @param clazz 目标类型
     * @return 解析后的对象，如果是数组则返回第一个元素
     * @throws JsonProcessingException JSON解析异常
     */
    private <T> T parseAiResponse(String json, Class<T> clazz) throws JsonProcessingException {
        // 检查返回的JSON是否为数组格式
        if (json.trim().startsWith("[")) {
            // 如果是数组，取第一个元素
            T[] responseArray =
                    objectMapper.readValue(json, objectMapper.getTypeFactory().constructArrayType(clazz));
            if (responseArray.length == 0) {
                log.error("AI returned empty array");
                return null;
            }
            return responseArray[0];
        } else {
            // 如果是单个对象，直接解析
            return objectMapper.readValue(json, clazz);
        }
    }

    @Deprecated
    public WorkflowBartenderChatDto mixDrink(WorkflowBartenderChatReq bartenderInput) {
        var bartenderParam = buildBartenderParams(bartenderInput);
        var chatWithBartender = bartenderService.generateDrink(bartenderInput.getMessages(), bartenderParam);
        var themeEnum = ThemeEnum.fromValue(bartenderInput.getTheme());
        var json = extractJson(chatWithBartender);
        try {
            var chatBotResponse = parseAiResponse(json, WorkflowBartenderChatDto.class);
            if (chatBotResponse == null) {
                return null;
            }
            String imageUrl = imageGenerateService.generateImage(chatBotResponse.getImagePrompt(), themeEnum);
            String imageId = imageService.storeImage(imageUrl);
            chatBotResponse.setImage(imageId);
            // Convert workflow response to wine response for saving
            UserWine saveUserWine = userWineServiceFacade.saveUserWine(chatBotResponse);
            chatBotResponse.setId(saveUserWine.getId());
            chatBotResponse.setImage(imageService.getImageUrl(imageId));
            return chatBotResponse;
        } catch (JsonProcessingException e) {
            log.error("Error parsing JSON: {}", e.getMessage());
            return null;
        }
    }

    private BartenderParams buildBartenderParams(WorkflowBartenderChatV2Req bartenderInput) {
        Theme theme = themeFactory.getTheme(ThemeEnum.fromValue(bartenderInput.getTheme()));
        String language = bartenderInput.getLanguage();
        if (!StringUtils.hasText(language)) {
            language = org.springframework.context.i18n.LocaleContextHolder.getLocale().getLanguage();
        }
        return BartenderParams.builder()
                .userStock(buildStockDescription(bartenderInput.getAttachment()))
                .userDemand(bartenderInput.getUserDemand())
                .theme(theme.getThemeContent())
                .themeEnum(theme.getName())
                .imagePrompt(theme.getImagePrompt())
                .language(language)
                .build();
    }

    public WorkflowBartenderChatDto mixDrinkV2(WorkflowBartenderChatV2Req bartenderInput) {
        return mixDrinkV2(bartenderInput, null);
    }

    public WorkflowBartenderChatDto mixDrinkV2(WorkflowBartenderChatV2Req bartenderInput, Long userId) {
        long startNanos = System.nanoTime();
        var bartenderParam = buildBartenderParams(bartenderInput);
        var chatWithBartender = bartenderService.generateDrinkV2(bartenderInput.getConversationId(), bartenderParam);
        log.info(
                "[BARTENDER_V2] traceId: {}, LLM finished in {} ms, theme: {}",
                bartenderInput.getClientTraceId(),
                TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos),
                bartenderParam.getThemeEnum());
        // LLM 偶发返回 null/空，跳过这张卡（公开接口会 filter 掉 null，只返回成功的卡），避免整批 NPE → 401
        if (!StringUtils.hasText(chatWithBartender)) {
            log.warn(
                    "[BARTENDER_V2] LLM returned null/empty content, skip this card. traceId: {}, theme: {}",
                    bartenderInput.getClientTraceId(),
                    bartenderParam.getThemeEnum());
            return null;
        }
        var themeEnum = ThemeEnum.fromValue(bartenderParam.getThemeEnum());
        Theme theme = themeFactory.getTheme(themeEnum);
        var json = extractJson(chatWithBartender);
        try {
            var chatBotResponse = parseAiResponse(json, WorkflowBartenderChatDto.class);
            if (chatBotResponse == null) {
                return null;
            }
            long imageStartNanos = System.nanoTime();
            String imageUrl = imageGenerateService.generateImage(chatBotResponse.getImagePrompt(), themeEnum);
            log.info(
                    "[BARTENDER_V2] traceId: {}, image generation finished in {} ms, theme: {}",
                    bartenderInput.getClientTraceId(),
                    TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - imageStartNanos),
                    themeEnum);
            long storeOriginalStartNanos = System.nanoTime();
            String imageId = imageService.storeImage(imageUrl);
            log.info(
                    "[BARTENDER_V2] traceId: {}, original image stored in {} ms, theme: {}",
                    bartenderInput.getClientTraceId(),
                    TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - storeOriginalStartNanos),
                    themeEnum);
            // 本地联调:卡片改版后不再需要抠图,且本地未起 Rust 抠图服务(8000)。
            // 跳过背景移除,processedImage 直接复用原图 imageId。勿提交线上。
            // long removeBackgroundStartNanos = System.nanoTime();
            // String processedImageUrl = imageProcessService.removeBackground(imageUrl);
            // log.info(
            //         "[BARTENDER_V2] traceId: {}, background removal finished in {} ms, theme: {}",
            //         bartenderInput.getClientTraceId(),
            //         TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - removeBackgroundStartNanos),
            //         themeEnum);
            // long storeProcessedStartNanos = System.nanoTime();
            // String processedImageId = imageService.storeImage(processedImageUrl);
            // log.info(
            //         "[BARTENDER_V2] traceId: {}, processed image stored in {} ms, theme: {}",
            //         bartenderInput.getClientTraceId(),
            //         TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - storeProcessedStartNanos),
            //         themeEnum);
            String processedImageId = imageId;
            chatBotResponse.setImage(imageId);
            chatBotResponse.setProcessedImage(processedImageId);
            chatBotResponse.setTheme(themeEnum);
            chatBotResponse.setCardStyle(theme.getCardStyle());
            // Convert workflow response to wine response for saving
            long saveStartNanos = System.nanoTime();
            UserWine saveUserWine = (userId == null)
                    ? userWineServiceFacade.saveUserWine(chatBotResponse)
                    : userWineServiceFacade.saveUserWine(chatBotResponse, userId);
            log.info(
                    "[BARTENDER_V2] traceId: {}, database save finished in {} ms, theme: {}, userWineId: {}",
                    bartenderInput.getClientTraceId(),
                    TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - saveStartNanos),
                    themeEnum,
                    saveUserWine.getId());
            chatBotResponse.setId(saveUserWine.getId());
            chatBotResponse.setImage(imageService.getImageUrl(imageId));
            chatBotResponse.setProcessedImage(imageService.getImageUrl(processedImageId));
            log.info(
                    "[BARTENDER_V2] traceId: {}, total finished in {} ms, theme: {}, userWineId: {}",
                    bartenderInput.getClientTraceId(),
                    TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos),
                    themeEnum,
                    saveUserWine.getId());
            return chatBotResponse;
        } catch (JsonProcessingException e) {
            log.error("Error parsing JSON: {}", e.getMessage());
            return null;
        }
    }

    private ChatParams buildChatParams(List<Bar> bars, String imageId) {
        ChatParams chatParams = new ChatParams();
        chatParams.setUserStock(buildBarDescription(bars));
        chatParams.setImageId(StringUtils.hasText(imageId) ? imageId : null);
        return chatParams;
    }

    private BartenderParams buildBartenderParams(WorkflowBartenderChatReq bartenderInput) {
        List<Bar> userBars = barService.getUserBarByBarIds(bartenderInput.getBarIds());
        String userStock = buildBarDescription(userBars);
        Theme theme = themeFactory.getTheme(ThemeEnum.fromValue(bartenderInput.getTheme()));
        return BartenderParams.builder()
                .userStock(userStock)
                .userDemand(bartenderInput.getUserDemand())
                .theme(theme.getName())
                .build();
    }

    private String buildBarDescription(List<Bar> bars) {
        if (CollectionUtils.isEmpty(bars)) {
            return "null";
        }
        return bars.stream().map(Bar::getBarDescription).collect(Collectors.joining("\n"));
    }

    public WorkflowStockRecognitionResp recognizeStock(WorkflowStockRecognitionReq req) {
        try {
            // 使用图像识别服务识别库存
            List<BarStock> recognizedStocks = imageRecognitionService.recognizeStockFromImage(req.getImageId());

            Bar bar = new Bar();
            bar.setId(req.getBarId());
            // 设置barId
            recognizedStocks.forEach(stock -> stock.setBar(bar));

            // 保存识别的库存到数据库
            List<BarStock> savedStocks = barStockService.saveAll(recognizedStocks);

            // 构建响应
            WorkflowStockRecognitionResp resp = new WorkflowStockRecognitionResp();
            resp.setBarId(req.getBarId());
            resp.setRecognizedStocks(savedStocks);

            return resp;
        } catch (Exception e) {
            log.error("Error recognizing stock from image", e);
            return null;
        }
    }

    public Flux<WorkflowStockRecognitionStreamResp> recognizeStockStream(WorkflowStockRecognitionStreamReq req) {
        return imageRecognitionService
                .recognizeStockFromImageStream(req.getImageId())
                .map(result -> {
                    WorkflowStockRecognitionStreamResp resp = new WorkflowStockRecognitionStreamResp();
                    resp.setDone(result.isDone());
                    resp.setText(result.text());
                    resp.setRecognizedStocks(result.barStocks());
                    return resp;
                });
    }

    /**
     * AI翻译
     */
    public WorkflowTranslateResp translate(WorkflowTranslateReq req) {
        try {

            // 调用AI翻译服务
            String translatedText = translateService.translate(req.getText());

            WorkflowTranslateResp resp = new WorkflowTranslateResp();
            resp.setTranslatedText(translatedText.trim());

            return resp;
        } catch (Exception e) {
            log.error("AI翻译失败", e);
            return null;
        }
    }

    /** 「开喝时刻」场景总结：把前端带来的近期聊天转发给 Agent 总结，透传结果。 */
    public WorkflowMomentsResp analyzeMoments(WorkflowMomentsReq req, Long userId) {
        return agentService.analyzeMoments(
                userId == null ? null : String.valueOf(userId),
                req.getPeriodLabel(),
                req.getHistory());
    }

    public WorkflowMaterialAnalysisResp analyzeMaterial(WorkflowMaterialAnalysisReq materialReq) {
        String materialText = getMaterialText(materialReq);
        // 原料名标准化成缓存命中 key（trim + 转小写）
        String materialKey = materialText == null ? null : materialText.trim().toLowerCase();

        // 命中公用缓存且非强制刷新：直接返回缓存解读，不调 AI
        if (StringUtils.hasText(materialKey) && !materialReq.isForceRefresh()) {
            var cached = materialAiCacheRepository.findByMaterialKey(materialKey);
            if (cached.isPresent()) {
                log.info("[MATERIAL_ANALYSIS] cache hit, key: {}", materialKey);
                WorkflowMaterialAnalysisResp resp = new WorkflowMaterialAnalysisResp();
                resp.setDescription(cached.get().getInterpretation());
                return resp;
            }
        }

        // 未命中 或 强制刷新：调 AI 并 upsert 缓存
        MaterialAnalysisResult result = materialAnalysisService.analyzeMaterial(materialText);
        if (result == null) {
            return null;
        }
        if (StringUtils.hasText(materialKey)) {
            upsertMaterialCache(materialKey, materialText, result.description());
        }
        WorkflowMaterialAnalysisResp resp = new WorkflowMaterialAnalysisResp();
        resp.setDescription(result.description());
        return resp;
    }

    /** upsert 原料解读缓存：存在则更新解读+updated_date，不存在则插入。 */
    private void upsertMaterialCache(String materialKey, String materialName, String interpretation) {
        try {
            MaterialAiCache cache = materialAiCacheRepository
                    .findByMaterialKey(materialKey)
                    .orElseGet(MaterialAiCache::new);
            cache.setMaterialKey(materialKey);
            cache.setMaterialName(materialName);
            cache.setInterpretation(interpretation);
            cache.setUpdatedDate(ZonedDateTime.now(ZoneOffset.UTC));
            materialAiCacheRepository.save(cache);
        } catch (Exception e) {
            // 缓存写失败不影响主流程，照常返回 AI 结果
            log.warn("[MATERIAL_ANALYSIS] cache upsert failed, key: {}, error: {}", materialKey, e.getMessage());
        }
    }

    private String getMaterialText(WorkflowMaterialAnalysisReq materialReq) {
        if (materialReq.getItem() == null) {
            return materialReq.getText();
        }
        if (materialReq.getItem().getType().equalsIgnoreCase(WorkflowConstant.MATERIAL_TAG)) {
            Material material =
                    materialService.getMaterialById(materialReq.getItem().getId());
            return material.getName();
        }
        if (materialReq.getItem().getType().equalsIgnoreCase(WorkflowConstant.BAR_STOCK_TAG)) {
            BarStock barStock =
                    barStockService.getBarStockById(materialReq.getItem().getId());
            return barStock.getName();
        }
        throw new RuntimeException("Invalid material analysis type: " + materialReq);
    }

    public WorkflowUserChatV2Resp chatV2(WorkflowUserChatV2Req userInput) {
        ChatBotService.ChatBotResponse chatResponse = chatBotService.chatV2(
                userInput.getConversationId(), userInput.getUserMessage(), buildChatParams(userInput));
        var json = extractJson(chatResponse.content());
        try {
            var chatBotResponse = objectMapper.readValue(json, WorkflowUserChatV2Resp.class);
            chatBotResponse.setConversationId(chatResponse.conversationId());
            return chatBotResponse;
        } catch (JsonProcessingException e) {
            log.error("Error parsing JSON: {}", e.getMessage(), e);
            return null;
        }
    }

    private ChatParams buildChatParams(WorkflowUserChatV2Req userInput) {
        List<ImageAttachment> imageAttachmentList = userInput.getAttachment().getImageAttachmentList();
        List<ChatParams.ImageAttachment> imageAttachments = imageAttachmentList.stream()
                .map(imageAttachment -> ChatParams.ImageAttachment.builder()
                        .imageId(imageAttachment.getImageId())
                        .build())
                .toList();
        return ChatParams.builder()
                .userStock(buildStockDescription(userInput.getAttachment()))
                .imageId(
                        !imageAttachmentList.isEmpty()
                                ? imageAttachmentList.getFirst().getImageId()
                                : null)
                .imageAttachmentList(imageAttachments)
                .build();
    }

    private String buildStockDescription(Attachment attachment) {
        StringBuilder stockDescription = new StringBuilder();
        stockDescription.append("用户选取的所有材料如下：\n");
        List<BarAttachment> barAttachmentList = attachment.getBarAttachmentList();
        if (barAttachmentList != null && !barAttachmentList.isEmpty()) {
            stockDescription.append("用户选取的库存材料如下：\n");
            for (BarAttachment barAttachment : barAttachmentList) {
                stockDescription
                        .append(stockDescriptionUtil.getBarStockDescription(
                                barAttachment.getBarId(), barAttachment.getSelectedStockIdList()))
                        .append("\n");
            }
        }
        List<MaterialAttachment> materialAttachmentList = attachment.getMaterialAttachmentList();
        if (materialAttachmentList != null && !materialAttachmentList.isEmpty()) {
            stockDescription.append("用户选取的预设材料如下：\n");
            for (MaterialAttachment materialAttachment : materialAttachmentList) {
                stockDescription
                        .append(stockDescriptionUtil.getMaterialStockDescription(
                                materialAttachment.getCategoryId(), materialAttachment.getSelectedMaterialIdList()))
                        .append("\n");
            }
        }
        return stockDescription.toString();
    }

    /**
     * 流式聊天 v2 - 透传到 Python Agent，返回所有中间事件
     */
    public Flux<WorkflowUserChatV2StreamResp> chatV2Stream(WorkflowUserChatV2StreamReq userInput, String userId) {
        log.info(
                "Starting streaming chat v2 for user: {}, traceId: {}, conversationId: {}",
                userId,
                userInput.getClientTraceId(),
                userInput.getConversationId());

        // 构建请求参数
        AgentStreamRequest.AgentParams.AgentParamsBuilder paramsBuilder = AgentStreamRequest.AgentParams.builder()
                .userStock(buildStockDescription(userInput.getAttachment()))
                .userInfo("user_id: " + userId);

        // 处理图片附件
        if (userInput.getAttachment() != null
                && userInput.getAttachment().getImageAttachmentList() != null
                && !userInput.getAttachment().getImageAttachmentList().isEmpty()) {

            List<AgentStreamRequest.ImageAttachmentDto> imageAttachments =
                    userInput.getAttachment().getImageAttachmentList().stream()
                            .map(img -> {
                                String base64Data = img.getImageBase64();
                                String mimeType = StringUtils.hasText(img.getMimeType()) ? img.getMimeType() : null;

                                log.info(
                                        "AI_IMAGE_ATTACH traceId: {}, imageId: {}, hasBase64: {}, requestedMime: {}",
                                        userInput.getClientTraceId(),
                                        img.getImageId(),
                                        StringUtils.hasText(base64Data),
                                        mimeType);

                                // 如果没有base64数据但有imageId，从ImageService加载
                                if (!StringUtils.hasText(base64Data) && StringUtils.hasText(img.getImageId())) {
                                    try {
                                        Resource imageResource = imageService.loadImage(img.getImageId());
                                        if (imageResource instanceof ByteArrayResource) {
                                            ByteArrayResource byteArrayResource = (ByteArrayResource) imageResource;
                                            byte[] imageBytes = byteArrayResource.getByteArray();
                                            base64Data = Base64.getEncoder()
                                                    .encodeToString(imageBytes);
                                            mimeType = detectImageMimeType(imageResource, mimeType);
                                            log.info(
                                                    "AI_IMAGE_LOAD_OK traceId: {}, imageId: {}, bytes: {}, mime: {}",
                                                    userInput.getClientTraceId(),
                                                    img.getImageId(),
                                                    imageBytes.length,
                                                    mimeType);
                                        }
                                    } catch (Exception e) {
                                        log.error(
                                                "AI_IMAGE_LOAD_FAIL traceId: {}, imageId: {}, errorType: {}, error: {}",
                                                userInput.getClientTraceId(),
                                                img.getImageId(),
                                                e.getClass().getSimpleName(),
                                                e.getMessage(),
                                                e);
                                    }
                                }

                                if (!StringUtils.hasText(base64Data)) {
                                    log.warn(
                                            "Skipping empty image attachment for traceId: {}, imageId: {}",
                                            userInput.getClientTraceId(),
                                            img.getImageId());
                                    return null;
                                }

                                return AgentStreamRequest.ImageAttachmentDto.builder()
                                        .imageBase64(base64Data)
                                        .mimeType(StringUtils.hasText(mimeType) ? mimeType : "image/jpeg")
                                        .build();
                            })
                            .filter(Objects::nonNull)
                            .collect(Collectors.toList());

            if (!imageAttachments.isEmpty()) {
                paramsBuilder.imageAttachmentList(imageAttachments);
            } else {
                log.warn(
                        "No valid image attachments available for traceId: {}, returning image load error",
                        userInput.getClientTraceId());
                return Flux.just(WorkflowUserChatV2StreamResp.builder()
                        .event("error")
                        .conversationId(userInput.getConversationId())
                        .error(WorkflowUserChatV2StreamResp.ErrorInfo.builder()
                                .message("图片读取失败，请重新选择图片后再发送")
                                .conversationId(userInput.getConversationId())
                                .build())
                        .build());
            }
        }

        AgentStreamRequest agentRequest = AgentStreamRequest.builder()
                .clientTraceId(userInput.getClientTraceId())
                .userMessage(userInput.getUserMessage())
                .userId(userId)
                .conversationId(userInput.getConversationId())
                .history(userInput.getHistory())
                .language(org.springframework.context.i18n.LocaleContextHolder.getLocale().getLanguage())
                .params(paramsBuilder.build())
                .build();

        return agentService
                .chatStream(agentRequest)
                .filter(data -> data != null && !data.trim().isEmpty())
                .mapNotNull(rawData -> {
                    var parsedResponse = agentService.parseSSEData(rawData);
                    if (parsedResponse != null) {
                        return agentService.convertToStreamResponse(parsedResponse);
                    }
                    return null;
                })
                .doOnError(error -> log.error("Error in streaming chat v2, traceId: {}", userInput.getClientTraceId(), error))
                .doOnComplete(() -> log.info(
                        "Completed streaming chat v2 for user: {}, traceId: {}",
                        userId,
                        userInput.getClientTraceId()));
    }

    /**
     * 异步保存会话记忆
     * 委托给AgentService在虚拟线程池中执行
     */
    public void saveConversationMemoryAsync(String conversationId, String userId) {
        log.info(
                "Delegating save conversation memory to AgentService - conversationId: {}, userId:" + " {}",
                conversationId,
                userId);
        agentService.saveConversationMemoryAsync(conversationId, userId);
    }

    private String detectImageMimeType(Resource imageResource, String fallbackMimeType) {
        try {
            String detectedMimeType = contentTypeUtil.detectMimeType(imageResource);
            if (StringUtils.hasText(detectedMimeType)
                    && !"application/octet-stream".equalsIgnoreCase(detectedMimeType)) {
                return detectedMimeType;
            }
        } catch (Exception e) {
            log.warn("AI_IMAGE_MIME_DETECT_FAIL errorType: {}, error: {}", e.getClass().getSimpleName(), e.getMessage());
        }

        return StringUtils.hasText(fallbackMimeType) ? fallbackMimeType : "image/jpeg";
    }
}
