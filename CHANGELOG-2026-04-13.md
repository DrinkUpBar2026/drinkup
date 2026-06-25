# 2026-04-13 排查与修复记录

## 问题：AI 聊天生成酒卡不显示

**现象**：用户在 AI 聊天中请求生成鸡尾酒，酒卡成功生成（在"开喝定制"历史列表中可见），但聊天界面中不显示酒卡。

---

## 根因分析

### 根因 1：CompletableFuture::join 异常传播（已修复）

**链路**：前端 → Java 后端 SSE → AI Agent → `generate_cocktail` tool → Java 后端 `/v2/bartender/public`

`/v2/bartender/public` 接口原来并行生成 4 个风格的鸡尾酒，用 `CompletableFuture::join` 等待所有结果。问题在于：只要有 1 个失败，`join()` 就会抛异常，导致整个接口返回错误——即使其他 3 个成功了、也已经存入了数据库。

所以"开喝定制"列表里有数据（因为成功的已经入库），但聊天流拿不到任何数据（因为接口返回了错误）。

### 根因 2：SseEmitter 超时太短（已修复）

Java 后端 SSE 通道原来设置 `new SseEmitter(300000L)` = 5 分钟超时。但完整的酒卡生成流程（LLM 生成配方 → fal-ai 生成图片 → S3 上传 → 背景移除）实测需要 10+ 分钟。

**日志证据**：SSE 通道在 11:41:30 关闭，但第 2 个鸡尾酒的 LLM 直到 11:45:29 才完成。通道关了，结果回不来。

### 根因 3：GLM-4.7 模型不稳定（待修复）

GLM-4.7 存在两个问题：
1. **Tool calling 不稳定**：有时把 tool call 语法当成纯文本输出（截图可见 `<tool_call>search_cocktail...` 直接显示在聊天中）
2. **响应慢**：同时发起的两个并行调用，第一个和第二个之间有 5 分钟间隔

**解决方案**：切换到 `deepseek/deepseek-chat-v3-0324`（走 OpenRouter），已确认方案，待执行。

---

## 已部署的修改

### 修改 1：WorkflowController.java（服务器上）

**文件**：`backend/src/main/java/.../workflow/internal/controller/workflow/WorkflowController.java`

改动内容：
- `mixDrinkV2Public` 方法：从固定 4 个风格改为**随机选 2 个风格**
- `CompletableFuture::join` 包裹 try-catch，单个失败不影响其他结果
- 只有全部失败才返回错误
- 新增 import：`java.util.ArrayList`、`java.util.Collections`

```java
// 核心改动：随机 2 个风格 + 异常保护
List<ThemeEnum> allThemes = new ArrayList<>(Arrays.asList(ThemeEnum.values()));
Collections.shuffle(allThemes);
List<ThemeEnum> selectedThemes = allThemes.subList(0, Math.min(2, allThemes.size()));

// join 时捕获异常，不让单个失败拖垮全部
.map(future -> {
    try { return future.join(); }
    catch (Exception e) { log.error("Failed: {}", e.getMessage()); return null; }
})
.filter(Objects::nonNull)
```

### 修改 2：SseEmitter 超时时间

**同文件**：`WorkflowController.java`

```java
// 修改前
SseEmitter emitter = new SseEmitter(300000L);  // 5 分钟

// 修改后
SseEmitter emitter = new SseEmitter(900000L);  // 15 分钟
```

### 修改 3：部署文档

新建 `backend/DEPLOY.md`，记录完整的手动部署流程、架构图、回滚方法、踩坑记录。

---

## 待执行的修改

### 切换 AI 模型（已批准，未执行）

**后端配置**（服务器 `/home/ecs-assist-user/drinkup/config/application.yaml`）：
```bash
sed -i 's|model: z-ai/glm-4.7|model: deepseek/deepseek-chat-v3-0324|g' /home/ecs-assist-user/drinkup/config/application.yaml
```
改完后需重启 Java 容器。

**AI Agent 配置**：Agent 容器内也需要改模型配置（待定位具体文件）。

---

## 测试结果

- 部署修改 1+2 后，用户测试生成 2 杯酒卡均成功（"精神离职蓝"、"盛夏告别"）
- 聊天流中酒卡正常显示
- 生成时间约 2-3 分钟（2 个风格比 4 个快了很多）

---

## 踩坑总结

| 坑 | 现象 | 原因 | 解决 |
|----|------|------|------|
| join 异常传播 | 历史有数据但聊天没卡片 | 1 个失败导致整个接口报错 | try-catch 包裹 join |
| SSE 超时 | 生成完了但前端收不到 | 5 分钟超时 < 10 分钟生成时间 | 改为 15 分钟 |
| GLM tool calling | AI 把工具调用当文本输出 | 模型 function calling 不稳定 | 换 DeepSeek |
| 前端 timeout 误判 | 以为前端 2 分钟超时是瓶颈 | 实际是连接建立超时，不是流超时 | 无需改前端 |

---

## 架构备忘（后续优化方向）

当前 AI 聊天生成酒卡的完整链路：

```
前端 SSE → Java 后端 SSE 代理 → AI Agent (Python)
    → Agent 调用 generate_cocktail tool
    → Java 后端 /v2/bartender/public
    → 并行: LLM 生成配方 + fal-ai 生成图片 + S3 + 去背景
    → 返回结果给 Agent → Agent 通过 SSE 返回前端
```

**优化思路（已讨论，暂缓）**：让 Agent LLM 直接生成鸡尾酒 JSON，后端只负责图片生成 + 入库，减少一层调用。
