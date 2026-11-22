# ========== 后端构建 ==========
FROM maven:3.9-eclipse-temurin-17 AS api-build
WORKDIR /build
COPY maven-settings.xml /root/.m2/settings.xml
COPY pom.xml .
RUN mvn -B -q -DskipTests dependency:go-offline || true
COPY src ./src
RUN mvn -B -q -Dmaven.test.skip=true package

# ========== 后端运行 ==========
FROM eclipse-temurin:17-jre-jammy AS api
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
COPY --from=api-build --chown=app:app /build/target/stuManager-0.0.1.jar /app/app.jar
USER app
EXPOSE 8089
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]

# ========== 前端构建 ==========
FROM node:24-alpine AS web-build
WORKDIR /build
COPY stuManager/package.json stuManager/package-lock.json ./
RUN npm ci
COPY stuManager/ ./
RUN npm run build

# ========== 前端运行（静态资源 + /api 反向代理）==========
FROM nginx:1.31.8-alpine AS web
COPY --from=web-build /build/dist/ /usr/share/nginx/html/
COPY web.conf /etc/nginx/conf.d/default.conf
EXPOSE 80
