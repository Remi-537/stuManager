# ===== 构建阶段 =====
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build

# 国内 Maven 镜像（阿里云），加速依赖下载；只作用于镜像构建
COPY docker/maven-settings.xml /root/.m2/settings.xml

# 先只拷贝 pom，利用 Docker 层缓存避免每次改代码都重新下载依赖
# go-offline 仅用于预热依赖缓存，个别插件解析失败不应中断构建
COPY pom.xml .
RUN mvn -B -q -DskipTests dependency:go-offline || true

COPY src ./src
RUN mvn -B -q -Dmaven.test.skip=true package

# ===== 运行阶段 =====
FROM eclipse-temurin:17-jre-jammy

ENV TZ=Asia/Shanghai \
    LANG=C.UTF-8 \
    JAVA_OPTS="-XX:MaxRAMPercentage=75 -Duser.timezone=Asia/Shanghai"

RUN apt-get update \
    && apt-get install -y --no-install-recommends curl tzdata \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --gid 10001 app \
    && useradd --uid 10001 --gid app --home-dir /app --shell /usr/sbin/nologin app \
    && mkdir -p /app/uploads /app/logs \
    && chown -R app:app /app

WORKDIR /app

COPY --from=build --chown=app:app /build/target/stuManager-0.0.1.jar /app/app.jar

USER app

EXPOSE 8089

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
