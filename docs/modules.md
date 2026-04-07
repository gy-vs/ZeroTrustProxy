# 模块详细说明

> **目录命名规范**：后端项目使用 `backend-*` 前缀，管理后台前端使用 `frontend-admin`。
> 
> **模块对应关系**：
> - gateway-proxy → 同学A（黄豪杰）应用访问代理与反向代理网关
> - backend-auth → 同学B（黄岐均）统一认证与授权中心
> - backend-console + frontend-admin → 同学C（吴姝）策略配置与访问审计控制台

## 目录

- [gateway-proxy 网关模块（同学A）](#gateway-proxy-网关模块同学a)
- [backend-auth 认证中心模块（同学B）](#backend-auth-认证中心模块同学b)
- [backend-console 控制台后端模块（同学C）](#backend-console-控制台后端模块同学c)
- [frontend-admin 管理后台前端模块（同学C）](#frontend-admin-管理后台前端模块同学c)

---

## gateway-proxy 网关模块（同学A）

### 模块概述

**同学A（黄豪杰）- 应用访问代理与反向代理网关设计与实现**

**本质定位**：系统前置网关 + 流量入口控制 + 零信任访问执行点（PEP）

gateway-proxy 负责：
- 统一流量入口（所有受保护应用统一访问入口）
- 身份验证与授权（JWT Token 校验）
- 策略执行（用户组/IP/MFA 判定）
- 访问审计（日志采集与上报）

### 目录结构

```
gateway-proxy/
├── cmd/
│   └── main.go                 # 程序入口
├── config/
│   └── config.yaml             # 配置文件
├── internal/
│   ├── audit/
│   │   └── client.go           # 审计日志客户端
│   ├── config/
│   │   └── config.go           # 配置加载
│   ├── health/
│   │   └── handler.go          # 健康检查端点
│   ├── middleware/
│   │   ├── auth.go             # JWT 认证中间件
│   │   ├── jwks.go             # JWKS 公钥缓存
│   │   ├── policy.go           # 策略执行中间件
│   │   ├── ratelimit.go        # 限流中间件
│   │   └── accesslog.go        # 访问日志中间件
│   ├── policy/
│   │   └── client.go           # 策略同步客户端
│   ├── proxy/
│   │   └── handler.go          # 反向代理处理器
│   └── server/
│       └── server.go           # HTTP 服务器
├── Dockerfile
├── go.mod
└── go.sum
```

### 核心组件详解

#### 1. JWT 认证中间件 (middleware/auth.go)

功能：
- 从 Authorization Header 提取 Bearer Token
- 使用 JWKS 公钥验证 Token 签名
- 验证 Token 有效期
- 解析用户信息（ID、用户名、用户组、MFA 状态）
- 未认证请求重定向到认证中心

关键代码流程：
```
请求 → 提取 Token → 验证签名 → 检查过期 → 注入用户信息 → 下一步
                ↓ 失败
            重定向到登录页
```

#### 2. 策略执行中间件 (middleware/policy.go)

功能：
- 从控制台获取应用访问策略
- 执行用户组检查
- 执行 IP 白名单检查（CIDR 匹配）
- 执行 MFA 状态检查
- 支持多策略优先级

策略检查顺序：
1. 用户组匹配（用户必须属于允许的用户组之一）
2. IP 地址匹配（用户 IP 必须在允许的 CIDR 范围内）
3. MFA 状态检查（如果策略要求 MFA，用户必须已完成验证）

#### 3. 限流中间件 (middleware/ratelimit.go)

功能：
- 基于客户端 IP 的令牌桶限流
- 可配置填充速率和桶容量
- 超限返回 429 状态码

算法：令牌桶
- 每秒向桶中添加 `requests_per_second` 个令牌
- 桶最大容量为 `burst`
- 每个请求消耗一个令牌
- 令牌不足时拒绝请求

#### 4. 反向代理处理器 (proxy/handler.go)

功能：
- 基于路径前缀或 Host 头匹配应用
- 转发请求到后端服务
- 注入用户身份信息到请求头
- 透传响应

注入的请求头：
| Header | 说明 |
|--------|------|
| X-User-ID | 用户 ID |
| X-Username | 用户名 |
| X-Forwarded-For | 客户端真实 IP |

#### 5. 审计日志客户端 (audit/client.go)

功能：
- 异步批量上报访问日志
- 缓冲区满或定时触发上报
- 记录访问结果、用户、应用、IP、拒绝原因等

日志字段：
| 字段 | 说明 |
|------|------|
| timestamp | 访问时间 |
| userId | 用户 ID |
| username | 用户名 |
| sourceIp | 来源 IP |
| method | HTTP 方法 |
| path | 请求路径 |
| appName | 应用名称 |
| statusCode | 响应状态码 |
| latencyMs | 响应延迟（毫秒） |
| allowed | 是否允许 |
| denyReason | 拒绝原因 |

---

## backend-auth 认证中心模块（同学B）

### 模块概述

**同学B（黄岐均）- 统一认证与授权中心设计与实现**

**本质定位**：身份源（IdP）+ 认证授权决策点（PDP）

backend-auth 负责：
- 用户身份管理（注册、登录、注销、信息管理）
- OAuth2/OIDC 认证（授权码模式、Token 签发）
- Token 签发与验证（Access Token / ID Token / Refresh Token）
- MFA 多因素认证（TOTP 动态口令）
- 用户组与权限管理（RBAC 授权模型）

### 目录结构

```
backend-auth/src/main/java/com/zerotrust/auth/
├── AuthCenterApplication.java      # Spring Boot 入口
├── controller/
│   ├── UserController.java         # 用户管理 API
│   ├── OAuth2Controller.java       # OAuth2 端点
│   ├── MfaController.java          # MFA 管理 API
│   ├── GroupController.java        # 用户组管理 API
│   ├── ClientController.java       # OAuth Client 管理 API
│   ├── WellKnownController.java    # OIDC 发现端点
│   ├── AuditController.java        # 审计日志 API
│   ├── HealthController.java       # 健康检查
│   └── PageController.java         # 页面路由
├── service/
│   ├── UserService.java            # 用户业务逻辑
│   ├── TokenService.java           # Token 签发服务
│   ├── OAuth2Service.java          # OAuth2 流程服务
│   ├── MfaService.java             # MFA 服务
│   ├── GroupService.java           # 用户组服务
│   ├── ClientService.java          # OAuth Client 服务
│   ├── JwksService.java            # JWKS 密钥服务
│   └── AuditLogService.java        # 审计日志服务
├── entity/
│   ├── User.java                   # 用户实体
│   ├── UserGroup.java              # 用户组实体
│   ├── OAuthClient.java            # OAuth Client 实体
│   └── AuditLog.java               # 审计日志实体
├── repository/
│   ├── UserRepository.java
│   ├── UserGroupRepository.java
│   ├── OAuthClientRepository.java
│   └── AuditLogRepository.java
├── dto/                            # 数据传输对象
├── config/
│   ├── SecurityConfig.java         # Spring Security 配置
│   └── CorsConfig.java             # CORS 配置
└── exception/
    └── GlobalExceptionHandler.java # 全局异常处理
```

### 核心组件详解

#### 1. Token 签发服务 (TokenService.java)

功能：
- 使用 RSA 私钥签发 JWT
- 生成 Access Token（包含用户信息和权限）
- 生成 Refresh Token
- 生成 ID Token（OIDC）

Access Token 载荷：
```json
{
  "sub": "1",                       // 用户 ID
  "preferred_username": "admin",   // 用户名
  "email": "admin@example.com",    // 邮箱
  "groups": ["admins", "users"],   // 用户组
  "mfa_done": true,                // MFA 状态
  "iss": "zerotrust-auth-center",  // 签发者
  "iat": 1704067200,               // 签发时间
  "exp": 1704070800                // 过期时间
}
```

#### 2. JWKS 服务 (JwksService.java)

功能：
- 启动时生成 RSA 密钥对
- 提供 JWKS 端点供网关获取公钥
- 支持密钥轮换

JWKS 响应格式：
```json
{
  "keys": [{
    "kty": "RSA",
    "kid": "key-id",
    "use": "sig",
    "alg": "RS256",
    "n": "...",
    "e": "AQAB"
  }]
}
```

#### 3. OAuth2 服务 (OAuth2Service.java)

功能：
- 实现授权码模式（Authorization Code Flow）
- 授权码生成与验证
- Token 端点处理
- state/nonce 防重放攻击

授权码流程：
```
1. 用户访问 /oauth2/authorize
2. 重定向到登录页
3. 用户登录成功
4. 生成授权码，重定向回应用
5. 应用使用授权码换取 Token
```

#### 4. MFA 服务 (MfaService.java)

功能：
- TOTP 密钥生成
- 二维码生成（供 Google Authenticator 扫描）
- TOTP 验证码校验
- MFA 绑定/解绑

TOTP 参数：
| 参数 | 值 |
|------|-----|
| 算法 | SHA1 |
| 位数 | 6 |
| 周期 | 30秒 |

#### 5. 用户组服务 (GroupService.java)

功能：
- 用户组 CRUD
- 用户与用户组关联
- 查询用户所属组
- 查询组内用户

---

## backend-console 控制台后端模块（同学C）

### 模块概述

**同学C（吴姝）- 策略配置与访问审计控制台设计与实现**

**本质定位**：管理平面（Control Plane）+ 安全运维与审计中心

backend-console 负责：
- 应用配置管理（受保护应用信息管理、启用/停用）
- 访问策略管理（策略配置、用户组配置、IP 白名单/黑名单）
- 审计日志存储与查询（访问日志、筛选、拒绝原因）
- 安全态势统计（成功/拒绝统计、异常记录、趋势展示）

### 目录结构

```
backend-console/src/main/java/com/zerotrust/console/
├── ConsoleApplication.java         # Spring Boot 入口
├── controller/
│   ├── ApplicationController.java  # 应用管理 API
│   ├── PolicyController.java       # 策略管理 API
│   ├── AuditController.java        # 审计日志 API
│   ├── DashboardController.java    # 仪表盘 API
│   └── HealthController.java       # 健康检查
├── service/
│   ├── ApplicationService.java     # 应用业务逻辑
│   ├── PolicyService.java          # 策略业务逻辑
│   ├── AuditService.java           # 审计日志服务
│   └── DashboardService.java       # 仪表盘统计服务
├── entity/
│   ├── Application.java            # 应用实体
│   ├── AccessPolicy.java           # 访问策略实体
│   └── AccessLog.java              # 访问日志实体
├── repository/
│   ├── ApplicationRepository.java
│   ├── AccessPolicyRepository.java
│   └── AccessLogRepository.java
├── dto/
│   ├── PolicyDTO.java
│   ├── PolicyResponse.java
│   ├── AccessLogQuery.java
│   ├── AccessStats.java
│   └── DashboardStats.java
└── config/
    └── WebConfig.java              # CORS 配置
```

### 核心组件详解

#### 1. 策略服务 (PolicyService.java)

功能：
- 策略 CRUD
- 按应用查询策略（供网关调用）
- 策略启用/停用

策略数据结构：
| 字段 | 类型 | 说明 |
|------|------|------|
| name | String | 策略名称 |
| application | Application | 关联应用 |
| allowedGroups | List<String> | 允许的用户组 |
| allowedCidrs | List<String> | 允许的 IP 段 |
| requireMfa | boolean | 是否要求 MFA |
| priority | int | 优先级 |
| enabled | boolean | 是否启用 |

#### 2. 审计服务 (AuditService.java)

功能：
- 接收网关上报的访问日志
- 多条件日志查询
- 统计访问数据
- 查询近期拒绝记录

查询支持的筛选条件：
- 用户名
- 应用名
- 时间范围
- 访问结果（允许/拒绝）

#### 3. 仪表盘服务 (DashboardService.java)

功能：
- 统计近 7 天访问数据
- 计算允许/拒绝比例
- 生成访问趋势数据
- 统计活跃应用和策略数

---

## frontend-admin 管理后台前端模块（同学C）

### 模块概述

**同学C（吴姝）- 策略配置与访问审计控制台设计与实现（前端部分）**

frontend-admin 是管理控制台的 Web 界面，提供：
- 可视化应用管理（应用信息、启用/停用）
- 策略配置界面（用户组、IP 白名单、MFA 要求）
- 审计日志查询（筛选、导出）
- 安全态势展示（统计、趋势图表）

### 目录结构

```
frontend-admin/src/
├── api/
│   └── index.js                # API 调用封装
├── router/
│   └── index.js                # Vue Router 配置
├── stores/
│   └── user.js                 # Pinia 状态管理
├── views/
│   ├── Login.vue               # 登录页
│   ├── Dashboard.vue           # 安全态势仪表盘
│   ├── Applications.vue        # 应用管理
│   ├── Policies.vue            # 策略配置
│   └── AuditLogs.vue           # 访问审计
├── App.vue                     # 根组件
└── main.js                     # 入口文件
```

### 页面功能详解

#### 1. Dashboard (Dashboard.vue)

功能：
- 显示访问统计卡片（总数、允许、拒绝、活跃应用）
- ECharts 折线图展示访问趋势
- 近期拒绝访问列表

#### 2. Applications (Applications.vue)

功能：
- 应用列表展示
- 新增/编辑应用对话框
- 启用/停用开关
- 删除确认

#### 3. Policies (Policies.vue)

功能：
- 策略列表展示
- 新增/编辑策略对话框
- 用户组配置（逗号分隔）
- IP 白名单配置（CIDR 格式）
- MFA 要求开关
- 优先级设置

#### 4. AuditLogs (AuditLogs.vue)

功能：
- 日志列表分页展示
- 多条件筛选（用户、应用、时间）
- 访问结果标签（允许/拒绝）
- CSV 导出功能
