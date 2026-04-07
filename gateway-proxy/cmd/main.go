package main

import (
	"log"

	"github.com/zerotrust/gateway/internal/config"
	"github.com/zerotrust/gateway/internal/server"
)

func main() {
	cfg, err := config.Load("config/config.yaml")
	if err != nil {
		log.Fatalf("Failed to load config: %v", err)
	}

	srv := server.New(cfg)
	log.Printf("Gateway starting on :%d", cfg.Server.Port)
	if err := srv.Run(); err != nil {
		log.Fatalf("Server failed: %v", err)
	}
}
