# 部署文档

> **模块对应**：
> - gateway-proxy (端口 8080) → 同学A（黄豪杰）应用访问代理与反向代理网关
> - backend-auth (端口 9000) → 同学B（黄岐均）统一认证与授权中心
> - backend-console (端口 9001) + frontend-admin (端口 8081) → 同学C（吴姝）策略配置与访问审计控制台

## 生产环境部署指南

### 1. 系统要求

- Docker >= 20.10
- Docker Compose >= 2.0
- 至少 4GB 内存
- 至少 20GB 磁盘空间

### 2. 安全配置

#### 2.1 JWT 密钥配置

系统使用 RSA 密钥对签发 JWT Token，密钥在服务启动时自动生成。

生产环境建议：
1. 预先生成 RSA 密钥对
2. 通过环境变量或配置文件注入

```bash
# 生成 RSA 密钥对
openssl genrsa -out private.pem 2048
openssl rsa -in private.pem -pubout -out public.pem
```

#### 2.2 数据库密码

修改 `docker-compose.yml` 中的数据库密码：

```yaml
environment:
  MYSQL_ROOT_PASSWORD: <强密码>
  SPRING_DATASOURCE_PASSWORD: <强密码>
```

#### 2.3 HTTPS 配置

生产环境必须启用 HTTPS。在网关前部署 Nginx 或使用云负载均衡器：

```nginx
server {
    listen 443 ssl;
    server_name your-domain.com;
    
    ssl_certificate /path/to/cert.pem;
    ssl_certificate_key /path/to/key.pem;
    
    location / {
        proxy_pass http://gateway-proxy:8080;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }
}
```

### 3. 高可用部署

#### 3.1 数据库高可用

建议使用云数据库服务（如 RDS）或部署 MySQL 主从复制。

#### 3.2 Redis 高可用

建议使用 Redis Sentinel 或 Redis Cluster。

#### 3.3 服务扩展

```bash
# 扩展网关实例
docker-compose up -d --scale gateway-proxy=3

# 扩展后端实例
docker-compose up -d --scale backend-auth=2 --scale backend-console=2
```

### 4. 监控配置

#### 4.1 健康检查端点

| 服务 | 端点 |
|------|------|
| gateway-proxy | http://localhost:8080/health |
| backend-auth | http://localhost:9000/actuator/health |
| backend-console | http://localhost:9001/actuator/health |

#### 4.2 日志收集

所有服务日志输出到 stdout，可使用 ELK 或 Loki 收集：

```yaml
# docker-compose.yml 添加日志配置
services:
  backend-auth:
    logging:
      driver: "json-file"
      options:
        max-size: "100m"
        max-file: "3"
```

#### 4.3 指标监控

建议集成 Prometheus + Grafana：

1. 添加 Spring Boot Actuator Prometheus 端点
2. 配置 Prometheus 抓取
3. 导入 Grafana 仪表盘

### 5. 备份与恢复

#### 5.1 数据库备份

```bash
# 备份
docker exec zerotrust-mysql mysqldump -u root -p<password> --all-databases > backup.sql

# 恢复
docker exec -i zerotrust-mysql mysql -u root -p<password> < backup.sql
```

#### 5.2 定时备份脚本

```bash
#!/bin/bash
# backup.sh
DATE=$(date +%Y%m%d_%H%M%S)
BACKUP_DIR=/data/backups

docker exec zerotrust-mysql mysqldump -u root -p${MYSQL_PASSWORD} --all-databases | gzip > ${BACKUP_DIR}/mysql_${DATE}.sql.gz

# 保留最近 7 天的备份
find ${BACKUP_DIR} -name "mysql_*.sql.gz" -mtime +7 -delete
```

添加到 crontab：
```bash
0 2 * * * /path/to/backup.sh
```

### 6. 性能调优

#### 6.1 JVM 参数

```yaml
environment:
  JAVA_OPTS: "-Xms512m -Xmx1024m -XX:+UseG1GC"
```

#### 6.2 数据库连接池

```yaml
spring:
  datasource:
    hikari:
      maximum-pool-size: 20
      minimum-idle: 5
```

#### 6.3 Redis 连接池

```yaml
spring:
  data:
    redis:
      lettuce:
        pool:
          max-active: 20
          max-idle: 10
```

### 7. 升级指南

```bash
# 1. 备份数据
./backup.sh

# 2. 拉取新镜像
docker-compose pull

# 3. 滚动更新
docker-compose up -d --no-deps backend-auth
docker-compose up -d --no-deps backend-console
docker-compose up -d --no-deps gateway-proxy
docker-compose up -d --no-deps frontend-admin

# 4. 验证服务
curl http://localhost:8080/health
curl http://localhost:9000/actuator/health
curl http://localhost:9001/actuator/health
```
