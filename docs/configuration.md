# 配置文件说明

> **Prompt 要求**：每个子项目包含 Dockerfile，支持跨平台（ARM + X86），前端端口 8081。
>
> **模块对应**：
> - gateway-proxy → 同学A（黄豪杰）
> - backend-auth → 同学B（黄岐均）
> - backend-console + frontend-admin → 同学C（吴姝）

## 目录

- [gateway-proxy 配置（同学A）](#gateway-proxy-配置同学a)
- [backend-auth 配置（同学B）](#backend-auth-配置同学b)
- [backend-console 配置（同学C）](#backend-console-配置同学c)
- [frontend-admin 配置（同学C）](#frontend-admin-配置同学c)

---

## gateway-proxy 配置（同学A）

配置文件位置：`gateway-proxy/config/config.yaml`

### 完整配置示例

```yaml
# 服务器配置
server:
  port: 8080                    # 网关监听端口

# 认证中心配置
auth:
  center_url: "http://backend-auth:9000"                      # 认证中心地址
  jwt_public_key_url: "http://backend-auth:9000/.well-known/jwks.json"  # JWKS 端点

# 控制台配置
console:
  url: "http://backend-console:9001"   # 控制台后端地址，用于策略同步和日志上报

# Redis 配置
redis:
  addr: "redis:6379"            # Redis 地址
  password: ""                  # Redis 密码（可选）
  db: 0                         # Redis 数据库编号

# 应用路由配置
applications:
  - name: "demo-app"            # 应用唯一标识
    path_prefix: "/demo"        # 路径前缀匹配
    upstream: "http://demo-app:8082"  # 后端服务地址
  - name: "api-service"
    host: "api.example.com"     # 基于 Host 头匹配
    upstream: "http://api-service:8083"
  - name: "admin-panel"
    path_prefix: "/admin"
    host: "admin.example.com"   # 可同时配置 path_prefix 和 host
    upstream: "http://admin:8084"

# 限流配置
rate_limit:
  enabled: true                 # 是否启用限流
  requests_per_second: 100      # 每秒允许的请求数
  burst: 200                    # 突发请求容量
```

### 配置项详解

#### server

| 配置项 | 类型 | 默认值 | 说明 |
|--------|------|--------|------|
| port | int | 8080 | 网关 HTTP 监听端口 |

#### auth

| 配置项 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| center_url | string | 是 | 认证中心基础 URL，用于未认证请求重定向 |
| jwt_public_key_url | string | 是 | JWKS 端点 URL，用于获取 JWT 验证公钥 |

#### console

| 配置项 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| url | string | 是 | 控制台后端 URL，用于获取策略配置和上报审计日志 |

#### redis

| 配置项 | 类型 | 默认值 | 说明 |
|--------|------|--------|------|
| addr | string | localhost:6379 | Redis 服务器地址 |
| password | string | "" | Redis 认证密码 |
| db | int | 0 | Redis 数据库编号 |

#### applications

每个应用配置项：

| 配置项 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| name | string | 是 | 应用唯一标识，用于策略匹配和日志记录 |
| path_prefix | string | 否* | 路径前缀，如 `/api`，请求路径以此开头则匹配 |
| host | string | 否* | Host 头匹配，如 `api.example.com` |
| upstream | string | 是 | 后端服务地址，支持 HTTP/HTTPS |

> *注：path_prefix 和 host 至少配置一个

#### rate_limit

| 配置项 | 类型 | 默认值 | 说明 |
|--------|------|--------|------|
| enabled | bool | false | 是否启用限流 |
| requests_per_second | int | 100 | 令牌桶填充速率（每秒） |
| burst | int | 200 | 令牌桶容量（突发请求上限） |

### 环境变量覆盖

支持通过环境变量覆盖配置：

| 环境变量 | 对应配置 |
|----------|----------|
| AUTH_CENTER_URL | auth.center_url |
| CONSOLE_URL | console.url |
| REDIS_ADDR | redis.addr |

---

## backend-auth 配置（同学B）

配置文件位置：`backend-auth/src/main/resources/application.yml`

### 完整配置示例

```yaml
server:
  port: 9000                    # 服务端口

spring:
  datasource:
    url: jdbc:mysql://mysql:3306/zerotrust_auth?useSSL=false&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true
    username: root
    password: root123456
    driver-class-name: com.mysql.cj.jdbc.Driver
    hikari:                     # 连接池配置
      maximum-pool-size: 20     # 最大连接数
      minimum-idle: 5           # 最小空闲连接
      idle-timeout: 300000      # 空闲超时（毫秒）
      connection-timeout: 20000 # 连接超时（毫秒）
  
  jpa:
    hibernate:
      ddl-auto: update          # 自动更新表结构
    show-sql: false             # 是否打印 SQL
  
  data:
    redis:
      host: redis               # Redis 主机
      port: 6379                # Redis 端口
      password:                 # Redis 密码（可选）
      lettuce:
        pool:
          max-active: 20        # 最大活跃连接
          max-idle: 10          # 最大空闲连接

# JWT 配置
jwt:
  access-token-expiration: 3600      # Access Token 有效期（秒）
  refresh-token-expiration: 604800   # Refresh Token 有效期（秒）
  issuer: zerotrust-auth-center      # Token 签发者

# OAuth2 配置
oauth2:
  authorization-code-expiration: 300  # 授权码有效期（秒）
```

### 配置项详解

#### JWT 配置

| 配置项 | 类型 | 默认值 | 说明 |
|--------|------|--------|------|
| access-token-expiration | long | 3600 | Access Token 有效期，单位秒 |
| refresh-token-expiration | long | 604800 | Refresh Token 有效期，单位秒（默认7天） |
| issuer | string | zerotrust-auth-center | JWT 签发者标识，会写入 Token 的 iss 字段 |

#### 数据库连接池

| 配置项 | 类型 | 默认值 | 说明 |
|--------|------|--------|------|
| maximum-pool-size | int | 10 | 连接池最大连接数 |
| minimum-idle | int | 5 | 最小空闲连接数 |
| idle-timeout | long | 600000 | 空闲连接超时时间（毫秒） |
| connection-timeout | long | 30000 | 获取连接超时时间（毫秒） |

### 环境变量覆盖

| 环境变量 | 说明 |
|----------|------|
| SPRING_DATASOURCE_URL | 数据库连接 URL |
| SPRING_DATASOURCE_USERNAME | 数据库用户名 |
| SPRING_DATASOURCE_PASSWORD | 数据库密码 |
| SPRING_DATA_REDIS_HOST | Redis 主机 |
| SPRING_DATA_REDIS_PORT | Redis 端口 |
| JWT_ACCESS_TOKEN_EXPIRATION | Access Token 有效期 |
| JWT_ISSUER | JWT 签发者 |

---

## backend-console 配置（同学C）

配置文件位置：`backend-console/src/main/resources/application.yml`

### 完整配置示例

```yaml
server:
  port: 9001

spring:
  datasource:
    url: jdbc:mysql://mysql:3306/zerotrust_console?useSSL=false&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true&createDatabaseIfNotExist=true
    username: root
    password: root123456
    hikari:
      maximum-pool-size: 20
      minimum-idle: 5
  
  jpa:
    hibernate:
      ddl-auto: update
    show-sql: false
```

### 环境变量覆盖

| 环境变量 | 说明 |
|----------|------|
| SPRING_DATASOURCE_URL | 数据库连接 URL |
| SPRING_DATASOURCE_USERNAME | 数据库用户名 |
| SPRING_DATASOURCE_PASSWORD | 数据库密码 |

---

## frontend-admin 配置（同学C）

### 开发环境配置

配置文件位置：`frontend-admin/vite.config.js`

```javascript
export default defineConfig({
  plugins: [vue()],
  server: {
    port: 8081,                 // 开发服务器端口（与 Docker 映射端口一致）
    proxy: {
      '/api': {
        target: 'http://localhost:9001',  // API 代理目标
        changeOrigin: true
      }
    }
  }
})
```

### 生产环境配置

Nginx 配置文件位置：`frontend-admin/nginx.conf`

```nginx
server {
    listen 80;
    server_name localhost;
    root /usr/share/nginx/html;
    index index.html;

    # gzip 压缩
    gzip on;
    gzip_types text/plain text/css application/json application/javascript;

    # 前端路由
    location / {
        try_files $uri $uri/ /index.html;
    }

    # API 代理
    location /api/ {
        proxy_pass http://backend-console:9001/api/;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
    }
}
```

### 配置项说明

| 配置项 | 说明 |
|--------|------|
| server.port | 开发服务器端口 |
| server.proxy | API 代理配置，开发时将 /api 请求转发到后端 |
| gzip | 生产环境启用 gzip 压缩 |
| try_files | 支持 Vue Router history 模式 |
