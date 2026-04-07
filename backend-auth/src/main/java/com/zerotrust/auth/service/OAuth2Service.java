package com.zerotrust.auth.service;

import com.zerotrust.auth.dto.*;
import com.zerotrust.auth.entity.OAuthClient;
import com.zerotrust.auth.entity.User;
import com.zerotrust.auth.repository.OAuthClientRepository;
import com.zerotrust.auth.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class OAuth2Service {

    private final OAuthClientRepository clientRepository;
    private final UserRepository userRepository;
    private final TokenService tokenService;
    private final StringRedisTemplate redisTemplate;
    private final AuditLogService auditLogService;

    private static final String AUTH_CODE_PREFIX = "auth_code:";
    private static final String REFRESH_TOKEN_PREFIX = "refresh_token:";
    private static final String TOKEN_BLACKLIST_PREFIX = "token_blacklist:";

    public ResponseEntity<?> authorize(AuthorizeRequest request) {
        // 验证 client
        OAuthClient client = clientRepository.findByClientId(request.getClientId())
                .orElseThrow(() -> new RuntimeException("Invalid client_id"));

        if (!client.getRedirectUri().equals(request.getRedirectUri())) {
            throw new RuntimeException("Invalid redirect_uri");
        }

        // 返回登录页面信息（实际应重定向到登录页）
        return ResponseEntity.ok(new AuthorizeResponse(
                client.getName(),
                request.getState(),
                request.getRedirectUri()
        ));
    }

    public boolean validateClient(String clientId, String redirectUri) {
        Optional<OAuthClient> clientOpt = clientRepository.findByClientId(clientId);
        if (clientOpt.isEmpty()) {
            return false;
        }
        OAuthClient client = clientOpt.get();
        return client.getRedirectUri().equals(redirectUri);
    }

    public Optional<OAuthClient> getClient(String clientId) {
        return clientRepository.findByClientId(clientId);
    }

    public String generateAuthorizationCode(String clientId, Long userId, String redirectUri, String state) {
        String code = UUID.randomUUID().toString();
        String key = AUTH_CODE_PREFIX + code;
        String value = userId + ":" + clientId + ":" + redirectUri;
        redisTemplate.opsForValue().set(key, value, 5, TimeUnit.MINUTES);
        log.info("Generated authorization code for user {} client {}", userId, clientId);
        return code;
    }

    public String generateAuthorizationCode(Long userId, String clientId, String nonce) {
        String code = UUID.randomUUID().toString();
        String key = AUTH_CODE_PREFIX + code;
        String value = userId + ":" + clientId + ":" + (nonce != null ? nonce : "");
        redisTemplate.opsForValue().set(key, value, 5, TimeUnit.MINUTES);
        log.info("Generated authorization code for user {} client {}", userId, clientId);
        return code;
    }

    public AuthCodeData validateAuthorizationCode(String code, String clientId, String redirectUri) {
        String key = AUTH_CODE_PREFIX + code;
        String value = redisTemplate.opsForValue().get(key);
        if (value == null) {
            return null;
        }
        String[] parts = value.split(":");
        if (parts.length < 2) {
            return null;
        }
        Long userId = Long.parseLong(parts[0]);
        String storedClientId = parts[1];
        String storedRedirectUri = parts.length > 2 ? parts[2] : "";
        
        if (!storedClientId.equals(clientId)) {
            return null;
        }
        
        // 删除已使用的授权码
        redisTemplate.delete(key);
        
        return new AuthCodeData(userId, clientId, storedRedirectUri);
    }

    public TokenResponse token(TokenRequest request) {
        if ("authorization_code".equals(request.getGrantType())) {
            return exchangeAuthorizationCode(request);
        } else if ("refresh_token".equals(request.getGrantType())) {
            return refresh(request.getRefreshToken());
        }
        throw new RuntimeException("Unsupported grant_type: " + request.getGrantType());
    }

    private TokenResponse exchangeAuthorizationCode(TokenRequest request) {
        // 验证 client
        OAuthClient client = clientRepository.findByClientId(request.getClientId())
                .orElseThrow(() -> new RuntimeException("Invalid client"));

        if (!client.getClientSecret().equals(request.getClientSecret())) {
            throw new RuntimeException("Invalid client_secret");
        }

        // 验证授权码
        String key = AUTH_CODE_PREFIX + request.getCode();
        log.info("Looking up authorization code: {}", key);
        String value = redisTemplate.opsForValue().get(key);
        if (value == null) {
            log.warn("Authorization code not found or already used: {}", request.getCode());
            throw new RuntimeException("Invalid or expired authorization code");
        }
        log.info("Found authorization code value: {}", value);
        redisTemplate.delete(key);

        String[] parts = value.split(":");
        Long userId = Long.parseLong(parts[0]);
        String nonce = parts.length > 2 ? parts[2] : null;

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        boolean mfaDone = !user.isMfaEnabled() || !client.isRequireMfa();

        String refreshToken = tokenService.generateRefreshToken(user);
        
        // 存储 refresh token 关联信息
        String refreshKey = REFRESH_TOKEN_PREFIX + refreshToken.hashCode();
        redisTemplate.opsForValue().set(refreshKey, userId.toString(), 7, TimeUnit.DAYS);

        log.info("Token issued for user {} via authorization_code", user.getUsername());
        auditLogService.logTokenIssued(userId, "ACCESS_TOKEN");

        return TokenResponse.builder()
                .accessToken(tokenService.generateAccessToken(user, mfaDone))
                .refreshToken(refreshToken)
                .idToken(tokenService.generateIdToken(user, nonce))
                .tokenType("Bearer")
                .expiresIn(3600)
                .build();
    }

    public TokenResponse refresh(String refreshToken) {
        if (refreshToken == null || refreshToken.isEmpty()) {
            throw new RuntimeException("Refresh token is required");
        }

        // 检查 token 是否在黑名单中
        String blacklistKey = TOKEN_BLACKLIST_PREFIX + refreshToken.hashCode();
        if (Boolean.TRUE.equals(redisTemplate.hasKey(blacklistKey))) {
            throw new RuntimeException("Refresh token has been revoked");
        }

        // 验证 refresh token 并获取用户信息
        String refreshKey = REFRESH_TOKEN_PREFIX + refreshToken.hashCode();
        String userIdStr = redisTemplate.opsForValue().get(refreshKey);
        
        if (userIdStr == null) {
            // 尝试从 token 本身解析（如果是 JWT 格式）
            try {
                Long userId = tokenService.getUserIdFromRefreshToken(refreshToken);
                if (userId == null) {
                    throw new RuntimeException("Invalid refresh token");
                }
                userIdStr = userId.toString();
            } catch (Exception e) {
                throw new RuntimeException("Invalid or expired refresh token");
            }
        }

        Long userId = Long.parseLong(userIdStr);
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        // 生成新的 token
        String newRefreshToken = tokenService.generateRefreshToken(user);
        
        // 使旧的 refresh token 失效
        redisTemplate.delete(refreshKey);
        
        // 存储新的 refresh token
        String newRefreshKey = REFRESH_TOKEN_PREFIX + newRefreshToken.hashCode();
        redisTemplate.opsForValue().set(newRefreshKey, userId.toString(), 7, TimeUnit.DAYS);

        log.info("Token refreshed for user {}", user.getUsername());
        auditLogService.logTokenIssued(userId, "REFRESH_TOKEN");

        return TokenResponse.builder()
                .accessToken(tokenService.generateAccessToken(user, true))
                .refreshToken(newRefreshToken)
                .tokenType("Bearer")
                .expiresIn(3600)
                .build();
    }

    public void revoke(String token) {
        if (token == null || token.isEmpty()) {
            return;
        }

        // 将 token 加入黑名单
        String blacklistKey = TOKEN_BLACKLIST_PREFIX + token.hashCode();
        redisTemplate.opsForValue().set(blacklistKey, "revoked", 7, TimeUnit.DAYS);

        // 如果是 refresh token，也删除其关联信息
        String refreshKey = REFRESH_TOKEN_PREFIX + token.hashCode();
        redisTemplate.delete(refreshKey);

        log.info("Token revoked");
        auditLogService.logTokenRevoked(null);
    }

    public boolean isTokenRevoked(String token) {
        String blacklistKey = TOKEN_BLACKLIST_PREFIX + token.hashCode();
        return Boolean.TRUE.equals(redisTemplate.hasKey(blacklistKey));
    }

    // 内部类用于返回授权码数据
    public static class AuthCodeData {
        private final Long userId;
        private final String clientId;
        private final String redirectUri;

        public AuthCodeData(Long userId, String clientId, String redirectUri) {
            this.userId = userId;
            this.clientId = clientId;
            this.redirectUri = redirectUri;
        }

        public Long getUserId() { return userId; }
        public String getClientId() { return clientId; }
        public String getRedirectUri() { return redirectUri; }
    }
}
