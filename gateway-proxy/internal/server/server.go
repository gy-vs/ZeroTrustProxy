package server

import (
	"fmt"

	"github.com/gin-gonic/gin"
	"github.com/zerotrust/gateway/internal/audit"
	"github.com/zerotrust/gateway/internal/config"
	"github.com/zerotrust/gateway/internal/health"
	"github.com/zerotrust/gateway/internal/middleware"
	"github.com/zerotrust/gateway/internal/policy"
	"github.com/zerotrust/gateway/internal/proxy"
)

type Server struct {
	cfg    *config.Config
	engine *gin.Engine
}

func New(cfg *config.Config) *Server {
	gin.SetMode(gin.ReleaseMode)
	engine := gin.New()
	engine.Use(gin.Recovery())

	// 初始化外部客户端
	policy.Init(cfg.Console.URL)
	audit.Init(cfg.Console.URL)
	middleware.InitJWKSCache(cfg.Auth.JWTPublicKeyURL)

	s := &Server{cfg: cfg, engine: engine}
	s.setupMiddleware()
	s.setupRoutes()
	return s
}

func (s *Server) setupMiddleware() {
	// 访问日志
	s.engine.Use(middleware.AccessLog())
	// 限流
	if s.cfg.RateLimit.Enabled {
		s.engine.Use(middleware.RateLimit(s.cfg.RateLimit.RequestsPerSecond, s.cfg.RateLimit.Burst))
	}
	// 应用匹配（设置 app_name）
	s.engine.Use(middleware.AppMatcher(s.cfg.Applications))
	// JWT 认证
	s.engine.Use(middleware.JWTAuth(s.cfg.Auth))
	// 零信任策略执行
	s.engine.Use(middleware.PolicyEnforcer())
}

func (s *Server) setupRoutes() {
	health.RegisterRoutes(s.engine)
	proxyHandler := proxy.NewHandler(s.cfg.Applications)
	s.engine.NoRoute(proxyHandler.Handle)
}

func (s *Server) Run() error {
	return s.engine.Run(fmt.Sprintf(":%d", s.cfg.Server.Port))
}
