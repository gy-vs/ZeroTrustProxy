package middleware

import (
	"net"
	"net/http"

	"github.com/gin-gonic/gin"
	"github.com/zerotrust/gateway/internal/policy"
)

// PolicyContext 策略上下文
type PolicyContext struct {
	UserID    string
	Groups    []string
	SourceIP  string
	MFADone   bool
	AppName   string
}

// AppPolicy 应用访问策略
type AppPolicy struct {
	AppName        string
	AllowedGroups  []string
	AllowedIPCIDRs []string
	RequireMFA     bool
}

func PolicyEnforcer() gin.HandlerFunc {
	return func(c *gin.Context) {
		ctx := buildPolicyContext(c)
		
		// 获取应用策略（实际应从控制台API获取）
		policy := getAppPolicy(ctx.AppName)
		if policy == nil {
			c.Next()
			return
		}

		// 1. 检查用户组
		if !checkGroups(ctx.Groups, policy.AllowedGroups) {
			denyAccess(c, "用户组无权限访问此应用")
			return
		}

		// 2. 检查 IP 白名单
		if !checkIPAccess(ctx.SourceIP, policy.AllowedIPCIDRs) {
			denyAccess(c, "IP 地址不在允许范围内")
			return
		}

		// 3. 检查 MFA 状态
		if policy.RequireMFA && !ctx.MFADone {
			denyAccess(c, "此应用需要完成 MFA 验证")
			return
		}

		c.Next()
	}
}

func buildPolicyContext(c *gin.Context) *PolicyContext {
	groups, _ := c.Get("groups")
	groupList, _ := groups.([]string)
	
	mfaDone := false
	if val, exists := c.Get("mfa_done"); exists {
		if b, ok := val.(bool); ok {
			mfaDone = b
		}
	}

	return &PolicyContext{
		UserID:   c.GetString("user_id"),
		Groups:   groupList,
		SourceIP: c.ClientIP(),
		MFADone:  mfaDone,
		AppName:  c.GetString("app_name"),
	}
}

func getAppPolicy(appName string) *AppPolicy {
	policies := policy.GetPolicies(appName)
	if len(policies) == 0 {
		return nil
	}
	// 返回优先级最高的策略
	best := policies[0]
	for _, p := range policies[1:] {
		if p.Priority > best.Priority {
			best = p
		}
	}
	return &AppPolicy{
		AppName:        appName,
		AllowedGroups:  best.AllowedGroups,
		AllowedIPCIDRs: best.AllowedCidrs,
		RequireMFA:     best.RequireMfa,
	}
}

func checkGroups(userGroups, allowedGroups []string) bool {
	if len(allowedGroups) == 0 {
		return true
	}
	for _, ug := range userGroups {
		for _, ag := range allowedGroups {
			if ug == ag {
				return true
			}
		}
	}
	return false
}

func checkIPAccess(ip string, cidrs []string) bool {
	if len(cidrs) == 0 {
		return true
	}
	clientIP := net.ParseIP(ip)
	for _, cidr := range cidrs {
		_, network, err := net.ParseCIDR(cidr)
		if err != nil {
			continue
		}
		if network.Contains(clientIP) {
			return true
		}
	}
	return false
}

func denyAccess(c *gin.Context, reason string) {
	c.AbortWithStatusJSON(http.StatusForbidden, gin.H{
		"error":   "access_denied",
		"message": reason,
	})
}
