# 零信任架构应用访问代理系统分析报告

## 1. 未认证用户全链路认证流程

### 阶段1：请求到达网关 & 302 跳转

**请求到达 gateway-proxy**

1. **`gateway-proxy/internal/server/server.go:36-49`** - `setupMiddleware()` 按顺序注册中间件链：
   - `AccessLog()` → `RateLimit()` → `AppMatcher()` → `JWTAuth()` → `PolicyEnforcer()`

2. **`gateway-proxy/internal/middleware/auth.go:30-91`** - `JWTAuth(authCfg)` 执行：
   - **第51-68行**：依次检查 Cookie (`access_token`) 和 `Authorization` 请求头
   - **第70-72行**：未找到有效 Token → 调用 `redirectToLogin(c, externalURL)`
   
3. **`gateway-proxy/internal/middleware/auth.go:256-280`** - `redirectToLogin()` 构建 OAuth2 授权请求 URL：
   ```go
   redirectURL := authCenterURL + "/oauth2/authorize" +
       "?client_id=gateway" +
       "&response_type=code" +
       "&redirect_uri=" + url.QueryEscape(originalURL)
   ```

### 阶段2：认证中心登录

4. **`backend-auth/src/main/java/com/zerotrust/auth/controller/OAuth2Controller.java:36-81`** - `authorize()` 端点：
   - **第48-58行**：校验 `client_id` 和 `redirect_uri`
   - **第60-61行**：检查 HttpSession 中的 `user_id` 属性
   - **第73-81行**：用户未登录 → 302 重定向到 `/login` 页面

5. **`backend-auth/src/main/java/com/zerotrust/auth/controller/PageController.java:9-11`** - 显示 `login.html` 登录模板

6. 用户提交登录凭证 → **`backend-auth/.../controller/UserController.java:26-29`** - `login()` 调用服务层验证

### 阶段3：授权码回调与 Token 换取

7. **`backend-auth/.../controller/OAuth2Controller.java:88-106`** - 授权成功后调用 `generateCode()`：
   - **第96行**：`oauth2Service.generateAuthorizationCode(userId, clientId, nonce)` 生成授权码
   - **第99-103行**：带 `code` 参数重定向回网关

8. **`gateway-proxy/internal/middleware/auth.go:44-49`** - 网关检测到 `code` 参数 → 调用 `handleOAuthCallback()`

9. **`gateway-proxy/internal/middleware/auth.go:94-173`** - `handleOAuthCallback()`：
   - **第120-126行**：构建 Token 请求，**硬编码 client_secret**
   - **第133行**：`http.Post(tokenURL, "application/json", bytes.NewReader(reqBody))` 向 `/oauth2/token` 发起换取

### 阶段4：Cookie 设置与后续请求校验

10. **`gateway-proxy/internal/middleware/auth.go:160-166`** - 设置访问 Token Cookie：
    ```go
    c.SetCookie("access_token", tokenResp.AccessToken, maxAge, "/", "", false, false)
    ```
    - **Secure=false, HttpOnly=false**

11. **后续请求校验** - **`gateway-proxy/internal/middleware/auth.go:75-82`**：
    - **第75行**：`parseToken(tokenStr)` 解析并验证 JWT
    - **第79行**：验证失败则清除 Cookie
    - **第85-88行**：向 Gin 上下文注入用户信息

---

## 2. 架构安全隐患分析与修复建议

### 隐患 1：审计日志 HTTP 错误日志记录缺陷（`audit/client.go`）

**文件与位置**：`gateway-proxy/internal/audit/client.go:128-130` 和 **第178-179行**

```go
// 第128-130行
if resp.StatusCode >= 400 {
    return &httpError{StatusCode: resp.StatusCode}
}

// 第178-179行 - Error()方法
func (e *httpError) Error() string {
    return "HTTP error: " + string(rune(e.StatusCode))  // 错误！
}
```

**问题**：`string(rune(e.StatusCode))` 将状态码（如 401、500）转换为 **Unicode 控制字符**，而非数字字符串，导致日志中无法识别实际错误码。

**修复建议**：
```go
func (e *httpError) Error() string {
    return fmt.Sprintf("HTTP error: %d", e.StatusCode)
}
```

---

### 隐患 2：OAuth 回调 Cookie 缺失关键安全属性

**文件与位置**：`gateway-proxy/internal/middleware/auth.go:166`

```go
c.SetCookie("access_token", tokenResp.AccessToken, maxAge, "/", "", false, false)
// 参数：name, value, maxAge, path, domain, **Secure**, **HttpOnly**
```

**问题**：
- **`Secure=false`** - HTTPS 环境下 Cookie 仍可通过明文 HTTP 传输，易遭窃听
- **`HttpOnly=false`** - XSS 注入脚本可直接读取窃取 `access_token`
- 缺失 `SameSite` 属性（Gin 默认 `SameSiteDefaultMode`），易遭 CSRF 攻击

**修复建议**：
```go
c.SetCookie("access_token", tokenResp.AccessToken, maxAge, "/", "", true, true)
c.SetSameSite(http.SameSiteStrictMode)  // 或 SameSiteLaxMode
```

---

### 隐患 3：网关硬编码敏感 client_secret

**文件与位置**：`gateway-proxy/internal/middleware/auth.go:120-126`

```go
tokenReq := map[string]string{
    "grant_type":    "authorization_code",
    "code":          code,
    "client_id":     "gateway",
    "client_secret": "gateway-secret-12345678",  // 硬编码！
    "redirect_uri":  redirectUri,
}
```

**问题**：
- 密钥硬编码在源代码中 → `.go` 文件、Git 历史、容器镜像均直接泄露
- 与配置文件 `config/config.yaml` 预期 `Auth.ClientSecret` 字段完全脱节

**修复建议**：
1. **`gateway-proxy/internal/config/config.go`** 配置结构体添加字段
2. **`auth.go`** 改为：`"client_secret": authCfg.ClientSecret`
3. **配置文件/环境变量** 注入

---

## 3. 策略同步机制分析

### 策略缓存刷新频率

**文件与位置**：`gateway-proxy/internal/policy/client.go:101-102`、**第109-110行**

```go
// 第101-102行 - fetchForApp() 设置单个应用缓存TTL
c.expiresAt[appName] = time.Now().Add(30 * time.Second)  // 单应用缓存 30 秒

// 第109-110行 - refreshLoop() 全局清理间隔
ticker := time.NewTicker(30 * time.Second)  // 全局扫描每 30 秒
```

**结论**：策略缓存 **TTL 30 秒**，全局清理循环 **每 30 秒执行一次**。

---

### 控制台策略修改生效最长延迟

**生效延迟 = 缓存 TTL (30s) + 用户首次请求触发**

**代码路径**：`gateway-proxy/internal/policy/client.go:56-58`
```go
// GetPolicies 函数
if ok && hasExpiry && time.Now().Before(expires) {
    return policies  // 缓存有效，直接返回旧数据
}
```

**最坏情况**：管理员修改策略 → 网关恰好刚（1毫秒前）刷新并缓存了该应用数据 → **用户需等待满 30 秒** 该缓存条目过期，下次请求才会重新拉取。

**结论**：修改后最长需 **约 30 秒** 新策略方能在网关生效。

---

### backend-console 不可用时网关行为

**文件与位置**：`gateway-proxy/internal/policy/client.go:61-68`

```go
if err := policyClient.fetchForApp(appName); err != nil {
    log.Printf("[POLICY] Failed to fetch policies for %s: %v", appName, err)
    // 如果有旧缓存，返回旧数据
    if ok {
        log.Printf("[POLICY] Using stale cache for %s", appName)
        return policies  // 返回旧缓存 → "优雅降级"
    }
    return nil  // 无旧缓存 → 返回 nil（意味着无策略限制）
}
```

**表现总结**：
| **场景** | **网关行为** |
|----------|--------------|
| 该应用 **已有缓存** | 日志告警，**直接返回 stale 缓存** |
| 该应用 **无缓存** | `GetPolicies` 返回 `nil` → **`middleware/policy.go:34-37` 跳过全部策略检查**，全部用户获得访问 |

**关键风险**：Console 服务中断 + 新应用上线 + 无旧缓存 → **全部访问被允许（通过）**，而非默认拒绝。
