package middleware

import (
	"net/http"
	"sync"
	"time"

	"github.com/gin-gonic/gin"
)

type rateLimiter struct {
	mu       sync.Mutex
	tokens   map[string]*bucket
	rate     int
	burst    int
}

type bucket struct {
	tokens    float64
	lastTime  time.Time
}

var limiter *rateLimiter

func RateLimit(rate, burst int) gin.HandlerFunc {
	limiter = &rateLimiter{
		tokens: make(map[string]*bucket),
		rate:   rate,
		burst:  burst,
	}

	return func(c *gin.Context) {
		ip := c.ClientIP()
		if !limiter.allow(ip) {
			c.AbortWithStatusJSON(http.StatusTooManyRequests, gin.H{
				"error":   "rate_limit_exceeded",
				"message": "请求过于频繁，请稍后重试",
			})
			return
		}
		c.Next()
	}
}

func (r *rateLimiter) allow(key string) bool {
	r.mu.Lock()
	defer r.mu.Unlock()

	now := time.Now()
	b, exists := r.tokens[key]
	if !exists {
		r.tokens[key] = &bucket{
			tokens:   float64(r.burst - 1),
			lastTime: now,
		}
		return true
	}

	// 令牌桶算法
	elapsed := now.Sub(b.lastTime).Seconds()
	b.tokens += elapsed * float64(r.rate)
	if b.tokens > float64(r.burst) {
		b.tokens = float64(r.burst)
	}
	b.lastTime = now

	if b.tokens < 1 {
		return false
	}
	b.tokens--
	return true
}
