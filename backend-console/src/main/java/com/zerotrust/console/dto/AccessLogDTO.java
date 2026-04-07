package com.zerotrust.console.dto;

import lombok.Data;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

@Data
public class AccessLogDTO {
    private String userId;
    private String username;
    private String sourceIp;
    private String method;
    private String path;
    private String appName;
    private int statusCode;
    private long latencyMs;
    private String userAgent;
    private boolean allowed;
    private String denyReason;
    private String timestamp; // 接收字符串格式

    public LocalDateTime getTimestampAsLocalDateTime() {
        if (timestamp == null || timestamp.isEmpty()) {
            return LocalDateTime.now();
        }
        try {
            // 解析 ISO 8601 格式（带时区），如 2026-02-25T10:33:21+08:00
            java.time.OffsetDateTime odt = java.time.OffsetDateTime.parse(timestamp);
            return odt.atZoneSameInstant(ZoneId.of("Asia/Shanghai")).toLocalDateTime();
        } catch (Exception e) {
            try {
                // 尝试直接解析 LocalDateTime 格式
                return LocalDateTime.parse(timestamp.substring(0, 19));
            } catch (Exception e2) {
                return LocalDateTime.now();
            }
        }
    }
}
