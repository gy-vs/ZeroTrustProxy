package middleware

import (
	"crypto/rsa"
	"encoding/base64"
	"encoding/json"
	"errors"
	"log"
	"math/big"
	"net/http"
	"sync"
	"time"
)

type JWKS struct {
	Keys []JWK `json:"keys"`
}

type JWK struct {
	Kty string `json:"kty"`
	Kid string `json:"kid"`
	Use string `json:"use"`
	Alg string `json:"alg"`
	N   string `json:"n"`
	E   string `json:"e"`
}

type JWKSCache struct {
	mu        sync.RWMutex
	keys      map[string]*rsa.PublicKey
	expiresAt time.Time
	jwksURL   string
	client    *http.Client
}

var jwksCache *JWKSCache

func InitJWKSCache(jwksURL string) {
	jwksCache = &JWKSCache{
		keys:    make(map[string]*rsa.PublicKey),
		jwksURL: jwksURL,
		client:  &http.Client{Timeout: 10 * time.Second},
	}
	// 初始化时立即加载一次
	if err := jwksCache.refresh(); err != nil {
		log.Printf("[JWKS] Initial refresh failed: %v (will retry on first request)", err)
	} else {
		log.Printf("[JWKS] Cache initialized with %d keys", len(jwksCache.keys))
	}
	// 启动后台刷新
	go jwksCache.refreshLoop()
}

func (c *JWKSCache) GetKey(kid string) (*rsa.PublicKey, error) {
	c.mu.RLock()
	if time.Now().Before(c.expiresAt) {
		if key, ok := c.keys[kid]; ok {
			c.mu.RUnlock()
			return key, nil
		}
	}
	c.mu.RUnlock()

	// 缓存过期或 key 不存在，刷新缓存
	if err := c.refresh(); err != nil {
		return nil, err
	}

	c.mu.RLock()
	defer c.mu.RUnlock()
	if key, ok := c.keys[kid]; ok {
		return key, nil
	}
	return nil, errors.New("key not found: " + kid)
}

func (c *JWKSCache) refresh() error {
	c.mu.Lock()
	defer c.mu.Unlock()

	log.Printf("[JWKS] Refreshing from %s", c.jwksURL)
	resp, err := c.client.Get(c.jwksURL)
	if err != nil {
		log.Printf("[JWKS] Failed to fetch: %v", err)
		return err
	}
	defer resp.Body.Close()

	if resp.StatusCode != http.StatusOK {
		log.Printf("[JWKS] Unexpected status: %d", resp.StatusCode)
		return errors.New("JWKS endpoint returned non-200 status")
	}

	var jwks JWKS
	if err := json.NewDecoder(resp.Body).Decode(&jwks); err != nil {
		log.Printf("[JWKS] Failed to decode: %v", err)
		return err
	}

	c.keys = make(map[string]*rsa.PublicKey)
	for _, jwk := range jwks.Keys {
		if jwk.Kty != "RSA" {
			continue
		}
		key, err := jwkToRSAPublicKey(jwk)
		if err != nil {
			log.Printf("[JWKS] Failed to parse key %s: %v", jwk.Kid, err)
			continue
		}
		c.keys[jwk.Kid] = key
		log.Printf("[JWKS] Loaded key: %s", jwk.Kid)
	}
	c.expiresAt = time.Now().Add(time.Hour)
	return nil
}

func (c *JWKSCache) refreshLoop() {
	ticker := time.NewTicker(30 * time.Minute)
	for range ticker.C {
		if err := c.refresh(); err != nil {
			log.Printf("[JWKS] Background refresh failed: %v", err)
		}
	}
}

func jwkToRSAPublicKey(jwk JWK) (*rsa.PublicKey, error) {
	nBytes, err := base64.RawURLEncoding.DecodeString(jwk.N)
	if err != nil {
		return nil, err
	}
	eBytes, err := base64.RawURLEncoding.DecodeString(jwk.E)
	if err != nil {
		return nil, err
	}

	n := new(big.Int).SetBytes(nBytes)
	e := int(new(big.Int).SetBytes(eBytes).Int64())

	return &rsa.PublicKey{N: n, E: e}, nil
}
