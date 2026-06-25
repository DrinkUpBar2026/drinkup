# 2026-04-21 隔天登录失效修复（第二轮）

## 背景
上一轮修复（BearerTokenSessionIdResolver）让后端支持 `Authorization: Bearer` 读 session ID。curl 测试通过，但用户今早还是被登出。

## 真正根因
**前端 Keychain 里根本没存 token。**

- 登录接口 `/api/auth/login` 只用 `set-cookie` 响应头传 session ID
- React Native 的 fetch 在 iOS 上读不到 `set-cookie`（NSURLSession 把 cookie 拦截到自己的 jar 里，不给 JS）
- `frontend/src/helper/http/index.ts` 里的 `saveToken` 从来没被触发过
- Day 1 能用只是靠 iOS NSURLSession 自己帮忙带 cookie，隔夜 iOS 清了 cookie → Keychain 还是空 → 彻底登出

## 改动

### 后端
1. `UserLoginResp.java` — 新增 `sessionId` 字段
2. `AuthController.java` — 登录成功后把 session ID Base64 编码塞进响应体（和 CookieSerializer 对齐，Bearer resolver 能解码）

### 前端（3 个登录入口全部覆盖）
1. `src/page/login/VerifyPage.tsx` — SMS 登录（旧）
2. `src/page/login/newLogin/NewLoginPage.tsx` — SMS 登录（新）
3. `src/hook/bussiness/useAppleLogin.tsx` — Apple 登录（两个登录页共用）

改动内容：登录成功 (`res.code === 0`) 后，显式 `await saveToken(res.data.sessionId)`。

### 保留
`src/helper/http/index.ts` 里从 set-cookie 读 token 的逻辑不动，作为 Android 的冗余。

## 部署
- 后端：mvn 打包 → Docker 构建 → 替换 `drinkup_new_final`（沿用上次手动部署流程）
- 前端：RN 打新包 / CodePush 下发
- 保留 `drinkup:backup` 镜像用于回滚

## 验证
1. `mvn compile` 通过 ✅（已验证）
2. curl 登录拿 sessionId → 用 Bearer header 访问 `/api/user/profile`
3. App 登录后 console 能看到 `saveToken` 被调、值非空
4. 终极验证：登录 → 隔天开 App → 应保持登录

## 踩坑
- **iOS fetch 拿不到 set-cookie** — 这是 React Native 在 iOS 上的已知限制，不是后端 bug。移动端 token 必须放响应 body，别靠 set-cookie
- **Base64 编解码必须对齐** — Bearer resolver 接到 token 后会尝试 Base64 解码，所以后端塞进响应体的 sessionId 也要 Base64 编码
- **服务器磁盘 100% 满** — 部署前发现根目录被 imgproxy 容器日志吃掉 11GB。`truncate -s 0 /var/lib/docker/containers/<id>/*-json.log` 清空日志即可（容器不重启不影响服务）。后续需要给 imgproxy 配置日志 size/rotate 限制
- **本项目没接 CodePush** — 虽然代码里写了相关逻辑，但没真正启用。前端修复必须通过 TestFlight 发新包，不能"JS 热更"

## 部署结果（2026-04-21 完成）
- 后端线上容器替换为 `drinkup:session-fix` ✅
- curl `api.drinkup.cool/api/auth/login` 响应体包含 `sessionId` 字段 ✅
- iOS 本地 dev 包实测：登录后杀掉 App 重开保持登录 ✅
- 待办：前端发 TestFlight 新包让其他用户也能修复

## 回滚方式
```bash
docker stop drinkup_new_final && docker rm drinkup_new_final
docker run -d --name drinkup_new_final --network shared-network -p 8080:8080 \
  -v /home/ecs-assist-user/drinkup/config:/workspace/config \
  -e OTEL_EXPORTER_OTLP_ENDPOINT=http://tempo:4318/v1/traces \
  -e OTEL_EXPORTER_OTLP_LOG_ENDPOINT=http://tempo:4318/v1/logs \
  --restart unless-stopped drinkup:new --spring.config.location=file:/workspace/config/
docker network disconnect shared-network drinkup_new_final
docker network connect --alias drinkup --alias drinkup_drinkup_1 shared-network drinkup_new_final
```
