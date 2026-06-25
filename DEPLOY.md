# DrinkUp 后端部署操作手册

## 一、架构总览

```
用户请求 → ALB 负载均衡 (api.drinkup.cool / 114.215.210.32)
         → 阿里云 ECS (内网 10.30.189.152，无公网IP)
         → Docker 容器 (shared-network 网络)
              ├── drinkup_new_final (后端 Java，端口 8080)
              ├── drinkup-agent (AI Agent Python，端口 8001)
              ├── drinkup-image-app (图片服务，端口 8000)
              └── imgproxy_imgproxy_1 (图片代理，端口 8180)

外部依赖：
  ├── Redis: r-bp1hbvh3d2gpt5rrwc.redis.rds.aliyuncs.com:6379 (阿里云托管)
  ├── MySQL: rm-bp182594gn43hf9fo.rwlb.rds.aliyuncs.com:3306 (阿里云 RDS)
  ├── AI 模型: OpenRouter (openrouter.ai) / 智谱 GLM
  └── OSS 存储: 阿里云 OSS (drinkup-prod-bucket)
```

## 二、手动部署完整流程

### 前提条件
- 已通过阿里云网页终端登录到 ECS 服务器
- 服务器上已安装 JDK 21、Maven、Docker

### 步骤 1：拉取最新代码

```bash
cd ~/drinkup
git pull origin dev
```

如果是第一次，需要先 clone：
```bash
cd ~
git clone https://github.com/DrinkUpBar/drinkup.git
cd drinkup
git checkout dev
```

### 步骤 2：打包 jar

```bash
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
mvn clean package -DskipTests -Dspring-boot.build-image.skip=true
```

关键参数说明：
- `-DskipTests`：跳过测试（服务器上没有完整测试环境）
- `-Dspring-boot.build-image.skip=true`：跳过 Spring Boot 自带的 Docker 镜像构建（服务器连不上 Docker Hub）

打包完成后 jar 文件在：`~/drinkup/target/drinkup-0.0.2.jar`

### 步骤 3：构建 Docker 镜像

确保 Dockerfile 存在：
```bash
cat > ~/drinkup/Dockerfile << 'EOF'
FROM eclipse-temurin:21-jre-alpine
COPY target/drinkup-0.0.2.jar /app/app.jar
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
EOF
```

构建镜像：
```bash
docker build -t drinkup:new ~/drinkup/
```

如果拉不到基础镜像（连不上 Docker Hub），先配置国内镜像加速：
```bash
mkdir -p /etc/docker
cat > /etc/docker/daemon.json << 'EOF'
{
  "registry-mirrors": ["https://docker.1ms.run"]
}
EOF
systemctl restart docker
docker build -t drinkup:new ~/drinkup/
```

### 步骤 4：替换线上容器

```bash
# 停旧容器
docker stop drinkup_new_final

# 删掉旧容器（名字要复用）
docker rm drinkup_new_final

# 启动新容器
docker run -d \
  --name drinkup_new_final \
  --network shared-network \
  -p 8080:8080 \
  -v /home/ecs-assist-user/drinkup/config:/workspace/config \
  -e OTEL_SDK_DISABLED=true \
  -e OTEL_TRACES_EXPORTER=none \
  -e OTEL_LOGS_EXPORTER=none \
  -e OTEL_METRICS_EXPORTER=none \
  -e OTEL_EXPORTER_OTLP_ENDPOINT=http://127.0.0.1:4318 \
  -e OTEL_EXPORTER_OTLP_LOG_ENDPOINT=http://127.0.0.1:4318/v1/logs \
  -e MANAGEMENT_OTLP_TRACING_EXPORT_ENABLED=false \
  -e MANAGEMENT_OTLP_LOGGING_EXPORT_ENABLED=false \
  -e MANAGEMENT_OTLP_METRICS_EXPORT_ENABLED=false \
  -e MANAGEMENT_LOGGING_EXPORT_ENABLED=false \
  -e MANAGEMENT_TRACING_SAMPLING_PROBABILITY=0 \
  --restart unless-stopped \
  drinkup:new \
  --spring.config.location=file:/workspace/config/
```

### 步骤 5：添加网络别名（重要！）

AI Agent 通过容器名访问后端，必须加别名：
```bash
docker network disconnect shared-network drinkup_new_final
docker network connect --alias drinkup --alias drinkup_drinkup_1 shared-network drinkup_new_final
```

### 步骤 6：验证

```bash
# 检查容器状态
docker ps

# 检查日志
docker logs drinkup_new_final --tail 20

# 测试接口
curl http://localhost:8080/api/user/profile -H "Cookie: SESSION=<有效session>"
```

## 三、回滚操作

```bash
docker stop drinkup_new_final && docker start drinkup_drinkup_1
```

## 四、踩坑记录

### 坑 1：不能用 java -jar 直接跑
现象：直接跑 jar，所有用户登录过期
原因：不在 Docker 网络里，连不上 Redis
解决：必须用 Docker 容器方式运行

### 坑 2：JDK vs JRE
现象：编译报错 `release version 21 not supported`
原因：只装了 JRE 没装 JDK
解决：`apt install -y openjdk-21-jdk` 并设置 JAVA_HOME

### 坑 3：Docker Hub 连不上
现象：拉取基础镜像超时
原因：国内网络限制
解决：配置镜像加速 `docker.1ms.run`

### 坑 4：容器名变了导致服务找不到
现象：AI Agent 报 `name resolution` 错误
原因：新容器名和旧容器名不同
解决：`docker network connect --alias drinkup_drinkup_1` 加别名

### 坑 5：配置文件路径
现象：启动报 `FileNotFoundException: logback-spring.xml`
原因：配置文件没挂载到正确路径
解决：`-v /home/ecs-assist-user/drinkup/config:/workspace/config`

### 坑 6：Spring Boot build-image
现象：打包时自动触发 Docker 镜像构建，超时失败
原因：pom.xml 配了 build-image
解决：加 `-Dspring-boot.build-image.skip=true`

### 坑 7：Session ID 的 Base64 编码
现象：Authorization header 认证失败
原因：前端传的 session ID 是 Base64 编码的，后端没解码就去 Redis 查
解决：BearerTokenSessionIdResolver 里加 Base64 解码逻辑

## 五、常用命令速查

```bash
# 容器管理
docker ps -a                          # 查看所有容器
docker logs -f 容器名                  # 实时查看日志
docker logs 容器名 --tail 50           # 查看最后 50 行日志
docker stats --no-stream              # 查看资源使用
docker network inspect shared-network  # 查看网络
docker exec -it 容器名 sh             # 进入容器

# Redis 查 session
redis-cli -h r-bp1hbvh3d2gpt5rrwc.redis.rds.aliyuncs.com \
  -p 6379 --user r-bp1hbvh3d2gpt5rrwc -a drinkup_2025 \
  keys "spring:session:sessions:*"

# Git
git checkout dev
git pull origin dev
git status
git diff
```

## 六、CI/CD 待修复

当前自动部署不可用：
- 镜像仓库 `registry.fjhdream.lol` 域名失效
- self-hosted runner DNS 有问题

修复方案：换成阿里云 ACR，更新 GitHub Secrets
