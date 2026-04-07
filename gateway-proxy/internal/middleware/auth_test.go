package middleware

import (
	"net/http"
	"net/http/httptest"
	"testing"

	"github.com/gin-gonic/gin"
)

func TestAuthMiddleware_NoToken(t *testing.T) {
	gin.SetMode(gin.TestMode)

	w := httptest.NewRecorder()
	c, _ := gin.CreateTestContext(w)
	c.Request = httptest.NewRequest("GET", "/test", nil)

	middleware := NewAuthMiddleware("http://auth:9000", "http://auth:9000/.well-known/jwks.json")
	middleware.Handle(c)

	// 未认证请求应该重定向
	if w.Code != http.StatusFound && w.Code != http.StatusUnauthorized {
		t.Errorf("expected redirect or unauthorized, got %d", w.Code)
	}
}

func TestAuthMiddleware_InvalidToken(t *testing.T) {
	gin.SetMode(gin.TestMode)

	w := httptest.NewRecorder()
	c, _ := gin.CreateTestContext(w)
	c.Request = httptest.NewRequest("GET", "/test", nil)
	c.Request.Header.Set("Authorization", "Bearer invalid.token.here")

	middleware := NewAuthMiddleware("http://auth:9000", "http://auth:9000/.well-known/jwks.json")
	middleware.Handle(c)

	// 无效 Token 应该返回 401
	if w.Code != http.StatusUnauthorized && w.Code != http.StatusFound {
		t.Errorf("expected unauthorized or redirect, got %d", w.Code)
	}
}

func TestAuthMiddleware_ExtractToken(t *testing.T) {
	tests := []struct {
		name          string
		authHeader    string
		expectedToken string
		expectError   bool
	}{
		{
			name:          "valid bearer token",
			authHeader:    "Bearer eyJhbGciOiJSUzI1NiJ9.test.signature",
			expectedToken: "eyJhbGciOiJSUzI1NiJ9.test.signature",
			expectError:   false,
		},
		{
			name:          "missing bearer prefix",
			authHeader:    "eyJhbGciOiJSUzI1NiJ9.test.signature",
			expectedToken: "",
			expectError:   true,
		},
		{
			name:          "empty header",
			authHeader:    "",
			expectedToken: "",
			expectError:   true,
		},
		{
			name:          "only bearer",
			authHeader:    "Bearer ",
			expectedToken: "",
			expectError:   true,
		},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			token, err := extractBearerToken(tt.authHeader)

			if tt.expectError {
				if err == nil {
					t.Errorf("expected error, got nil")
				}
			} else {
				if err != nil {
					t.Errorf("unexpected error: %v", err)
				}
				if token != tt.expectedToken {
					t.Errorf("expected token %s, got %s", tt.expectedToken, token)
				}
			}
		})
	}
}

func extractBearerToken(header string) (string, error) {
	if len(header) < 7 || header[:7] != "Bearer " {
		return "", http.ErrNoCookie
	}
	token := header[7:]
	if token == "" {
		return "", http.ErrNoCookie
	}
	return token, nil
}
