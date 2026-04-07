package proxy

import (
	"io"
	"log"
	"net"
	"net/http"
	"net/url"
	"strings"
	"time"

	"github.com/gin-gonic/gin"
	"github.com/zerotrust/gateway/internal/config"
)

type Handler struct {
	apps   []config.AppConfig
	client *http.Client
}

func NewHandler(apps []config.AppConfig) *Handler {
	// 验证所有 upstream URL
	for i, app := range apps {
		if err := validateUpstreamURL(app.Upstream); err != nil {
			log.Printf("[PROXY] Warning: invalid upstream URL for app %s: %v", app.Name, err)
		}
		apps[i] = app
	}

	return &Handler{
		apps: apps,
		client: &http.Client{
			Timeout: 30 * time.Second,
			Transport: &http.Transport{
				MaxIdleConns:        100,
				MaxIdleConnsPerHost: 10,
				IdleConnTimeout:     90 * time.Second,
			},
		},
	}
}

// validateUpstreamURL 验证 upstream URL 的合法性，防止 SSRF
func validateUpstreamURL(upstream string) error {
	u, err := url.Parse(upstream)
	if err != nil {
		return err
	}

	// 只允许 http 和 https 协议
	if u.Scheme != "http" && u.Scheme != "https" {
		return &validationError{"only http/https schemes allowed"}
	}

	// 检查是否是内部地址（在 Docker 环境中允许）
	host := u.Hostname()
	
	// 禁止访问 localhost 的敏感端口（除非是容器名）
	if host == "localhost" || host == "127.0.0.1" {
		// 在 Docker 环境中，localhost 指向容器自身，通常不应该使用
		log.Printf("[PROXY] Warning: upstream %s uses localhost, this may not work in Docker", upstream)
	}

	// 检查是否是私有 IP（在生产环境中可能需要限制）
	ip := net.ParseIP(host)
	if ip != nil {
		if ip.IsLoopback() {
			log.Printf("[PROXY] Warning: upstream %s uses loopback address", upstream)
		}
	}

	return nil
}

func (h *Handler) Handle(c *gin.Context) {
	app := h.matchApp(c)
	if app == nil {
		c.JSON(http.StatusNotFound, gin.H{
			"error":   "app_not_found",
			"message": "未找到匹配的应用",
		})
		return
	}

	c.Set("app_name", app.Name)
	h.proxyRequest(c, app)
}

func (h *Handler) matchApp(c *gin.Context) *config.AppConfig {
	host := c.Request.Host
	path := c.Request.URL.Path

	var bestMatch *config.AppConfig
	var bestMatchLen int

	for i := range h.apps {
		app := &h.apps[i]
		// 基于 Host 匹配
		if app.Host != "" && app.Host == host {
			return app
		}
		// 基于路径前缀匹配（选择最长匹配）
		if app.PathPrefix != "" && strings.HasPrefix(path, app.PathPrefix) {
			if len(app.PathPrefix) > bestMatchLen {
				bestMatch = app
				bestMatchLen = len(app.PathPrefix)
			}
		}
	}
	return bestMatch
}

func (h *Handler) proxyRequest(c *gin.Context, app *config.AppConfig) {
	upstream, err := url.Parse(app.Upstream)
	if err != nil {
		log.Printf("[PROXY] Invalid upstream URL: %v", err)
		c.JSON(http.StatusBadGateway, gin.H{"error": "invalid_upstream"})
		return
	}

	// 构建目标 URL
	targetURL := *upstream
	targetURL.Path = c.Request.URL.Path
	if app.PathPrefix != "" {
		targetURL.Path = strings.TrimPrefix(targetURL.Path, app.PathPrefix)
		if targetURL.Path == "" {
			targetURL.Path = "/"
		}
	}
	targetURL.RawQuery = c.Request.URL.RawQuery

	// 创建代理请求
	proxyReq, err := http.NewRequest(c.Request.Method, targetURL.String(), c.Request.Body)
	if err != nil {
		log.Printf("[PROXY] Failed to create request: %v", err)
		c.JSON(http.StatusBadGateway, gin.H{"error": "proxy_error"})
		return
	}

	// 复制原始 Header（排除 hop-by-hop headers）
	hopByHopHeaders := map[string]bool{
		"Connection":          true,
		"Keep-Alive":          true,
		"Proxy-Authenticate":  true,
		"Proxy-Authorization": true,
		"Te":                  true,
		"Trailers":            true,
		"Transfer-Encoding":   true,
		"Upgrade":             true,
	}

	for key, values := range c.Request.Header {
		if hopByHopHeaders[key] {
			continue
		}
		for _, value := range values {
			proxyReq.Header.Add(key, value)
		}
	}

	// 注入用户身份信息
	if userID := c.GetString("user_id"); userID != "" {
		proxyReq.Header.Set("X-User-ID", userID)
	}
	if username := c.GetString("username"); username != "" {
		proxyReq.Header.Set("X-Username", username)
	}
	proxyReq.Header.Set("X-Forwarded-For", c.ClientIP())
	proxyReq.Header.Set("X-Forwarded-Host", c.Request.Host)
	proxyReq.Header.Set("X-Forwarded-Proto", "http")
	if c.Request.TLS != nil {
		proxyReq.Header.Set("X-Forwarded-Proto", "https")
	}

	// 发送请求
	startTime := time.Now()
	resp, err := h.client.Do(proxyReq)
	if err != nil {
		log.Printf("[PROXY] Upstream request failed: %v", err)
		c.JSON(http.StatusBadGateway, gin.H{
			"error":   "upstream_error",
			"message": "后端服务不可用",
		})
		return
	}
	defer resp.Body.Close()

	log.Printf("[PROXY] %s %s -> %s %d (%dms)",
		c.Request.Method, c.Request.URL.Path, app.Name, resp.StatusCode, time.Since(startTime).Milliseconds())

	// 复制响应 Header（排除 hop-by-hop headers）
	for key, values := range resp.Header {
		if hopByHopHeaders[key] {
			continue
		}
		for _, value := range values {
			c.Header(key, value)
		}
	}

	c.Status(resp.StatusCode)
	io.Copy(c.Writer, resp.Body)
}

type validationError struct {
	message string
}

func (e *validationError) Error() string {
	return e.message
}
