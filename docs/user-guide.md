# 用户使用指南

> **模块对应**：
> - gateway-proxy (端口 8080) → 同学A（黄豪杰）应用访问代理与反向代理网关
> - backend-auth (端口 9000) → 同学B（黄岐均）统一认证与授权中心
> - backend-console (端口 9001) + frontend-admin (端口 8081) → 同学C（吴姝）策略配置与访问审计控制台

## 快速开始

### 1. 启动系统

```bash
docker-compose up --build -d
```

等待所有服务启动完成（约 2-3 分钟），可通过以下命令检查：

```bash
docker-compose ps
```

所有服务状态应为 `Up (healthy)`。

### 2. 访问管理后台

打开浏览器访问：http://localhost:8081

使用默认账号登录：
- 用户名：`admin`
- 密码：`admin`

## 功能使用说明

### 一、应用管理

#### 添加受保护应用

1. 进入「应用管理」页面
2. 点击「新增应用」按钮
3. 填写应用信息：
   - **应用名称**：唯一标识，如 `my-app`
   - **后端地址**：应用实际运行地址，如 `http://192.168.1.100:8080`
   - **路径前缀**：访问路径前缀，如 `/myapp`
   - **Host**：（可选）基于域名路由，如 `myapp.example.com`
4. 点击「保存」

#### 启用/停用应用

在应用列表中，通过开关控制应用的启用状态。停用后，该应用将无法通过网关访问。

### 二、策略配置

#### 创建访问策略

1. 进入「策略配置」页面
2. 点击「新增策略」按钮
3. 填写策略信息：
   - **策略名称**：描述性名称，如 `开发团队访问策略`
   - **应用名称**：选择要保护的应用
   - **允许用户组**：多个用逗号分隔，如 `admins, developers`
   - **IP 白名单**：CIDR 格式，如 `192.168.0.0/16, 10.0.0.0/8`
   - **强制 MFA**：是否要求多因素认证
   - **优先级**：数字越大优先级越高
4. 点击「保存」

#### 策略匹配规则

当用户访问应用时，网关按以下顺序检查：

1. **用户组检查**：用户必须属于策略允许的用户组之一
2. **IP 检查**：用户 IP 必须在允许的 CIDR 范围内
3. **MFA 检查**：如果策略要求 MFA，用户必须已完成 MFA 验证

所有检查通过后才允许访问。

### 三、访问审计

#### 查询访问日志

1. 进入「访问审计」页面
2. 使用筛选条件：
   - **用户**：按用户名筛选
   - **应用**：按应用名筛选
   - **时间范围**：选择起止时间
3. 点击「查询」

#### 导出日志

1. 设置筛选条件
2. 点击「导出」按钮
3. 日志将以 CSV 格式下载

### 四、安全态势

Dashboard 页面展示：

- **访问统计**：近 7 天的访问总数、允许数、拒绝数
- **访问趋势**：按天统计的访问趋势图
- **近期拒绝**：最近被拒绝的访问记录

## 认证中心使用

### 用户注册

```bash
curl -X POST http://localhost:9000/api/users/register \
  -H "Content-Type: application/json" \
  -d '{
    "username": "newuser",
    "password": "password123",
    "email": "newuser@example.com"
  }'
```

### 用户登录

```bash
curl -X POST http://localhost:9000/api/users/login \
  -H "Content-Type: application/json" \
  -d '{
    "username": "admin",
    "password": "admin123"
  }'
```

响应示例：
```json
{
  "accessToken": "eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9...",
  "refreshToken": "eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9...",
  "mfaRequired": false,
  "user": {
    "id": 1,
    "username": "admin",
    "email": "admin@zerotrust.local",
    "enabled": true,
    "mfaEnabled": false,
    "groups": ["admins"]
  }
}
```

### 启用 MFA

1. 获取 MFA 设置信息：
```bash
curl -X POST "http://localhost:9000/api/mfa/setup?userId=1&username=admin"
```

2. 使用返回的二维码在 Google Authenticator 或其他 TOTP 应用中添加账号

3. 验证并启用 MFA：
```bash
curl -X POST "http://localhost:9000/api/mfa/enable?userId=1&secret=<secret>&code=<6位验证码>"
```

## 网关访问

### 通过网关访问应用

所有对受保护应用的访问都需要通过网关，并携带有效的 JWT Token：

```bash
curl http://localhost:8080/demo/api/test \
  -H "Authorization: Bearer <access_token>"
```

### 未认证访问

如果未携带 Token 或 Token 无效，网关会返回 401 并重定向到认证中心登录页面。

## OAuth2/OIDC 集成

### 授权码流程

1. 重定向用户到授权端点：
```
http://localhost:9000/oauth2/authorize?
  client_id=demo-app&
  redirect_uri=http://your-app/callback&
  response_type=code&
  state=random_state&
  nonce=random_nonce
```

2. 用户登录后，认证中心重定向回应用：
```
http://your-app/callback?code=<authorization_code>&state=random_state
```

3. 应用使用授权码换取 Token：
```bash
curl -X POST http://localhost:9000/oauth2/token \
  -H "Content-Type: application/json" \
  -d '{
    "grant_type": "authorization_code",
    "code": "<authorization_code>",
    "client_id": "demo-app",
    "client_secret": "demo-secret-12345678",
    "redirect_uri": "http://your-app/callback"
  }'
```

## 常见操作示例

### 创建用户组并添加用户

```bash
# 创建用户组
curl -X POST http://localhost:9000/api/groups \
  -H "Content-Type: application/json" \
  -d '{"name": "developers", "description": "开发团队"}'

# 添加用户到组
curl -X POST http://localhost:9000/api/groups/1/users/2
```

### 注册 OAuth Client

```bash
curl -X POST http://localhost:9000/api/clients \
  -H "Content-Type: application/json" \
  -d '{
    "name": "My Application",
    "description": "我的应用",
    "redirectUri": "http://myapp.example.com/callback",
    "requireMfa": false
  }'
```

### 配置应用访问策略

```bash
curl -X POST http://localhost:9001/api/policies \
  -H "Content-Type: application/json" \
  -d '{
    "name": "开发环境访问策略",
    "appName": "demo-app",
    "allowedGroups": ["admins", "developers"],
    "allowedCidrs": ["192.168.0.0/16"],
    "requireMfa": false,
    "priority": 10
  }'
```
