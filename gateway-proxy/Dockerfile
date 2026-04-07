# 构建阶段
FROM --platform=$BUILDPLATFORM golang:1.21-alpine AS builder

ARG TARGETPLATFORM
ARG BUILDPLATFORM
ARG TARGETOS
ARG TARGETARCH

WORKDIR /app

# 复制依赖文件并下载
COPY go.mod ./
RUN go mod download

# 复制源码
COPY . .

# 生成 go.sum 并构建
RUN go mod tidy

# 交叉编译
RUN CGO_ENABLED=0 GOOS=${TARGETOS} GOARCH=${TARGETARCH} go build -ldflags="-w -s" -o gateway ./cmd/main.go

# 运行阶段 - 使用跨平台基础镜像
FROM --platform=$TARGETPLATFORM alpine:3.19

RUN apk --no-cache add ca-certificates tzdata && \
    cp /usr/share/zoneinfo/Asia/Shanghai /etc/localtime && \
    echo "Asia/Shanghai" > /etc/timezone

WORKDIR /app

COPY --from=builder /app/gateway .
COPY config/config.yaml ./config/

EXPOSE 8080

CMD ["./gateway"]
