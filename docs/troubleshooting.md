# 故障排查指南

> **模块对应**：
> - gateway-proxy (端口 8080) → 同学A（黄豪杰）应用访问代理与反向代理网关
> - backend-auth (端口 9000) → 同学B（黄岐均）统一认证与授权中心
> - backend-console (端口 9001) + frontend-admin (端口 8081) → 同学C（吴姝）策略配置与访问审计控制台

## 常见问题

### 1. 服务启动失败

#### 1.1 数据库连接失败

**症状**：
```
Connection refused to host: mysql:3306
```

**解决方案**：
1. 检查 MySQL 容器是否正常运行
   ```bash
   docker-compose ps mysql
   docker-compose logs mysql
   ```

2. 等待 MySQL 完全启动（约 30 秒）
   ```bash
   docker-compose up -d mysql
   sleep 30
   docker-compose up -d backend-auth backend-console
   ```

3. 检查数据库密码配置是否一致

#### 1.2 Redis 连接失败

**症状**：
```
Unable to connect to Redis
```

**解决方案**：
1. 检查 Redis 容器状态
   ```bash
   docker-compose ps redis
   docker-compose logs redis
   ```

2. 验证 Redis 连接
   ```bash
   docker exec -it zerotrust-redis redis-cli ping
   ```

### 2. 认证问题

#### 2.1 登录失败

**症状**：用户名密码正确但无法登录

**排查步骤**：
1. 检查用户是否存在
   ```sql
   SELECT * FROM zerotrust_auth.users WHERE username = 'admin';
   ```

2. 验证密码哈希
   - 默认密码 `admin123` 的 BCrypt 哈希应为 `$2a$10$...`

3. 检查用户是否被禁用
   ```sql
   SELECT enabled FROM zerotrust_auth.users WHERE username = 'admin';
   ```

#### 2.2 Token 验证失败

**症状**：
```
invalid_token: Token 无效或已过期
```

**排查步骤**：
1. 检查 Token 是否过期
2. 验证 JWKS 端点可访问
   ```bash
   curl http://localhost:9000/.well-known/jwks.json
   ```

3. 检查网关与认证中心时间是否同步

### 3. 访问被拒绝

#### 3.1 策略拒绝

**症状**：
```
access_denied: 用户组无权限访问此应用
```

**排查步骤**：
1. 检查用户所属用户组
   ```sql
   SELECT g.name FROM zerotrust_auth.user_groups ug
   JOIN zerotrust_auth.user_groups_def g ON ug.group_id = g.id
   WHERE ug.user_id = <user_id>;
   ```

2. 检查应用策略配置
   ```sql
   SELECT * FROM zerotrust_console.access_policies WHERE app_id = <app_id>;
   ```

3. 检查策略允许的用户组
   ```sql
   SELECT * FROM zerotrust_console.policy_allowed_groups WHERE access_policy_id = <policy_id>;
   ```

#### 3.2 IP 限制

**症状**：
```
access_denied: IP 地址不在允许范围内
```

**排查步骤**：
1. 确认客户端真实 IP
2. 检查策略 CIDR 配置
   ```sql
   SELECT * FROM zerotrust_console.policy_allowed_cidrs WHERE access_policy_id = <policy_id>;
   ```

3. 检查是否经过代理，确保 X-Forwarded-For 正确传递

### 4. 性能问题

#### 4.1 响应缓慢

**排查步骤**：
1. 检查服务资源使用
   ```bash
   docker stats
   ```

2. 检查数据库慢查询
   ```sql
   SHOW PROCESSLIST;
   ```

3. 检查 Redis 连接数
   ```bash
   docker exec zerotrust-redis redis-cli info clients
   ```

#### 4.2 请求被限流

**症状**：
```
rate_limit_exceeded: 请求过于频繁
```

**解决方案**：
1. 调整限流配置（gateway-proxy/config/config.yaml）
   ```yaml
   rate_limit:
     requests_per_second: 200
     burst: 400
   ```

2. 重启网关服务
   ```bash
   docker-compose restart gateway-proxy
   ```

### 5. 日志查看

```bash
# 查看所有服务日志
docker-compose logs -f

# 查看特定服务日志
docker-compose logs -f backend-auth
docker-compose logs -f gateway-proxy

# 查看最近 100 行日志
docker-compose logs --tail=100 backend-auth

# 按时间筛选
docker-compose logs --since="2024-01-01T00:00:00" backend-auth
```

### 6. 重置系统

如需完全重置系统：

```bash
# 停止所有服务
docker-compose down

# 删除数据卷
docker-compose down -v

# 重新启动
docker-compose up --build -d
```

### 7. 获取帮助

如果以上方法无法解决问题：

1. 收集日志信息
   ```bash
   docker-compose logs > logs.txt
   ```

2. 检查服务健康状态
   ```bash
   curl http://localhost:8080/health
   curl http://localhost:9000/actuator/health
   curl http://localhost:9001/actuator/health
   ```

3. 提交 Issue 并附上：
   - 错误日志
   - 复现步骤
   - 系统环境信息
