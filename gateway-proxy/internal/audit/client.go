package audit

import (
	"bytes"
	"encoding/json"
	"log"
	"net/http"
	"sync"
	"time"
)

type AccessLogEntry struct {
	Timestamp  time.Time `json:"timestamp"`
	UserID     string    `json:"userId"`
	Username   string    `json:"username"`
	SourceIP   string    `json:"sourceIp"`
	Method     string    `json:"method"`
	Path       string    `json:"path"`
	AppName    string    `json:"appName"`
	StatusCode int       `json:"statusCode"`
	LatencyMs  int64     `json:"latencyMs"`
	UserAgent  string    `json:"userAgent"`
	Allowed    bool      `json:"allowed"`
	DenyReason string    `json:"denyReason,omitempty"`
}

type AuditClient struct {
	consoleURL  string
	buffer      []AccessLogEntry
	failedQueue []AccessLogEntry
	mu          sync.Mutex
	client      *http.Client
	maxRetries  int
	retryDelay  time.Duration
}

var auditClient *AuditClient

func Init(consoleURL string) {
	auditClient = &AuditClient{
		consoleURL:  consoleURL,
		buffer:      make([]AccessLogEntry, 0, 100),
		failedQueue: make([]AccessLogEntry, 0, 1000),
		client:      &http.Client{Timeout: 5 * time.Second},
		maxRetries:  3,
		retryDelay:  time.Second,
	}
	go auditClient.flushLoop()
	go auditClient.retryLoop()
	log.Printf("[AUDIT] Client initialized, console URL: %s", consoleURL)
}

func Send(entry AccessLogEntry) {
	if auditClient == nil {
		log.Printf("[AUDIT] Client not initialized, dropping log entry")
		return
	}
	auditClient.mu.Lock()
	auditClient.buffer = append(auditClient.buffer, entry)
	shouldFlush := len(auditClient.buffer) >= 50
	auditClient.mu.Unlock()

	if shouldFlush {
		go auditClient.flush()
	}
}

func (c *AuditClient) flushLoop() {
	ticker := time.NewTicker(5 * time.Second)
	for range ticker.C {
		c.flush()
	}
}

func (c *AuditClient) retryLoop() {
	ticker := time.NewTicker(30 * time.Second)
	for range ticker.C {
		c.retryFailed()
	}
}

func (c *AuditClient) flush() {
	c.mu.Lock()
	if len(c.buffer) == 0 {
		c.mu.Unlock()
		return
	}
	entries := c.buffer
	c.buffer = make([]AccessLogEntry, 0, 100)
	c.mu.Unlock()

	log.Printf("[AUDIT] Flushing %d log entries", len(entries))

	for _, entry := range entries {
		if err := c.sendWithRetry(entry); err != nil {
			log.Printf("[AUDIT] Failed to send log after retries: %v", err)
			c.addToFailedQueue(entry)
		}
	}
}

func (c *AuditClient) sendWithRetry(entry AccessLogEntry) error {
	var lastErr error
	for i := 0; i < c.maxRetries; i++ {
		if err := c.sendEntry(entry); err != nil {
			lastErr = err
			log.Printf("[AUDIT] Send attempt %d failed: %v", i+1, err)
			time.Sleep(c.retryDelay * time.Duration(i+1))
			continue
		}
		return nil
	}
	return lastErr
}

func (c *AuditClient) sendEntry(entry AccessLogEntry) error {
	data, err := json.Marshal(entry)
	if err != nil {
		return err
	}

	resp, err := c.client.Post(c.consoleURL+"/api/audit/receive", "application/json", bytes.NewReader(data))
	if err != nil {
		return err
	}
	defer resp.Body.Close()

	if resp.StatusCode >= 400 {
		return &httpError{StatusCode: resp.StatusCode}
	}
	return nil
}

func (c *AuditClient) addToFailedQueue(entry AccessLogEntry) {
	c.mu.Lock()
	defer c.mu.Unlock()

	// 限制失败队列大小，防止内存溢出
	if len(c.failedQueue) >= 1000 {
		// 丢弃最旧的条目
		c.failedQueue = c.failedQueue[100:]
		log.Printf("[AUDIT] Failed queue overflow, dropped 100 oldest entries")
	}
	c.failedQueue = append(c.failedQueue, entry)
}

func (c *AuditClient) retryFailed() {
	c.mu.Lock()
	if len(c.failedQueue) == 0 {
		c.mu.Unlock()
		return
	}
	entries := c.failedQueue
	c.failedQueue = make([]AccessLogEntry, 0, 1000)
	c.mu.Unlock()

	log.Printf("[AUDIT] Retrying %d failed entries", len(entries))

	var stillFailed []AccessLogEntry
	for _, entry := range entries {
		if err := c.sendEntry(entry); err != nil {
			stillFailed = append(stillFailed, entry)
		}
	}

	if len(stillFailed) > 0 {
		c.mu.Lock()
		c.failedQueue = append(c.failedQueue, stillFailed...)
		c.mu.Unlock()
		log.Printf("[AUDIT] %d entries still failed after retry", len(stillFailed))
	}
}

type httpError struct {
	StatusCode int
}

func (e *httpError) Error() string {
	return "HTTP error: " + string(rune(e.StatusCode))
}
