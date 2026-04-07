-- 创建数据库
CREATE DATABASE IF NOT EXISTS zerotrust_auth CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS zerotrust_console CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- ==================== zerotrust_auth 数据库 ====================
USE zerotrust_auth;

-- 用户表
CREATE TABLE IF NOT EXISTS users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    email VARCHAR(100),
    phone VARCHAR(20),
    enabled BOOLEAN DEFAULT TRUE,
    mfa_enabled BOOLEAN DEFAULT FALSE,
    mfa_secret VARCHAR(100),
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 用户组表
CREATE TABLE IF NOT EXISTS user_groups_def (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(50) NOT NULL UNIQUE,
    description VARCHAR(255)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 用户-用户组关联表
CREATE TABLE IF NOT EXISTS user_groups (
    user_id BIGINT NOT NULL,
    group_id BIGINT NOT NULL,
    PRIMARY KEY (user_id, group_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- OAuth 客户端表
CREATE TABLE IF NOT EXISTS oauth_clients (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    client_id VARCHAR(100) NOT NULL UNIQUE,
    client_secret VARCHAR(255) NOT NULL,
    name VARCHAR(100) NOT NULL,
    description VARCHAR(255),
    redirect_uri VARCHAR(500) NOT NULL,
    enabled BOOLEAN DEFAULT TRUE,
    require_mfa BOOLEAN DEFAULT FALSE,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 审计日志表
CREATE TABLE IF NOT EXISTS audit_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    action VARCHAR(50) NOT NULL,
    user_id BIGINT,
    username VARCHAR(50),
    detail TEXT,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_user_id (user_id),
    INDEX idx_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 初始化管理员用户 (密码: admin123，BCrypt加密)
INSERT INTO users (username, password, email, enabled, mfa_enabled, created_at, updated_at)
VALUES ('admin', '$2a$10$7m2UgAQPvg7S0eIfPHq2zec9Lum.EHoDBsbBrHxIxe0nAT4wWYYtK', 'admin@zerotrust.local', true, false, NOW(), NOW())
ON DUPLICATE KEY UPDATE username=username;

-- 初始化用户组
INSERT INTO user_groups_def (name, description) VALUES ('admins', '系统管理员') ON DUPLICATE KEY UPDATE name=name;
INSERT INTO user_groups_def (name, description) VALUES ('developers', '开发人员') ON DUPLICATE KEY UPDATE name=name;
INSERT INTO user_groups_def (name, description) VALUES ('users', '普通用户') ON DUPLICATE KEY UPDATE name=name;

-- 初始化示例 OAuth Client
INSERT INTO oauth_clients (client_id, client_secret, name, description, redirect_uri, enabled, require_mfa, created_at)
VALUES ('demo-app', 'demo-secret-12345678', 'Demo Application', '示例应用', 'http://localhost:8082/callback', true, false, NOW())
ON DUPLICATE KEY UPDATE client_id=client_id;

-- 网关客户端（用于网关重定向认证）
INSERT INTO oauth_clients (client_id, client_secret, name, description, redirect_uri, enabled, require_mfa, created_at)
VALUES ('gateway', 'gateway-secret-12345678', 'Gateway Proxy', '网关代理', 'http://localhost:8080', true, false, NOW())
ON DUPLICATE KEY UPDATE client_id=client_id;

-- ==================== zerotrust_console 数据库 ====================
USE zerotrust_console;

-- 应用表
CREATE TABLE IF NOT EXISTS applications (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL UNIQUE,
    description VARCHAR(255),
    upstream VARCHAR(500),
    path_prefix VARCHAR(100),
    host VARCHAR(200),
    enabled BOOLEAN DEFAULT TRUE,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 访问策略表
CREATE TABLE IF NOT EXISTS access_policies (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    app_id BIGINT,
    require_mfa BOOLEAN DEFAULT FALSE,
    enabled BOOLEAN DEFAULT TRUE,
    priority INT DEFAULT 0,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (app_id) REFERENCES applications(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 策略允许的用户组
CREATE TABLE IF NOT EXISTS policy_allowed_groups (
    access_policy_id BIGINT NOT NULL,
    allowed_groups VARCHAR(100),
    FOREIGN KEY (access_policy_id) REFERENCES access_policies(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 策略允许的 CIDR
CREATE TABLE IF NOT EXISTS policy_allowed_cidrs (
    access_policy_id BIGINT NOT NULL,
    allowed_cidrs VARCHAR(50),
    FOREIGN KEY (access_policy_id) REFERENCES access_policies(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 访问日志表
CREATE TABLE IF NOT EXISTS access_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id VARCHAR(50),
    username VARCHAR(50),
    source_ip VARCHAR(50),
    method VARCHAR(10),
    path VARCHAR(500),
    app_name VARCHAR(100),
    status_code INT,
    latency_ms BIGINT,
    user_agent VARCHAR(500),
    allowed BOOLEAN,
    deny_reason VARCHAR(255),
    timestamp DATETIME,
    INDEX idx_username (username),
    INDEX idx_app_name (app_name),
    INDEX idx_timestamp (timestamp),
    INDEX idx_allowed (allowed)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 初始化示例应用
INSERT INTO applications (name, description, upstream, path_prefix, enabled, created_at, updated_at)
VALUES ('demo-app', '示例应用', 'http://localhost:8082', '/demo', true, NOW(), NOW())
ON DUPLICATE KEY UPDATE name=name;
