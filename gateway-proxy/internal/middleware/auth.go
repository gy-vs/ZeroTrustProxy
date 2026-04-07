package middleware

import (
	"bytes"
	"crypto/rsa"
	"encoding/json"
	"errors"
	"io"
	"log"
	"net/http"
	"net/url"
	"strings"

	"github.com/gin-gonic/gin"
	"github.com/golang-jwt/jwt/v5"
	"github.com/zerotrust/gateway/internal/config"
)

type Claims struct {
	jwt.RegisteredClaims
	UserID   string   `json:"sub"`
	Username string   `json:"preferred_username"`
	Email    string   `json:"email"`
	Groups   []string `json:"groups"`
	MFADone  bool     `json:"mfa_done"`
}

var authConfig config.AuthConfig

func JWTAuth(authCfg config.AuthConfig) gin.HandlerFunc {
	authConfig = authCfg
	// 使用外部地址进行浏览器重定向，如果未配置则使用内部地址
	externalURL := authCfg.ExternalURL
	if externalURL == "" {
		externalURL = authCfg.CenterURL
	}
	return func(c *gin.Context) {
		// 跳过健康检查端点
		if c.Request.URL.Path == "/health" || c.Request.URL.Path == "/ready" {
			c.Next()
			return
		}

		// 检查是否是 OAuth 回调（带有 code 参数）
		code := c.Query("code")
		if code != "" {
			handleOAuthCallback(c, authCfg, code)
			return
		}

		// 先检查 cookie 中的 token
		tokenStr, err := c.Cookie("access_token")
		if err != nil {
			log.Printf("[AUTH] No cookie found: %v", err)
		} else if tokenStr != "" {
			log.Printf("[AUTH] Found cookie token (len=%d)", len(tokenStr))
		}
		
		if tokenStr == "" {
			// 再检查 Authorization header
			authHeader := c.GetHeader("Authorization")
			if authHeader != "" {
				tokenStr = strings.TrimPrefix(authHeader, "Bearer ")
				if tokenStr == authHeader {
					tokenStr = ""
				}
			}
		}

		if tokenStr == "" {
			redirectToLogin(c, externalURL)
			return
		}

		claims, err := parseToken(tokenStr)
		if err != nil {
			log.Printf("[AUTH] Token validation failed: %v", err)
			// 清除无效的 cookie
			c.SetCookie("access_token", "", -1, "/", "", false, true)
			redirectToLogin(c, externalURL)
			return
		}

		// 注入用户信息到上下文
		c.Set("user_id", claims.UserID)
		c.Set("username", claims.Username)
		c.Set("groups", claims.Groups)
		c.Set("mfa_done", claims.MFADone)
		c.Next()
	}
}

// handleOAuthCallback 处理 OAuth 回调，用 code 换取 token
func handleOAuthCallback(c *gin.Context, authCfg config.AuthConfig, code string) {
	// 保存原始路径用于重定向
	originalPath := c.Request.URL.Path
	if originalPath == "" {
		originalPath = "/"
	}
	
	log.Printf("[AUTH] OAuth callback for path: %s", originalPath)
	
	// 构建当前 URL（不带 code 参数）作为 redirect_uri
	scheme := "http"
	if c.Request.TLS != nil {
		scheme = "https"
	}
	
	// 移除 URL 中的 code 参数，构建 redirect_uri
	query := c.Request.URL.Query()
	query.Del("code")
	query.Del("state")
	cleanPath := originalPath
	if len(query) > 0 {
		cleanPath += "?" + query.Encode()
	}
	redirectUri := scheme + "://" + c.Request.Host + cleanPath

	// 用 code 换取 token
	tokenReq := map[string]string{
		"grant_type":    "authorization_code",
		"code":          code,
		"client_id":     "gateway",
		"client_secret": "gateway-secret-12345678",
		"redirect_uri":  redirectUri,
	}
	
	reqBody, _ := json.Marshal(tokenReq)
	tokenURL := authCfg.CenterURL + "/oauth2/token"
	
	log.Printf("[AUTH] Exchanging code for token at %s", tokenURL)
	
	resp, err := http.Post(tokenURL, "application/json", bytes.NewReader(reqBody))
	if err != nil {
		log.Printf("[AUTH] Token exchange failed: %v", err)
		c.AbortWithStatusJSON(http.StatusBadGateway, gin.H{"error": "token_exchange_failed"})
		return
	}
	defer resp.Body.Close()

	body, _ := io.ReadAll(resp.Body)
	
	if resp.StatusCode != http.StatusOK {
		log.Printf("[AUTH] Token exchange failed with status %d: %s", resp.StatusCode, string(body))
		c.AbortWithStatusJSON(http.StatusUnauthorized, gin.H{"error": "token_exchange_failed"})
		return
	}

	var tokenResp struct {
		AccessToken  string `json:"access_token"`
		RefreshToken string `json:"refresh_token"`
		ExpiresIn    int    `json:"expires_in"`
	}
	if err := json.Unmarshal(body, &tokenResp); err != nil {
		log.Printf("[AUTH] Failed to parse token response: %v", err)
		c.AbortWithStatusJSON(http.StatusInternalServerError, gin.H{"error": "invalid_token_response"})
		return
	}

	// 设置 cookie - 注意：domain 为空表示当前域名
	maxAge := 3600
	if tokenResp.ExpiresIn > 0 {
		maxAge = tokenResp.ExpiresIn
	}
	// 设置 cookie，HttpOnly=true 防止 XSS，Secure=false 因为是 HTTP
	c.SetCookie("access_token", tokenResp.AccessToken, maxAge, "/", "", false, false)
	
	log.Printf("[AUTH] Token obtained (len=%d), setting cookie and redirecting to %s", len(tokenResp.AccessToken), originalPath)
	
	// 重定向到原始路径（不带 code）
	c.Redirect(http.StatusFound, originalPath)
	c.Abort()
}

func parseToken(tokenStr string) (*Claims, error) {
	if jwksCache == nil {
		return nil, errors.New("JWKS cache not initialized")
	}

	// 先解析 token 获取 kid
	token, _, err := jwt.NewParser().ParseUnverified(tokenStr, &Claims{})
	if err != nil {
		return nil, err
	}

	kid, ok := token.Header["kid"].(string)
	if !ok {
		return nil, errors.New("missing kid in token header")
	}

	// 从 JWKS 缓存获取公钥
	publicKey, err := jwksCache.GetKey(kid)
	if err != nil {
		return nil, err
	}
	if publicKey == nil {
		return nil, errors.New("public key not found for kid: " + kid)
	}

	// 使用公钥验证 token
	token, err = jwt.ParseWithClaims(tokenStr, &Claims{}, func(token *jwt.Token) (interface{}, error) {
		if _, ok := token.Method.(*jwt.SigningMethodRSA); !ok {
			return nil, errors.New("unexpected signing method")
		}
		return publicKey, nil
	})
	if err != nil {
		return nil, err
	}

	if claims, ok := token.Claims.(*Claims); ok && token.Valid {
		return claims, nil
	}
	return nil, jwt.ErrSignatureInvalid
}

// NewAuthMiddleware creates a new auth middleware (for testing)
func NewAuthMiddleware(centerURL, jwksURL string) *AuthMiddleware {
	return &AuthMiddleware{
		centerURL: centerURL,
		jwksURL:   jwksURL,
	}
}

type AuthMiddleware struct {
	centerURL string
	jwksURL   string
}

func (m *AuthMiddleware) Handle(c *gin.Context) {
	authHeader := c.GetHeader("Authorization")
	if authHeader == "" {
		redirectToLogin(c, m.centerURL)
		return
	}

	tokenStr := strings.TrimPrefix(authHeader, "Bearer ")
	if tokenStr == authHeader {
		c.AbortWithStatusJSON(http.StatusUnauthorized, gin.H{"error": "invalid_token"})
		return
	}

	claims, err := parseToken(tokenStr)
	if err != nil {
		c.AbortWithStatusJSON(http.StatusUnauthorized, gin.H{"error": "invalid_token"})
		return
	}

	c.Set("user_id", claims.UserID)
	c.Set("username", claims.Username)
	c.Set("groups", claims.Groups)
	c.Set("mfa_done", claims.MFADone)
	c.Next()
}

func redirectToLogin(c *gin.Context, authCenterURL string) {
	// 构建完整的原始 URL
	scheme := "http"
	if c.Request.TLS != nil {
		scheme = "https"
	}
	originalURL := scheme + "://" + c.Request.Host + c.Request.URL.String()
	
	// 获取目标应用名称
	appName := c.GetString("app_name")
	
	// 构建 OAuth2 授权请求
	redirectURL := authCenterURL + "/oauth2/authorize" +
		"?client_id=gateway" +
		"&response_type=code" +
		"&redirect_uri=" + url.QueryEscape(originalURL)
	
	// 传递目标应用名称用于策略检查
	if appName != "" {
		redirectURL += "&app_name=" + url.QueryEscape(appName)
	}
	
	c.Redirect(http.StatusFound, redirectURL)
	c.Abort()
}

// extractBearerToken extracts token from Authorization header
func extractBearerToken(header string) (string, error) {
	if len(header) < 7 || header[:7] != "Bearer " {
		return "", errors.New("invalid authorization header")
	}
	token := header[7:]
	if token == "" {
		return "", errors.New("empty token")
	}
	return token, nil
}

// GetPublicKey returns the RSA public key for a given kid (for external use)
func GetPublicKey(kid string) (*rsa.PublicKey, error) {
	if jwksCache == nil {
		return nil, errors.New("JWKS cache not initialized")
	}
	return jwksCache.GetKey(kid)
}
