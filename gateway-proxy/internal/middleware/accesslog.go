package middleware

import (
	"log"
	"time"

	"github.com/gin-gonic/gin"
	"github.com/zerotrust/gateway/internal/audit"
)

type AccessLogEntry struct {
	Timestamp   time.Time `json:"timestamp"`
	UserID      string    `json:"user_id"`
	Username    string    `json:"username"`
	SourceIP    string    `json:"source_ip"`
	Method      string    `json:"method"`
	Path        string    `json:"path"`
	AppName     string    `json:"app_name"`
	StatusCode  int       `json:"status_code"`
	Latency     int64     `json:"latency_ms"`
	UserAgent   string    `json:"user_agent"`
	Allowed     bool      `json:"allowed"`
	DenyReason  string    `json:"deny_reason,omitempty"`
}

func AccessLog() gin.HandlerFunc {
	return func(c *gin.Context) {
		start := time.Now()
		c.Next()

		entry := AccessLogEntry{
			Timestamp:  start,
			UserID:     c.GetString("user_id"),
			Username:   c.GetString("username"),
			SourceIP:   c.ClientIP(),
			Method:     c.Request.Method,
			Path:       c.Request.URL.Path,
			AppName:    c.GetString("app_name"),
			StatusCode: c.Writer.Status(),
			Latency:    time.Since(start).Milliseconds(),
			UserAgent:  c.Request.UserAgent(),
			Allowed:    c.Writer.Status() < 400,
			DenyReason: c.GetString("deny_reason"),
		}

		// TODO: 发送到控制台审计日志接口
		sendToAuditLog(entry)
	}
}

func sendToAuditLog(entry AccessLogEntry) {
	log.Printf("[ACCESS] user=%s ip=%s method=%s path=%s status=%d latency=%dms",
		entry.Username, entry.SourceIP, entry.Method, entry.Path, entry.StatusCode, entry.Latency)
	
	audit.Send(audit.AccessLogEntry{
		Timestamp:  entry.Timestamp,
		UserID:     entry.UserID,
		Username:   entry.Username,
		SourceIP:   entry.SourceIP,
		Method:     entry.Method,
		Path:       entry.Path,
		AppName:    entry.AppName,
		StatusCode: entry.StatusCode,
		LatencyMs:  entry.Latency,
		UserAgent:  entry.UserAgent,
		Allowed:    entry.Allowed,
		DenyReason: entry.DenyReason,
	})
}
