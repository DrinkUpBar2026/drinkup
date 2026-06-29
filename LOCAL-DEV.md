# 本地后端 · 起与连(真机/模拟器)

> 本地后端跟线上完全隔离,用于改动验证。这份文档解决两件事:**怎么把本地后端起起来** + **怎么让真机/模拟器连上它**。
> 反复踩的坑(IP 变、VPN、没数据)都在最后的排查清单里。

---

## 一、起本地后端(在 `backend/` 目录下)

### 1. 起依赖容器(MariaDB / Redis / ES + Milvus 等)
```bash
open -a Docker                                   # 先确保 Docker Desktop 在跑
cd backend
docker compose -f compose-local.yml up -d        # 起 MariaDB(3307)/Redis(6380)/ES(9200)
docker ps                                        # 确认都 Up
```
- MariaDB → `localhost:3307`(user `test`/`test`,库 `drinkup`)
- Redis → `localhost:6380`
- Elasticsearch → `localhost:9200`

### 2. 起 Java 后端(8080)
```bash
cd backend
mvn -o spring-boot:run            # 约 15s 起好;或 ./mvnw spring-boot:run
```
后台跑 + 写日志:
```bash
nohup mvn -o spring-boot:run >/tmp/drinkup-backend-local.log 2>&1 &
```

### 3. 冒烟自测(本机)
```bash
curl -i http://127.0.0.1:8080/api/user/profile   # 期望 HTTP 401(说明后端活着)
```
> 401 是正常的(没带 token),代表后端在工作。

### 改了 `config/application.yaml` 后要**重启后端**才生效:
```bash
lsof -nP -iTCP:8080 -sTCP:LISTEN          # 找到占 8080 的 java PID
kill <java_pid>                           # 连同父 mvn 一起停,再重新 mvn -o spring-boot:run
```

---

## 二、让真机/模拟器连上本机后端

后端默认监听 `*:8080`,所以**设备只要能到达"这台 Mac 的局域网 IP",就能连**。

### 1. 查 Mac 当前局域网 IP
```bash
ipconfig getifaddr en0      # 例:10.100.101.164(公司)、192.168.x(家)——换网络会变!
```
> ⚠️ 别用 `10.251.1.x` / `198.18.x`(VPN 虚拟网卡)、`169.254.x`(link-local)。只用 `en0` 这个。

### 2. 改前端 HOST
文件:`frontend/src/helper/http/index.ts`
```ts
export const HOST = 'http://<上一步的IP>:8080'; // 本地联调（勿提交）
```
- **真机** → 用 Mac 的 en0 IP(如 `http://10.100.101.164:8080`)
- **模拟器** → 可直接用 `http://localhost:8080`(模拟器跑在 Mac 上,走本机回环,**不受 WiFi/VPN 影响,最省事**)

### 3. 让改动生效
- 改的是 JS,不用重 build:**真机摇一摇 → Reload**;**模拟器按 `⌘R`**。
- Metro 没连上就重新 build 一次。

### 4. 设备侧前提(真机)
- 手机和 Mac **连同一个 WiFi**。
- **手机关 VPN**、**Mac 也关 VPN**(全局 VPN 会把本地流量甩到国外,设备就到不了本机 IP)。

---

## 三、「真机没数据」60 秒排查清单
按顺序查,基本能定位:

| # | 查什么 | 命令 / 操作 | 期望 |
|---|---|---|---|
| 1 | 后端起没起 | `lsof -nP -iTCP:8080 -sTCP:LISTEN` | 有 java LISTEN |
| 2 | Mac 当前 IP | `ipconfig getifaddr en0` | 记下这个值 |
| 3 | HOST 填的对不对 | 看 `frontend/src/helper/http/index.ts` | = 第 2 步的 IP |
| 4 | 改了 HOST 没刷 | 手机 Reload / 模拟器 `⌘R` | — |
| 5 | VPN | 手机浏览器开 ipapi.co 看公网 IP | 应是国内 IP,不是国外 |
| 6 | 同 WiFi | 手机 WiFi = Mac WiFi | 一致 |

最常见两个原因:**① 换了网络 Mac IP 变了,HOST 没跟着改;② VPN 开着。**

---

## 四、⚠️ 上线/提交前必做
`HOST` 平时填的是本机 IP(`勿提交`)。**提交/打包发布前,切回线上**:
```ts
export const HOST = 'https://api.drinkup.cool';
```

---

## 附:本地数据 / schema / 图片 等更细的坑
见记忆 `project_local_backend_env.md`(灌真数据流程、schema 漂移 ALTER、图片走 OSS 的改法等)。
