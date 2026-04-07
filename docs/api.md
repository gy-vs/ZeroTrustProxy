# ZeroTrust IAP API 文档

> **模块对应**：
> - gateway-proxy (端口 8080) → 同学A（黄豪杰）应用访问代理与反向代理网关
> - backend-auth (端口 9000) → 同学B（黄岐均）统一认证与授权中心
> - backend-console (端口 9001) → 同学C（吴姝）策略配置与访问审计控制台

## API 版本

当前版本：v1

API 遵循语义化版本控制：
- 主版本号变更表示不兼容的 API 修改
- 次版本号变更表示向后兼容的功能新增
- 修订号变更表示向后兼容的问题修正

## 目录

- [认证中心 API - backend-auth（同学B）](#认证中心-api)
- [控制台 API - backend-console（同学C）](#控制台-api)
- [网关 API - gateway-proxy（同学A）](#网关-api)

---

## 认证中心 API

**同学B（黄岐均）- 统一认证与授权中心**

Base URL: `http://localhost:9000`

### 用户管理

#### 用户注册
```
POST /api/users/register
Content-Type: application/json

{
  "username": "string",
  "password": "string",
  "email": "string",
  "phone": "string"
}

Response 200:
{
  "id": 1,
  "username": "string",
  "email": "string",
  "enabled": true,
  "mfaEnabled": false,
  "groups": []
}
```

#### 用户登录
```
POST /api/users/login
Content-Type: application/json

{
  "username": "string",
  "password": "string"
}

Response 200:
{
  "accessToken": "jwt_token",
  "refreshToken": "refresh_token",
  "mfaRequired": false,
  "user": { ... }
}
```

#### 获取用户信息
```
GET /api/users/{id}

Response 200:
{
  "id": 1,
  "username": "string",
  "email": "string",
  "enabled": true,
  "mfaEnabled": false,
  "groups": ["admins"]
}
```

### OAuth2 / OIDC

#### 授权端点
```
GET /oauth2/authorize?client_id={client_id}&redirect_uri={uri}&response_type=code&state={state}&nonce={nonce}

Response: 重定向到登录页面
```

#### Token 端点
```
POST /oauth2/token
Content-Type: application/json

{
  "grant_type": "authorization_code",
  "code": "auth_code",
  "client_id": "string",
  "client_secret": "string",
  "redirect_uri": "string"
}

Response 200:
{
  "access_token": "jwt_token",
  "refresh_token": "refresh_token",
  "id_token": "id_token",
  "token_type": "Bearer",
  "expires_in": 3600
}
```

#### JWKS 端点
```
GET /.well-known/jwks.json

Response 200:
{
  "keys": [
    {
      "kty": "RSA",
      "kid": "key_id",
      "use": "sig",
      "alg": "RS256",
      "n": "...",
      "e": "AQAB"
    }
  ]
}
```

#### OpenID 配置
```
GET /.well-known/openid-configuration

Response 200:
{
  "issuer": "http://localhost:9000",
  "authorization_endpoint": "http://localhost:9000/oauth2/authorize",
  "token_endpoint": "http://localhost:9000/oauth2/token",
  "jwks_uri": "http://localhost:9000/.well-known/jwks.json",
  ...
}
```

### MFA 管理

#### 设置 MFA
```
POST /api/mfa/setup?userId={id}&username={username}

Response 200:
{
  "secret": "base32_secret",
  "qrCodeUri": "data:image/png;base64,..."
}
```

#### 验证 MFA
```
POST /api/mfa/verify
Content-Type: application/json

{
  "secret": "base32_secret",
  "code": "123456"
}

Response 200: true/false
```

#### 启用 MFA
```
POST /api/mfa/enable?userId={id}&secret={secret}&code={code}

Response 200: OK
```

### 用户组管理

#### 获取所有用户组
```
GET /api/groups

Response 200:
[
  {
    "id": 1,
    "name": "admins",
    "description": "系统管理员"
  }
]
```

#### 创建用户组
```
POST /api/groups
Content-Type: application/json

{
  "name": "string",
  "description": "string"
}
```

#### 添加用户到组
```
POST /api/groups/{groupId}/users/{userId}

Response 200: OK
```

### OAuth Client 管理

#### 获取所有 Client
```
GET /api/clients

Response 200:
[
  {
    "id": 1,
    "clientId": "client_id",
    "clientSecret": "secret",
    "name": "App Name",
    "redirectUri": "http://...",
    "enabled": true,
    "requireMfa": false
  }
]
```

#### 创建 Client
```
POST /api/clients
Content-Type: application/json

{
  "name": "string",
  "description": "string",
  "redirectUri": "string",
  "requireMfa": false
}
```

---

## 控制台 API

**同学C（吴姝）- 策略配置与访问审计控制台**

Base URL: `http://localhost:9001`

### 应用管理

#### 获取所有应用
```
GET /api/applications

Response 200:
[
  {
    "id": 1,
    "name": "demo-app",
    "description": "示例应用",
    "upstream": "http://localhost:8082",
    "pathPrefix": "/demo",
    "enabled": true
  }
]
```

#### 创建应用
```
POST /api/applications
Content-Type: application/json

{
  "name": "string",
  "description": "string",
  "upstream": "string",
  "pathPrefix": "string",
  "host": "string"
}
```

#### 更新应用状态
```
PUT /api/applications/{id}/status?enabled={true|false}

Response 200: OK
```

### 策略管理

#### 获取所有策略
```
GET /api/policies

Response 200:
[
  {
    "id": 1,
    "name": "策略名称",
    "application": { "name": "app1" },
    "allowedGroups": ["admins"],
    "allowedCidrs": ["192.168.0.0/16"],
    "requireMfa": false,
    "enabled": true,
    "priority": 0
  }
]
```

#### 获取应用策略（供网关调用）
```
GET /api/policies/app/{appName}

Response 200:
[
  {
    "name": "策略名称",
    "allowedGroups": ["admins"],
    "allowedCidrs": ["192.168.0.0/16"],
    "requireMfa": false,
    "priority": 0,
    "enabled": true
  }
]
```

#### 创建策略
```
POST /api/policies
Content-Type: application/json

{
  "name": "string",
  "appName": "string",
  "allowedGroups": ["string"],
  "allowedCidrs": ["string"],
  "requireMfa": false,
  "priority": 0
}
```

### 审计日志

#### 查询日志
```
GET /api/audit/logs?username={}&appName={}&startTime={}&endTime={}&page=0&size=20

Response 200:
{
  "content": [
    {
      "id": 1,
      "userId": "1",
      "username": "admin",
      "sourceIp": "192.168.1.1",
      "method": "GET",
      "path": "/api/test",
      "appName": "demo-app",
      "statusCode": 200,
      "latencyMs": 50,
      "allowed": true,
      "denyReason": null,
      "timestamp": "2024-01-01T00:00:00"
    }
  ],
  "totalElements": 100,
  "totalPages": 5
}
```

#### 获取统计数据
```
GET /api/audit/stats

Response 200:
{
  "total": 1000,
  "allowed": 950,
  "denied": 50
}
```

#### 获取近期拒绝记录
```
GET /api/audit/recent-denied?limit=10

Response 200: [...]
```

#### 接收日志（供网关调用）
```
POST /api/audit/receive
Content-Type: application/json

{
  "userId": "string",
  "username": "string",
  "sourceIp": "string",
  "method": "string",
  "path": "string",
  "appName": "string",
  "statusCode": 200,
  "latencyMs": 50,
  "userAgent": "string",
  "allowed": true,
  "denyReason": "string",
  "timestamp": "2024-01-01T00:00:00"
}
```

### Dashboard

#### 获取仪表盘统计
```
GET /api/dashboard/stats

Response 200:
{
  "totalAccess": 1000,
  "allowedAccess": 950,
  "deniedAccess": 50,
  "activeApps": 5,
  "activePolicies": 10,
  "accessTrend": [
    { "date": "2024-01-01", "total": 100, "allowed": 95, "denied": 5 }
  ]
}
```

---

## 网关 API

**同学A（黄豪杰）- 应用访问代理与反向代理网关**

Base URL: `http://localhost:8080`

### 健康检查

#### 健康状态
```
GET /health

Response 200:
{
  "status": "healthy"
}
```

#### 就绪状态
```
GET /ready

Response 200:
{
  "status": "ready"
}
```

### 代理转发

所有其他请求将根据配置的应用路由规则转发到后端服务。

请求头注入：
- `X-User-ID`: 用户ID
- `X-Username`: 用户名
- `X-Forwarded-For`: 客户端IP

---

## 错误响应

所有 API 在发生错误时返回统一格式：

```json
{
  "error": "error_code",
  "message": "错误描述"
}
```

常见错误码：
- `invalid_credentials`: 用户名或密码错误
- `invalid_token`: Token 无效或已过期
- `access_denied`: 访问被拒绝
- `not_found`: 资源不存在
- `rate_limit_exceeded`: 请求频率超限
