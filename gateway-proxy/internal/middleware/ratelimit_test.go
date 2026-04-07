package middleware

import (
	"net/http"
	"net/http/httptest"
	"testing"

	"github.com/gin-gonic/gin"
)

func TestRateLimitMiddleware_AllowRequest(t *testing.T) {
	gin.SetMode(gin.TestMode)

	limiter := NewRateLimiter(100, 200)

	w := httptest.NewRecorder()
	c, _ := gin.CreateTestContext(w)
	c.Request = httptest.NewRequest("GET", "/test", nil)
	c.Request.RemoteAddr = "192.168.1.1:12345"

	limiter.Handle(c)

	// 第一个请求应该被允许
	if c.IsAborted() {
		t.Error("first request should be allowed")
	}
}

func TestRateLimitMiddleware_BlockExcessiveRequests(t *testing.T) {
	gin.SetMode(gin.TestMode)

	// 创建一个非常小的限流器
	limiter := NewRateLimiter(1, 1)

	// 发送多个请求
	blocked := false
	for i := 0; i < 10; i++ {
		w := httptest.NewRecorder()
		c, _ := gin.CreateTestContext(w)
		c.Request = httptest.NewRequest("GET", "/test", nil)
		c.Request.RemoteAddr = "192.168.1.1:12345"

		limiter.Handle(c)

		if w.Code == http.StatusTooManyRequests {
			blocked = true
			break
		}
	}

	if !blocked {
		t.Error("rate limiter should block excessive requests")
	}
}

func TestRateLimitMiddleware_DifferentIPs(t *testing.T) {
	gin.SetMode(gin.TestMode)

	limiter := NewRateLimiter(1, 1)

	// 不同 IP 应该有独立的限流桶
	ips := []string{"192.168.1.1:12345", "192.168.1.2:12345", "192.168.1.3:12345"}

	for _, ip := range ips {
		w := httptest.NewRecorder()
		c, _ := gin.CreateTestContext(w)
		c.Request = httptest.NewRequest("GET", "/test", nil)
		c.Request.RemoteAddr = ip

		limiter.Handle(c)

		// 每个 IP 的第一个请求应该被允许
		if c.IsAborted() {
			t.Errorf("first request from %s should be allowed", ip)
		}
	}
}

func TestGetClientIP(t *testing.T) {
	tests := []struct {
		name       string
		remoteAddr string
		xForwarded string
		expected   string
	}{
		{
			name:       "remote addr only",
			remoteAddr: "192.168.1.1:12345",
			xForwarded: "",
			expected:   "192.168.1.1",
		},
		{
			name:       "x-forwarded-for",
			remoteAddr: "10.0.0.1:12345",
			xForwarded: "192.168.1.1",
			expected:   "192.168.1.1",
		},
		{
			name:       "x-forwarded-for multiple",
			remoteAddr: "10.0.0.1:12345",
			xForwarded: "192.168.1.1, 10.0.0.2",
			expected:   "192.168.1.1",
		},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			gin.SetMode(gin.TestMode)
			w := httptest.NewRecorder()
			c, _ := gin.CreateTestContext(w)
			c.Request = httptest.NewRequest("GET", "/test", nil)
			c.Request.RemoteAddr = tt.remoteAddr
			if tt.xForwarded != "" {
				c.Request.Header.Set("X-Forwarded-For", tt.xForwarded)
			}

			ip := getClientIP(c)

			if ip != tt.expected {
				t.Errorf("expected %s, got %s", tt.expected, ip)
			}
		})
	}
}

func getClientIP(c *gin.Context) string {
	// 优先使用 X-Forwarded-For
	if xff := c.GetHeader("X-Forwarded-For"); xff != "" {
		// 取第一个 IP
		for i := 0; i < len(xff); i++ {
			if xff[i] == ',' {
				return xff[:i]
			}
		}
		return xff
	}

	// 从 RemoteAddr 提取 IP
	addr := c.Request.RemoteAddr
	for i := len(addr) - 1; i >= 0; i-- {
		if addr[i] == ':' {
			return addr[:i]
		}
	}
	return addr
}
