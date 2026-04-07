# 构建阶段 - 使用支持多架构的镜像（兼容 ARM64/M芯片）
FROM maven:3.9-eclipse-temurin-17 AS builder

WORKDIR /app

# 复制 pom.xml 和源码
COPY pom.xml .
COPY src ./src

# 直接构建（跳过单独的依赖下载步骤）
RUN mvn package -DskipTests -B

# 运行阶段 - 使用支持多架构的镜像
FROM eclipse-temurin:17-jre

ENV TZ=Asia/Shanghai
RUN ln -snf /usr/share/zoneinfo/$TZ /etc/localtime && echo $TZ > /etc/timezone

WORKDIR /app

COPY --from=builder /app/target/*.jar app.jar

EXPOSE 9000

ENTRYPOINT ["java", "-jar", "app.jar"]
