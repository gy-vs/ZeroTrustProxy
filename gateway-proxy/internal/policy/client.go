package policy

import (
	"encoding/json"
	"log"
	"net/http"
	"sync"
	"time"
)

type AppPolicy struct {
	Name          string   `json:"name"`
	AllowedGroups []string `json:"allowedGroups"`
	AllowedCidrs  []string `json:"allowedCidrs"`
	RequireMfa    bool     `json:"requireMfa"`
	Priority      int      `json:"priority"`
	Enabled       bool     `json:"enabled"`
}

type PolicyClient struct {
	consoleURL string
	cache      map[string][]AppPolicy
	mu         sync.RWMutex
	client     *http.Client
	expiresAt  map[string]time.Time
}

var policyClient *PolicyClient

func Init(consoleURL string) {
	policyClient = &PolicyClient{
		consoleURL: consoleURL,
		cache:      make(map[string][]AppPolicy),
		client:     &http.Client{Timeout: 5 * time.Second},
		expiresAt:  make(map[string]time.Time),
	}
	go policyClient.refreshLoop()
	log.Printf("[POLICY] Client initialized, console URL: %s", consoleURL)
}

func GetPolicies(appName string) []AppPolicy {
	if policyClient == nil {
		log.Printf("[POLICY] Client not initialized")
		return nil
	}

	if appName == "" {
		return nil
	}

	policyClient.mu.RLock()
	policies, ok := policyClient.cache[appName]
	expires, hasExpiry := policyClient.expiresAt[appName]
	policyClient.mu.RUnlock()

	// 检查缓存是否有效
	if ok && hasExpiry && time.Now().Before(expires) {
		return policies
	}

	// 缓存不存在或已过期，重新获取
	if err := policyClient.fetchForApp(appName); err != nil {
		log.Printf("[POLICY] Failed to fetch policies for %s: %v", appName, err)
		// 如果有旧缓存，返回旧数据
		if ok {
			log.Printf("[POLICY] Using stale cache for %s", appName)
			return policies
		}
		return nil
	}

	policyClient.mu.RLock()
	policies = policyClient.cache[appName]
	policyClient.mu.RUnlock()
	return policies
}

func (c *PolicyClient) fetchForApp(appName string) error {
	url := c.consoleURL + "/api/policies/app/" + appName
	log.Printf("[POLICY] Fetching policies from %s", url)

	resp, err := c.client.Get(url)
	if err != nil {
		log.Printf("[POLICY] HTTP request failed: %v", err)
		return err
	}
	defer resp.Body.Close()

	if resp.StatusCode != http.StatusOK {
		log.Printf("[POLICY] Unexpected status code: %d", resp.StatusCode)
		return &httpError{StatusCode: resp.StatusCode}
	}

	var policies []AppPolicy
	if err := json.NewDecoder(resp.Body).Decode(&policies); err != nil {
		log.Printf("[POLICY] Failed to decode response: %v", err)
		return err
	}

	c.mu.Lock()
	c.cache[appName] = policies
	c.expiresAt[appName] = time.Now().Add(30 * time.Second)
	c.mu.Unlock()

	log.Printf("[POLICY] Loaded %d policies for %s", len(policies), appName)
	return nil
}

func (c *PolicyClient) refreshLoop() {
	ticker := time.NewTicker(30 * time.Second)
	for range ticker.C {
		c.mu.Lock()
		// 清除过期缓存
		now := time.Now()
		for app, expires := range c.expiresAt {
			if now.After(expires) {
				delete(c.cache, app)
				delete(c.expiresAt, app)
			}
		}
		c.mu.Unlock()
	}
}

type httpError struct {
	StatusCode int
}

func (e *httpError) Error() string {
	return "HTTP error"
}
