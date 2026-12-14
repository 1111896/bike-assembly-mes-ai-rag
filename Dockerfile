# ============================================================
# 后端 bike-assembly-server 多阶段构建
# 构建：maven:3.9 + Temurin 17
# 运行：Temurin 17 JRE（含 curl 供容器健康检查）
# ============================================================
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app

# 复制源码并打包（测试由 CI 阶段执行）。使用 BuildKit Maven 缓存，
# 避免 dependency:go-offline 预取插件和可选依赖时长时间阻塞镜像构建。
COPY . .
ARG MAVEN_MIRROR_URL
RUN --mount=type=cache,id=mes-maven-repository,target=/root/.m2 \
    if [ -n "$MAVEN_MIRROR_URL" ]; then \
      printf '<settings><mirrors><mirror><id>build-mirror</id><mirrorOf>*</mirrorOf><url>%s</url></mirror></mirrors></settings>\n' "$MAVEN_MIRROR_URL" > /tmp/maven-settings.xml; \
      mvn -s /tmp/maven-settings.xml -B -ntp package -Dmaven.test.skip=true -pl bike-assembly-server -am; \
    else \
      mvn -B -ntp package -Dmaven.test.skip=true -pl bike-assembly-server -am; \
    fi

FROM eclipse-temurin:17-jre-jammy
WORKDIR /app
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*
COPY --from=build /app/bike-assembly-server/target/bike-assembly-server-*.jar /app/app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
