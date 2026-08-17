# ============================================================
# FS 统一文件传输平台 服务端镜像（多阶段构建）
# ============================================================
# 构建阶段
FROM maven:3.9-eclipse-temurin-17 AS builder
WORKDIR /build
COPY . .
# 仅构建 fs-service（跳过测试），产物 fs-service.jar
RUN mvn -pl fs/fs-service -am package -DskipTests -q

# 运行阶段
FROM eclipse-temurin:17-jre
WORKDIR /app
LABEL org.opencontainers.image.title="fs-service" \
      org.opencontainers.image.description="FS 统一文件传输平台服务端"

COPY --from=builder /build/fs/fs-service/target/fs-service.jar app.jar

# 最小化运行用户
RUN groupadd -r fs && useradd -r -g fs fs \
    && mkdir -p /data/chunks /data/merged && chown -R fs:fs /data
USER fs

EXPOSE 8082
ENV SPRING_PROFILES_ACTIVE=prod \
    JAVA_OPTS="-Xms512m -Xmx1024m"

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
