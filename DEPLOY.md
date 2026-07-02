# 开喝后端 · 部署手册（自包含 · 唯一真源）

> ⚠️ 部署后端**只看这一份**，别再翻旧 handover / 重新推导。
> 关联记忆：`project_backend_redeploy_recipe`、`project_152_cutover_config_drift`、`project_deploy_access_topology`。
> 最后核对：2026-06-30。**动手前先 `docker ps` 以线上真实容器名/镜像为准。**

---

## 0. 现状速查（2026-06-30）
- **生产主机 = 152**：阿里云实例 `i-bp12yf6qgqeinzqupecn`，内网 `10.30.189.152`，无公网 IP。127 是回滚备机（旧代码/旧容器还跑着）。
- **容器**：Java 后端 = **`drinkup-backend`**(8080)；AI agent = `drinkup-agent`(8001)；`imgproxy_imgproxy_1`；`drinkup-image-app`(去背景，unhealthy 但已停用、不管)。
- **配置**：挂载 host `/home/ecs-assist-user/drinkup/config` → 容器 `/workspace/config`。DB/模型(seed)/fal key 都在这份 `application.yaml` 里。
- **外部依赖**：RDS MySQL `rm-bp182594gn43hf9fo...:3306`、Redis `r-bp1hbvh3d2gpt5rrwc...`、OSS `drinkup-prod-bucket`、OpenRouter。
- **agent → 后端**靠容器名 `drinkup-backend`（agent env `DRINKUP_BACKEND_URL=http://drinkup-backend:8080`）。★容器名**绝不能带下划线**（新版 Tomcat 拒 Host 头下划线 → 生成酒单 400）。

## 1. 怎么连服务器
阿里云控制台 → ECS → 实例 152 → 「远程连接 / Workbench」→ 网页终端。**没有本地 SSH/VPN**（内网 IP 直连不了）。Leslie 在 Workbench 里跑给她的可复制命令。

---

## 2. 先判断：改配置 还是 改代码？（决定要不要重打镜像）

| 改的东西 | 要重打镜像吗 | 怎么做 |
|---|---|---|
| **只改配置**（application.yaml 里的模型 / key / 超时 / 缓存等） | ❌ 不用 | 见 §3（改挂载 yaml + restart） |
| **改 Java 代码**（如加接口、加 `.cacheControl`） | ✅ 要 | 见 §4（Java 编译型，没法在服务器"加条命令"生效） |

---

## 3. 只改配置（不重打镜像）
```bash
vi /home/ecs-assist-user/drinkup/config/application.yaml   # 改模型/key 等
docker restart drinkup-backend                              # 配置是挂载的，重启即重读
sleep 30 && curl -s -o /dev/null -w "%{http_code}\n" http://localhost:8080/api/workflow/stock-quota   # 期望 401
```
（例：把某模型改 `bytedance-seed/seed-2.0-lite`、补 `image.fal.api-key` 都走这条。）

---

## 4. 改 Java 代码（重打镜像 + 换容器）

### 4.0 ★先侦查（别改错源码目录，否则会把线上功能 rebuild 回退）
```bash
docker ps --format 'table {{.Names}}\t{{.Image}}\t{{.Status}}' | grep -iE 'drink|NAME'   # 看容器名 + 当前镜像 tag
ls -d /root/drinkup* /drinkup* 2>/dev/null                                                # 服务器上的后端源码目录
# 找到与「正在跑的镜像」对应的那份源码(通常是上次部署解压的 /root/drinkup-release-*)。不确定就问 Leslie 贴 docker ps + ls 结果。
```

### 4.1 代码怎么弄到服务器（★服务器连不上 GitHub，不能 git pull！）
两条路，二选一：
- **小改（几行）**：直接在服务器上原地改那个 `.java` 文件（`vi` 或 python 精确替换 + assert 校验，别大段粘贴）。源码就在上面 ls 出的目录里。
- **大改**：本地 `git archive <分支> | gzip > code.tar.gz` → 用 **Workbench「文件管理」上传**（落在 `/`，不是 `/root`）→ 服务器 `tar xzf` 解压到源码目录。

### 4.2 打 jar（★服务器没装 mvn，用 docker maven 容器）
```bash
cd <源码根目录>   # 含 pom.xml 那层
docker run --rm -v "$PWD":/app -w /app -v /root/.m2:/root/.m2 \
  docker.1ms.run/maven:3.9-eclipse-temurin-21 mvn -DskipTests clean package
# ↑ pom 绑了 spring-boot:build-image,容器内无 docker 会报 BUILD FAILURE,但 jar 在 repackage 后已生成(~196M),可忽略那步
ls -lh target/*.jar
```

### 4.3 打镜像
```bash
# 若目录没有 Dockerfile 就建一个 3 行的:
cat > Dockerfile <<'EOF'
FROM eclipse-temurin:21-jre-alpine
COPY target/drinkup-0.0.2.jar /app/app.jar
ENTRYPOINT ["java","-jar","/app/app.jar"]
EOF
docker build -t drinkup:$(date +%Y%m%d-%H%M) .   # 记下这个 tag，下一步要用
```

### 4.4 换容器（★必照，漏一项今天的修复全回退）
```bash
TAG=drinkup:<上一步的tag>
docker rm drinkup-backend-old 2>/dev/null
docker stop drinkup-backend
docker rename drinkup-backend drinkup-backend-old        # 留着回滚
docker run -d --name drinkup-backend \
  --network shared-network --restart unless-stopped -p 8080:8080 \
  -v /home/ecs-assist-user/drinkup/logs:/workspace/logs \
  -v /home/ecs-assist-user/drinkup/config:/workspace/config \
  --env-file /root/drinkup-java.env \
  -e SPRING_CONFIG_ADDITIONAL_LOCATION=optional:file:/workspace/config/ \
  "$TAG" --spring.config.location=file:/workspace/config/
```
- ★★ **必带 `SPRING_CONFIG_ADDITIONAL_LOCATION` + 挂载 `/workspace/config`**，否则 `APPLICATION FAILED TO START(DataSource url 未配)`。
- ★ **容器名保持 `drinkup-backend`**（无下划线；agent 靠它找后端）。
- yaml 改动(seed/fal key)在挂载 config 里，**重打镜像不会丢**。
- `/root/drinkup-java.env` 是从旧容器导出的环境变量(含 OTEL 关闭项)；没了就 `docker inspect drinkup-backend-old --format '{{range .Config.Env}}{{println .}}{{end}}' > /root/drinkup-java.env`。

### 4.5 验证
```bash
sleep 30
docker logs --tail 40 drinkup-backend 2>&1 | grep -iE "Started Drinkup|APPLICATION FAILED"
curl -s -o /dev/null -w "stock-quota=%{http_code}\n" http://localhost:8080/api/workflow/stock-quota   # 期望 401
```
看到 `Started Drinkup...` + `401` = 成功。再顺手真机/curl 验一下「生成、识别」没回退。

### 4.6 回滚
```bash
docker rm -f drinkup-backend && docker rename drinkup-backend-old drinkup-backend && docker start drinkup-backend
```

---

## 5. 踩坑（省下次时间）
- ❌ **别 `git pull`**：服务器连不上 GitHub（curl 28 超时）。代码靠 tar.gz 上传 或 原地改。
- ❌ **别 `mvn`**：服务器没装。用 docker maven 容器。
- ★ **容器名下划线 → 生成酒单 400**（Tomcat 拒 Host 头下划线）。永远用 `drinkup-backend`。
- ★ **改错源码目录 → rebuild 把已上线功能退回**。§4.0 先对齐"正在跑的镜像"对应的源码。
- **不能直接 `java -jar` 跑**：不在 Docker 网络里连不上 Redis → 全员登录过期。必须容器方式。
- **磁盘**：根分区曾被容器 json 日志撑满 → 部署前 `df -h`；满了 `truncate -s 0 /var/lib/docker/containers/*/*-json.log`。日志上限已在 `/etc/docker/daemon.json` 设 `max-size:50m/max-file:3`。
- 只改模型/key 别重打镜像（见 §3）。
- ★★ **别把「建镜像」和「换容器」整段一起跑**（2026-07-01 踩：build 失败但后面 `docker stop drinkup-backend` 照跑 → 后端被停、新容器又没镜像起不来 → 线上直接断）。铁律：**先单独 `docker build` 确认 `Successfully built` → 再单独跑换容器**。Bash 不会因前一条失败而停，整段跑=一步错步步错。
- ★ **Workbench 上传的 jar 落在 `/`（根目录），不是你 cd 的子目录** → build 前先 `mv /drinkup-0.0.2.jar <构建目录>/`，并 `md5sum` 核对没传坏（本地 `md5`/服务器 `md5sum`）。
- ★ **换容器的 `docker run` 必须用「本地已存在」的镜像 tag**（先 `docker build` 建好）。若 tag 不存在，`docker run` 会去 dockerhub 拉取 → 服务器连不上外网 → `context deadline exceeded` → 后端起不来。**恢复**：`docker rm -f drinkup-backend; docker run ... drinkup:release-<现有镜像> ...`（用还在的旧镜像先把后端救起来）。

## 6. Agent（Python）

### 6.0 现状（2026-07-01）
- **正在跑的镜像 = `drinkup-agent:release-20260701-mem`**（不是老的 `release-20260629`！）。它是在 `release-20260629` 基础上 overlay 打的，多带了「mem0 记忆用阿里云百炼」的代码修复（见 §6.3）。**基础镜像仍是 `release-20260629`**，下次官方重打完整镜像务必把这处代码改动带上（改动在仓库 `ai-agent/src/drinkup_agent/tools/mem0_tools.py` 的 milvus 分支 config，新增了 `llm` 块）。
- 起法：`docker run -d --name drinkup-agent --env-file /root/drinkup-agent.env --network shared-network -p 8001:8001 --restart unless-stopped drinkup-agent:release-20260701-mem`
- env 文件 `/root/drinkup-agent.env`（备份 `.bak-before-bailian`）。`DRINKUP_BACKEND_URL` 必须 = `http://drinkup-backend:8080`。

### 6.1 记忆（mem0）相关配置（★别再丢）
记忆功能靠这几个 env（切服务器时最容易漏掉 → 开醺就"不记得用户"+聊天偶尔报错）：
- `MEMORY_ENABLED=true` ← **总开关，缺了记忆工具根本不挂载**（默认 false）。
- `MEM0_EMBEDDING_BASE_URL=https://llm-g9ef4dxo6x8o2ka9.cn-beijing.maas.aliyuncs.com/compatible-mode/v1`（阿里云百炼 OpenAI 兼容地址，国内稳、不被墙）
- `MEM0_EMBEDDING_MODEL=text-embedding-v2`（1536 维，与 Milvus `mem0` collection 对齐；**换维度会 dim 不匹配**）
- `MEM0_LLM_MODEL=qwen-plus`（mem0 提炼事实用的聊天模型；不设会默认 gpt-4o-mini→百炼不认 OpenAI 模型名→报错）
- `MEM0_EMBEDDING_API_KEY=<百炼 key，在 env 文件里，勿写进仓库>`
- Milvus 在独立主机 `123.57.249.149:19530`（记忆数据存这，不是 mem0 云）。
- 背景/根因/踩坑全貌见记忆 `project_ai_memory_feature`。

### 6.2 只改 env（不改代码）
改 `/root/drinkup-agent.env` 后 **必须重建容器**（`--env-file` 只在 `docker run` 时读一次，`docker restart` 不重读！这点踩过）：
```bash
docker rm -f drinkup-agent-old 2>/dev/null
docker stop drinkup-agent && docker rename drinkup-agent drinkup-agent-old
docker run -d --name drinkup-agent --env-file /root/drinkup-agent.env \
  --network shared-network -p 8001:8001 --restart unless-stopped \
  drinkup-agent:release-20260701-mem
sleep 4 && docker exec drinkup-agent sh -c 'echo $MEM0_EMBEDDING_BASE_URL; echo $MEMORY_ENABLED'
curl -s localhost:8001/health && echo
```
判据：`docker inspect drinkup-agent --format '{{.Config.Image}}'` 和 `docker exec ... env` 要显示新值；**agent 日志若还打旧地址（如 onechats）就是容器没换成**。

### 6.3 改 agent 代码（overlay 重打，★服务器连不上 PyPI 不能装包）
不改依赖、只改 `.py`，用 overlay（`FROM 现镜像 + COPY 改后的文件`），无需 PyPI：
```bash
mkdir -p /root/agent-overlay && cd /root/agent-overlay
SRC=$(docker exec drinkup-agent python -c "import drinkup_agent.<模块路径> as m; print(m.__file__)")
docker cp "drinkup-agent:$SRC" ./$(basename "$SRC")
# 在本地精确改这个文件（python 字符串替换 + assert 原文存在 + py_compile 校验，别大段粘贴）
printf 'FROM drinkup-agent:release-20260629\nUSER root\nCOPY %s %s\nUSER appuser\n' "$(basename "$SRC")" "$SRC" > Dockerfile
docker build -t drinkup-agent:release-$(date +%Y%m%d)-x .
# 再按 §6.2 用新 tag 换容器
```
说明：agent 代码是装进容器 venv 的（`/opt/venv/lib/python3.12/site-packages/drinkup_agent/…`），不是普通源码目录，所以只能盖文件重打。`PYTHONDONTWRITEBYTECODE=1` 已设，无 .pyc 缓存、新 .py 直接生效。

### 6.4 回滚
```bash
docker rm -f drinkup-agent && docker rename drinkup-agent-old drinkup-agent && docker start drinkup-agent
```
