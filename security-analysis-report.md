# 零信任架构应用访问代理系统安全分析报告

## 1. 未认证用户全链路访问流程

### 流程步骤及代码位置

**步骤 1：请求到达 gateway-proxy 认证中间件**
- **文件位置**：`gateway-proxy/internal/middleware/auth.go:30-91`
- **函数**：`JWTAuth(authCfg config.AuthConfig) gin.HandlerFunc`
- **过程**：
  - 第 45-49 行：检查是否带有 `code` 参数（OAuth 回调），如有则调用 `handleOAuthCallback`
  - 第 52-68 行：检查 `access_token` Cookie 和 `Authorization` Header
  - 第 70-73 行：无有效 Token 时调用 `redirectToLogin` 进行 302 跳转

**步骤 2：302 重定向到 OAuth2 授权端点**
- **文件位置**：`gateway-proxy/internal/middleware/auth.go:256-280`
- **函数**：`redirectToLogin(c *gin.Context, authCenterURL string)`
- **过程**：第 268-276 行构建 OAuth2 授权 URL，包含 `client_id`、`redirect_uri`、可选的 `app_name` 参数，然后进行 302 重定向。

**步骤 3：认证中心授权端点处理**
- **文件位置**：`backend-auth/src/main/java/com/zerotrust/auth/controller/OAuth2Controller.java:36-82`
- **方法**：`authorize(...)`
- **过程**：
  - 第 61-71 行：检查 Session 中的 `user_id`，已登录则直接生成授权码
  - 第 73-81 行：用户未登录，重定向到 `/login` 页面

**步骤 4：用户登录页面及登录验证**
- **文件位置**：`backend-auth/src/main/java/com/zerotrust/auth/controller/PageController.java:9-12`
- **方法**：`login()` - 返回登录页面模板
- **文件位置**：`backend-auth/src/main/java/com/zerotrust/auth/controller/UserController.java:26-29`
- **方法**：`login(LoginRequest request)` - 登录 API
- **过程**：用户提交登录表单，认证成功后获得 Session。

**步骤 5：OAuth2 授权码生成与回调**
- **文件位置**：`backend-auth/src/main/java/com/zerotrust/auth/controller/OAuth2Controller.java:112-135` （登录成功后调用）
- **方法**：`generateCodeJson(...)`
- **过程**：
  - 第 120-130 行：调用 `policyCheckService.checkAccess()` 进行策略检查
  - 第 133 行：`oauth2Service.generateAuthorizationCode()` 生成授权码
  - 授权码通过 URL 回调到网关：`redirect_uri?code=xxx`

**步骤 6：网关 Token 换取**
- **文件位置**：`gateway-proxy/internal/middleware/auth.go:94-173`
- **函数**：`handleOAuthCallback(...)`
- **过程**：
  - 第 120-126 行：构建 Token 请求，包含硬编码的 `client_secret: "gateway-secret-12345678"`
  - 第 133 行：POST 到认证中心 `/oauth2/token` 端点换取 Access Token
- **文件位置**：`backend-auth/src/main/java/com/zerotrust/auth/service/OAuth2Service.java:105-159`
- **方法**：`exchangeAuthorizationCode(TokenRequest request)`
- **过程**：验证授权码和 client_secret，生成并返回 Access Token。

**步骤 7：Cookie 设置和后续请求校验**
- **文件位置**：`gateway-proxy/internal/middleware/auth.go:160-166`
- **位置**：`handleOAuthCallback` 函数内部
- **过程**：
  - 第 166 行：`c.SetCookie("access_token", tokenResp.AccessToken, maxAge, "/", "", false, false)` - 设置 Cookie
  - 第 75-82 行（JWTAuth 函数中）：`parseToken(tokenStr)` 进行 JWT 签名验证，验证通过则注入用户信息到上下文，后续请求通过中间件校验。

---

## 2. 架构安全隐患分析

### 隐患 1：OAuth 回调 Cookie 不安全属性配置
- **位置**：`gateway-proxy/internal/middleware/auth.go:166`
- **问题**：`c.SetCookie("access_token", tokenResp.AccessToken, maxAge, "/", "", false, false)`
  - `Secure=false`：Cookie 不会仅在 HTTPS 连接中传输，HTTP 环境下存在被窃听的风险。
  - `HttpOnly=false`：允许 JavaScript 读取 Cookie，易遭受 XSS 攻击导致 Token 泄露。
- **修复建议**：HTTPS 部署时强制 `Secure=true`；始终设置 `HttpOnly=true`；补充 `SameSite` 属性（如 `SameSite=Strict/Lax`）。

### 隐患 2：网关硬编码 Client Secret
- **位置**：`gateway-proxy/internal/middleware/auth.go:124`
- **问题**：`"client_secret": "gateway-secret-12345678"` - 敏感凭证直接硬编码在代码中。
  - 明文存储在代码仓库，易泄露；无法根据环境动态配置，生产环境复用相同凭证。
- **修复建议**：通过环境变量或配置文件（加密存储）注入 `client_secret`；配置中心集中管理密钥。参考配置：
  ```go
  tokenReq := map[string]string{
      "client_secret": os.Getenv("GATEWAY_CLIENT_SECRET"),
  }
  ```

### 隐患 3：审计日志 HTTP 错误信息丢失与队列溢出
- **位置**：`gateway-proxy/internal/audit/client.go:128-129` 和 第 178-180 行
- **问题**：
  - `httpError.Error()` 方法仅输出字符串 `"HTTP error: " + string(rune(e.StatusCode))`，状态码数值转成字符后实际错误信息丢失（如 404 变成不可见字符）。
  - 失败队列满时直接丢弃最旧的日志条目，且未限制单条请求的发送并发，控制台服务不可用时重试机制不完善易导致内存溢出。
- **修复建议**：
  ```go
  func (e *httpError) Error() string {
      return fmt.Sprintf("HTTP error: %d", e.StatusCode)  // 正确格式化数字
  }
  // 补充失败告警；采用环形缓冲控制内存大小；失败时记录本地日志兜底
  ```

### 隐患 4：OAuth2 授权端点 Redirect URI 验证绕过
- **位置**：`backend-auth/src/main/java/com/zerotrust/auth/controller/OAuth2Controller.java:55`
- **问题**：`!redirectUri.startsWith(client.getRedirectUri())` 仅用前缀匹配，攻击者可构造 `https://trusted.com/attackers-mallory-site` 绕过。
- **修复建议**：精确匹配 Redirect URI 或使用白名单域名严格校验。

---

## 3. 策略中间件与控制台数据同步机制

### 策略缓存刷新频率
- **文件位置**：`gateway-proxy/internal/policy/client.go:109-111`
- **Loop 间隔**：`ticker := time.NewTicker(30 * time.Second)` - 后台清理线程每 30 秒执行一次。
- **单应用缓存 TTL**：第 102 行 `c.expiresAt[appName] = time.Now().Add(30 * time.Second)` - 单应用策略缓存有效期 30 秒。

### 控制台修改后网关最长生效时间
- 缓存未命中时（30 秒过期后），`GetPolicies()`（第 62-70 行）会同步调用 `fetchForApp(appName)` 拉取最新策略。
- **理论最长延迟**：30 秒（缓存有效期）+ 策略更新的 HTTP 请求延迟。
- 如果应用流量持续，刚好在缓存失效前的请求可能仍用旧缓存，最大观察延迟约等于 30 秒 TTL。

### Console 服务不可用时网关表现
- **HTTP 请求失败**：`fetchForApp`（第 82-86 行）中 `c.client.Get(url)` 返回 `err`。
- **容错行为 1**：第 63-68 行 - 缓存拉取失败时，若旧缓存存在，则 `return policies`（返回历史缓存）。
- **容错行为 2**：无旧数据时返回 `nil`，由策略中间件（`middleware/policy.go`）决定如何处理（通常默认拒绝或放行）。
- **后台循环**：30 秒清理线程继续运行，服务恢复后下一次拉取自动重新同步。
