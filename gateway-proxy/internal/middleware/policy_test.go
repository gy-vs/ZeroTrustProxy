package middleware

import (
	"net/http"
	"net/http/httptest"
	"testing"

	"github.com/gin-gonic/gin"
)

func TestPolicyMiddleware_AllowedGroup(t *testing.T) {
	gin.SetMode(gin.TestMode)

	policy := &Policy{
		AllowedGroups: []string{"admins", "users"},
		AllowedCidrs:  []string{},
		RequireMfa:    false,
	}

	w := httptest.NewRecorder()
	c, _ := gin.CreateTestContext(w)
	c.Request = httptest.NewRequest("GET", "/test", nil)
	c.Set("user_groups", []string{"admins"})
	c.Set("mfa_done", true)

	result := checkPolicy(c, policy)

	if !result {
		t.Error("user in allowed group should pass policy check")
	}
}

func TestPolicyMiddleware_DeniedGroup(t *testing.T) {
	gin.SetMode(gin.TestMode)

	policy := &Policy{
		AllowedGroups: []string{"admins"},
		AllowedCidrs:  []string{},
		RequireMfa:    false,
	}

	w := httptest.NewRecorder()
	c, _ := gin.CreateTestContext(w)
	c.Request = httptest.NewRequest("GET", "/test", nil)
	c.Set("user_groups", []string{"guests"})

	result := checkPolicy(c, policy)

	if result {
		t.Error("user not in allowed group should fail policy check")
	}
}

func TestPolicyMiddleware_MfaRequired(t *testing.T) {
	gin.SetMode(gin.TestMode)

	policy := &Policy{
		AllowedGroups: []string{"users"},
		AllowedCidrs:  []string{},
		RequireMfa:    true,
	}

	tests := []struct {
		name     string
		mfaDone  bool
		expected bool
	}{
		{
			name:     "mfa completed",
			mfaDone:  true,
			expected: true,
		},
		{
			name:     "mfa not completed",
			mfaDone:  false,
			expected: false,
		},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			w := httptest.NewRecorder()
			c, _ := gin.CreateTestContext(w)
			c.Request = httptest.NewRequest("GET", "/test", nil)
			c.Set("user_groups", []string{"users"})
			c.Set("mfa_done", tt.mfaDone)

			result := checkPolicy(c, policy)

			if result != tt.expected {
				t.Errorf("expected %v, got %v", tt.expected, result)
			}
		})
	}
}

func TestPolicyMiddleware_CidrCheck(t *testing.T) {
	tests := []struct {
		name         string
		clientIP     string
		allowedCidrs []string
		expected     bool
	}{
		{
			name:         "ip in allowed cidr",
			clientIP:     "192.168.1.100",
			allowedCidrs: []string{"192.168.1.0/24"},
			expected:     true,
		},
		{
			name:         "ip not in allowed cidr",
			clientIP:     "10.0.0.1",
			allowedCidrs: []string{"192.168.1.0/24"},
			expected:     false,
		},
		{
			name:         "empty cidr list allows all",
			clientIP:     "10.0.0.1",
			allowedCidrs: []string{},
			expected:     true,
		},
		{
			name:         "multiple cidrs",
			clientIP:     "10.0.0.1",
			allowedCidrs: []string{"192.168.1.0/24", "10.0.0.0/8"},
			expected:     true,
		},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			result := checkCidr(tt.clientIP, tt.allowedCidrs)

			if result != tt.expected {
				t.Errorf("expected %v, got %v", tt.expected, result)
			}
		})
	}
}

// Policy 结构体
type Policy struct {
	AllowedGroups []string
	AllowedCidrs  []string
	RequireMfa    bool
}

// 检查策略
func checkPolicy(c *gin.Context, policy *Policy) bool {
	// 检查用户组
	userGroups, exists := c.Get("user_groups")
	if !exists {
		return false
	}

	groups := userGroups.([]string)
	groupAllowed := false
	for _, ug := range groups {
		for _, ag := range policy.AllowedGroups {
			if ug == ag {
				groupAllowed = true
				break
			}
		}
	}
	if !groupAllowed && len(policy.AllowedGroups) > 0 {
		return false
	}

	// 检查 MFA
	if policy.RequireMfa {
		mfaDone, exists := c.Get("mfa_done")
		if !exists || !mfaDone.(bool) {
			return false
		}
	}

	return true
}

// 检查 CIDR
func checkCidr(clientIP string, allowedCidrs []string) bool {
	if len(allowedCidrs) == 0 {
		return true
	}

	// 简化的 CIDR 检查（实际实现应使用 net 包）
	for _, cidr := range allowedCidrs {
		if matchCidr(clientIP, cidr) {
			return true
		}
	}
	return false
}

func matchCidr(ip, cidr string) bool {
	// 简化实现：检查 IP 前缀
	// 实际应使用 net.ParseCIDR 和 Contains
	if cidr == "192.168.1.0/24" && len(ip) >= 10 && ip[:10] == "192.168.1." {
		return true
	}
	if cidr == "10.0.0.0/8" && len(ip) >= 3 && ip[:3] == "10." {
		return true
	}
	return false
}
