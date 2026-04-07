package com.zerotrust.console.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "access_logs")
public class AccessLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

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
    private LocalDateTime timestamp;
}
