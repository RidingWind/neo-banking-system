# ============================================================
# CRYPTO 加密与密钥管理平台 - 通用服务镜像（多阶段构建）
# 通过 ARG SERVICE 指定要打包的服务：
#   docker build --build-arg SERVICE=crypto-service -f crypto-service.Dockerfile .
# 支持的 SERVICE：crypto-service / key-service / cert-service /
#                 compliance / audit-sign-service / four-power-control / crypto-ops
# ============================================================
# 构建阶段
FROM maven:3.9-eclipse-temurin-17 AS builder
ARG SERVICE=crypto-service
WORKDIR /build
COPY . .
RUN mvn -pl crypto/${SERVICE} -am package -DskipTests -q

# 运行阶段
FROM eclipse-temurin:17-jre
ARG SERVICE=crypto-service
WORKDIR /app
LABEL org.opencontainers.image.title="${SERVICE}" \
      org.opencontainers.image.description="CRYPTO 平台子服务"

COPY --from=builder /build/crypto/${SERVICE}/target/*.jar app.jar

RUN groupadd -r crypto && useradd -r -g crypto crypto
USER crypto

ENV SPRING_PROFILES_ACTIVE=prod \
    JAVA_OPTS="-Xms512m -Xmx1024m"

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
