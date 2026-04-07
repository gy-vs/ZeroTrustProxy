package config

import (
	"os"

	"gopkg.in/yaml.v3"
)

type Config struct {
	Server       ServerConfig    `yaml:"server"`
	Auth         AuthConfig      `yaml:"auth"`
	Redis        RedisConfig     `yaml:"redis"`
	Console      ConsoleConfig   `yaml:"console"`
	Applications []AppConfig     `yaml:"applications"`
	RateLimit    RateLimitConfig `yaml:"rate_limit"`
}

type ConsoleConfig struct {
	URL string `yaml:"url"`
}

type ServerConfig struct {
	Port int `yaml:"port"`
}

type AuthConfig struct {
	CenterURL       string `yaml:"center_url"`
	ExternalURL     string `yaml:"external_url"`
	JWTPublicKeyURL string `yaml:"jwt_public_key_url"`
}

type RedisConfig struct {
	Addr     string `yaml:"addr"`
	Password string `yaml:"password"`
	DB       int    `yaml:"db"`
}

type AppConfig struct {
	Name       string `yaml:"name"`
	PathPrefix string `yaml:"path_prefix"`
	Host       string `yaml:"host"`
	Upstream   string `yaml:"upstream"`
}

type RateLimitConfig struct {
	Enabled           bool `yaml:"enabled"`
	RequestsPerSecond int  `yaml:"requests_per_second"`
	Burst             int  `yaml:"burst"`
}

func Load(path string) (*Config, error) {
	data, err := os.ReadFile(path)
	if err != nil {
		return nil, err
	}

	var cfg Config
	if err := yaml.Unmarshal(data, &cfg); err != nil {
		return nil, err
	}
	return &cfg, nil
}
