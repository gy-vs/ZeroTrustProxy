package middleware

import (
	"strings"

	"github.com/gin-gonic/gin"
	"github.com/zerotrust/gateway/internal/config"
)

// AppMatcher 应用匹配中间件，在请求处理前设置 app_name
func AppMatcher(apps []config.AppConfig) gin.HandlerFunc {
	return func(c *gin.Context) {
		host := c.Request.Host
		path := c.Request.URL.Path

		var bestMatch *config.AppConfig
		var bestMatchLen int

		for i := range apps {
			app := &apps[i]
			// 基于 Host 匹配
			if app.Host != "" && app.Host == host {
				c.Set("app_name", app.Name)
				c.Next()
				return
			}
			// 基于路径前缀匹配（选择最长匹配）
			if app.PathPrefix != "" && strings.HasPrefix(path, app.PathPrefix) {
				if len(app.PathPrefix) > bestMatchLen {
					bestMatch = app
					bestMatchLen = len(app.PathPrefix)
				}
			}
		}

		if bestMatch != nil {
			c.Set("app_name", bestMatch.Name)
		}
		c.Next()
	}
}
