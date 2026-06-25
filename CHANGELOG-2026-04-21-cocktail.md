# 2026-04-21 AI 聊天酒卡生成流程彻底修复

## 现象
用户在聊天里说"生成一杯"，Agent 识别意图调 `generate_cocktail`，前端进入全屏 loading，但**酒卡不返回**——一直 loading 或者回聊天页啥也没有。开喝定制列表里倒是偶尔有数据（说明后端生成成功了），但聊天流没拿到。

## 根因（多个叠加）

### 根因 A：Agent httpx timeout 只有 120 秒
`ai-agent/src/drinkup_agent/tools/drinkup_backend_tools.py` 里 `GenerateCocktailTool` 的 httpx AsyncClient `timeout=120.0`。后端 LLM + fal-ai + S3 + 去背景走完要 2-3 分钟（有时更久），120 秒不够。

**线上 Agent 镜像是 6 个月前的老版本**，`timeout=120`。本地代码虽然改到 300 但没部署。

### 根因 B：前端 SSE timeout 只有 2 分钟
`react-native-sse` 的 `timeout` 参数语义是"**无数据活动**超时"（不是连接建立超时）。Agent 等后端时 SSE 通道长时间没数据 → 2 分钟到了前端自动断。

`aiStore.tsx:273` 设的是 `2 * 60 * 1000`。

### 根因 C：fal-ai 偶发 socket timeout
Fal SDK 内部有自己的 socket timeout（配置里的 30 秒不管用，那只是轮询状态的总时长），遇到网络/服务波动连 job 都没提交上去就 SocketTimeoutException。

fallback 的 glif API **已经永久下线（410 Gone）**，没兜底。

### 根因 D：前端 EVENT_ERROR 不清 isCreating
`aiStore.tsx:311` 的错误处理只清了 `isAiDoing`，**没清 `isCreating`**。`isCreating` 控制酒卡生成全屏 loading，所以一旦报错就永远卡在摇酒壶页面。

## 修复

### Agent（容器内临时改）
```bash
docker exec -u 0 drinkup-agent sh -c \
  'find / -path "*drinkup_backend_tools.py" | head -1 | xargs sed -i "s/timeout=120.0/timeout=600.0/g"'
docker restart drinkup-agent
```
⚠️ 容器被 rm 重建会丢，长期要重打 Agent 镜像。

### 前端
- `frontend/src/store/aiStore.tsx:273` — SSE timeout 2min → 15min
- `frontend/src/store/aiStore.tsx:311-320` — EVENT_ERROR 加 `state.isCreating = false`、弹 Toast、清 aiLoading 消息

### fal-ai / glif
**暂未修**。目前策略：
- 短期：依赖 fal-ai 的稳定性，失败就重试（现在有 Toast 提示了）
- 中期：改后端代码给 Fal SDK 配自定义 OkHttp client 调长 socket timeout，加重试
- 长期：找 glif 替代服务做兜底

## 验证
- 04:34:59 → 04:36:39 完整流程跑通，2 张酒卡（CYBER_WORK 的"解构的特修斯之船" + RANDOM 的"深夜心电图"）全屏展示成功 ✅

## 踩坑
- **Agent 镜像和本地代码不同步** — 本地改 Python 代码不会自动部署，必须重新打镜像。容器里 `sed` 是临时方案，重建即失效
- **`react-native-sse.timeout` 是"无活动超时"，不是连接建立超时** — 官方文档说得很清楚，我之前查代码时搞错了
- **Fal SDK 的 config timeout 仅控制轮询总时长** — 单次 HTTP 请求的 socket timeout 是 SDK 内部默认的，改 config 没用
- **glif API 下线已经半年了没人发现** — 因为 fal-ai 大多时候没问题所以没触发 fallback，失败才暴露

## 待办
1. 重打 Agent 镜像（把 timeout=600 固化进镜像，避免 `docker rm` 丢失）
2. 后端 Fal SDK 调 socket timeout + 加重试
3. 前端代码通过 TestFlight 发新版（让所有用户都用上 15min SSE + 错误处理）
4. 找 fal-ai 的备选服务
