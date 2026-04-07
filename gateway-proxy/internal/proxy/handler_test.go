package proxy

import (
	"net/http"
	"net/http/httptest"
	"testing"

	"github.com/gin-gonic/gin"
	"github.com/zerotrust/gateway/internal/config"
)

func TestHandler_MatchApp(t *testing.T) {
	apps := []config.AppConfig{
		{Name: "app1", PathPrefix: "/app1", Upstream: "http://localhost:8081"},
		{Name: "app2", Host: "app2.example.com", Upstream: "http://localhost:8082"},
		{Name: "app3", PathPrefix: "/api/v1", Upstream: "http://localhost:8083"},
	}

	handler := NewHandler(apps)

	tests := []struct {
		name        string
		path        string
		host        string
		expectedApp string
	}{
		{
			name:        "match by path prefix",
			path:        "/app1/test",
			host:        "localhost",
			expectedApp: "app1",
		},
		{
			name:        "match by host",
			path:        "/any/path",
			host:        "app2.example.com",
			expectedApp: "app2",
		},
		{
			name:        "match longer path prefix",
			path:        "/api/v1/users",
			host:        "localhost",
			expectedApp: "app3",
		},
		{
			name:        "no match",
			path:        "/unknown/path",
			host:        "localhost",
			expectedApp: "",
		},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			gin.SetMode(gin.TestMode)
			w := httptest.NewRecorder()
			c, _ := gin.CreateTestContext(w)
			c.Request = httptest.NewRequest("GET", tt.path, nil)
			c.Request.Host = tt.host

			app := handler.matchApp(c)

			if tt.expectedApp == "" {
				if app != nil {
					t.Errorf("expected no match, got %s", app.Name)
				}
			} else {
				if app == nil {
					t.Errorf("expected %s, got nil", tt.expectedApp)
				} else if app.Name != tt.expectedApp {
					t.Errorf("expected %s, got %s", tt.expectedApp, app.Name)
				}
			}
		})
	}
}

func TestHandler_Handle_AppNotFound(t *testing.T) {
	gin.SetMode(gin.TestMode)
	
	handler := NewHandler([]config.AppConfig{
		{Name: "app1", PathPrefix: "/app1", Upstream: "http://localhost:8081"},
	})

	w := httptest.NewRecorder()
	c, _ := gin.CreateTestContext(w)
	c.Request = httptest.NewRequest("GET", "/unknown/path", nil)

	handler.Handle(c)

	if w.Code != http.StatusNotFound {
		t.Errorf("expected status 404, got %d", w.Code)
	}
}
