package com.zerotrust.auth.controller;

import com.zerotrust.auth.dto.*;
import com.zerotrust.auth.entity.OAuthClient;
import com.zerotrust.auth.entity.User;
import com.zerotrust.auth.service.OAuth2Service;
import com.zerotrust.auth.service.UserService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.view.RedirectView;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;

@Slf4j
@RestController
@RequestMapping("/oauth2")
@RequiredArgsConstructor
public class OAuth2Controller {

    private final OAuth2Service oauth2Service;
    private final UserService userService;
    private final com.zerotrust.auth.service.PolicyCheckService policyCheckService;

    /**
     * 授权端点 - 授权码模式
     * 如果用户已登录，直接生成授权码并重定向
     * 如果用户未登录，重定向到登录页
     */
    @GetMapping("/authorize")
    public RedirectView authorize(
            @RequestParam("client_id") String clientId,
            @RequestParam("redirect_uri") String redirectUri,
            @RequestParam("response_type") String responseType,
            @RequestParam(value = "state", required = false) String state,
            @RequestParam(value = "nonce", required = false) String nonce,
            @RequestParam(value = "scope", required = false) String scope,
            @RequestParam(value = "app_name", required = false) String appName,
            HttpSession session) {
        
        // 验证 client
        Optional<OAuthClient> clientOpt = oauth2Service.getClient(clientId);
        if (clientOpt.isEmpty()) {
            return new RedirectView(redirectUri + "?error=invalid_client");
        }
        
        OAuthClient client = clientOpt.get();
        // 验证 redirect_uri 是否以注册的 URI 开头（支持子路径）
        if (!redirectUri.startsWith(client.getRedirectUri())) {
            log.warn("Invalid redirect_uri: {} does not start with {}", redirectUri, client.getRedirectUri());
            return new RedirectView(redirectUri + "?error=invalid_redirect_uri");
        }

        // 检查用户是否已登录
        Long userId = (Long) session.getAttribute("user_id");
        if (userId != null) {
            // 用户已登录，直接生成授权码并重定向
            String code = oauth2Service.generateAuthorizationCode(userId, clientId, nonce);
            String redirectUrl = redirectUri + (redirectUri.contains("?") ? "&" : "?") + "code=" + code;
            if (state != null) {
                redirectUrl += "&state=" + URLEncoder.encode(state, StandardCharsets.UTF_8);
            }
            log.info("User {} authorized, redirecting with code", userId);
            return new RedirectView(redirectUrl);
        }
        
        // 用户未登录，重定向到登录页
        log.info("Redirecting to login with app_name: {}", appName);
        String loginUrl = "/login?client_id=" + clientId + 
               "&redirect_uri=" + URLEncoder.encode(redirectUri, StandardCharsets.UTF_8) +
               (state != null ? "&state=" + URLEncoder.encode(state, StandardCharsets.UTF_8) : "") +
               (nonce != null ? "&nonce=" + URLEncoder.encode(nonce, StandardCharsets.UTF_8) : "") +
               (appName != null ? "&app_name=" + URLEncoder.encode(appName, StandardCharsets.UTF_8) : "");
        log.info("Login URL: {}", loginUrl);
        return new RedirectView(loginUrl);
    }

    /**
     * 生成授权码并重定向到客户端
     * 登录成功后调用此端点
     */
    @GetMapping("/code")
    public RedirectView generateCode(
            @RequestParam("user_id") Long userId,
            @RequestParam("client_id") String clientId,
            @RequestParam("redirect_uri") String redirectUri,
            @RequestParam(value = "state", required = false) String state,
            @RequestParam(value = "nonce", required = false) String nonce) {
        
        String code = oauth2Service.generateAuthorizationCode(userId, clientId, nonce);
        
        // 构建重定向 URL
        StringBuilder redirectUrl = new StringBuilder(redirectUri);
        redirectUrl.append("?code=").append(code);
        if (state != null && !state.isEmpty()) {
            redirectUrl.append("&state=").append(URLEncoder.encode(state, StandardCharsets.UTF_8));
        }
        
        log.info("Authorization code generated for user {}, redirecting to {}", userId, redirectUri);
        return new RedirectView(redirectUrl.toString());
    }

    /**
     * 生成授权码 (JSON 响应，用于 AJAX 调用)
     */
    @PostMapping("/code")
    public ResponseEntity<?> generateCodeJson(
            @RequestParam("user_id") Long userId,
            @RequestParam("client_id") String clientId,
            @RequestParam(value = "nonce", required = false) String nonce,
            @RequestParam(value = "app_name", required = false) String appName) {
        
        // 检查策略（使用 app_name，如果没有则使用 client_id）
        String targetApp = (appName != null && !appName.isEmpty()) ? appName : clientId;
        Optional<User> userOpt = userService.findById(userId);
        if (userOpt.isPresent()) {
            var policyResult = policyCheckService.checkAccess(userOpt.get(), targetApp);
            if (!policyResult.isAllowed()) {
                log.warn("User {} denied access to app {}: {}", userId, targetApp, policyResult.getMessage());
                return ResponseEntity.status(403).body(Map.of(
                    "error", "access_denied",
                    "message", policyResult.getMessage()
                ));
            }
        }
        
        String code = oauth2Service.generateAuthorizationCode(userId, clientId, nonce);
        return ResponseEntity.ok(Map.of("code", code));
    }

    /**
     * Token 端点
     */
    @PostMapping("/token")
    public ResponseEntity<TokenResponse> token(@Valid @RequestBody TokenRequest request) {
        return ResponseEntity.ok(oauth2Service.token(request));
    }

    /**
     * Token 刷新
     */
    @PostMapping("/refresh")
    public ResponseEntity<TokenResponse> refresh(@RequestParam("refresh_token") String refreshToken) {
        return ResponseEntity.ok(oauth2Service.refresh(refreshToken));
    }

    /**
     * Token 撤销
     */
    @PostMapping("/revoke")
    public ResponseEntity<Void> revoke(@RequestParam("token") String token) {
        oauth2Service.revoke(token);
        return ResponseEntity.ok().build();
    }

    /**
     * 用户信息端点 (OIDC userinfo)
     */
    @GetMapping("/userinfo")
    public ResponseEntity<?> userinfo(@RequestHeader("Authorization") String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            return ResponseEntity.status(401).body(Map.of("error", "invalid_token"));
        }
        
        String token = authorization.substring(7);
        // 从 token 中解析用户信息
        try {
            Map<String, Object> userInfo = userService.getUserInfoFromToken(token);
            return ResponseEntity.ok(userInfo);
        } catch (Exception e) {
            log.error("Failed to get userinfo: {}", e.getMessage());
            return ResponseEntity.status(401).body(Map.of("error", "invalid_token"));
        }
    }

    /**
     * 注销端点 (OIDC logout)
     */
    @GetMapping("/logout")
    public RedirectView logout(
            @RequestParam(value = "id_token_hint", required = false) String idTokenHint,
            @RequestParam(value = "post_logout_redirect_uri", required = false) String postLogoutRedirectUri,
            HttpSession session) {
        
        // 清除会话
        session.invalidate();
        
        // 如果提供了 id_token，撤销它
        if (idTokenHint != null) {
            oauth2Service.revoke(idTokenHint);
        }
        
        log.info("User logged out");
        
        // 重定向到指定 URL 或默认登录页
        String redirectUrl = postLogoutRedirectUri != null ? postLogoutRedirectUri : "/login";
        return new RedirectView(redirectUrl);
    }

    @PostMapping("/logout")
    public ResponseEntity<?> logoutPost(
            @RequestParam(value = "token", required = false) String token,
            HttpSession session) {
        session.invalidate();
        if (token != null) {
            oauth2Service.revoke(token);
        }
        return ResponseEntity.ok(Map.of("message", "Logged out successfully"));
    }
}
