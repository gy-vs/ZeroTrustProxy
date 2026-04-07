# ZeroTrust IAP - 零信任应用访问代理

## How to Run

```bash

# 一键启动所有服务
docker-compose up --build -d

# 查看服务状态
docker-compose ps

# 停止服务
docker-compose down
```

### 部署验证

```bash
curl http://localhost:9000/actuator/health  # 认证中心
curl http://localhost:9001/actuator/health  # 控制台后端
curl http://localhost:8080/health           # 网关
```

## Services

| 服务 | 端口 | 说明 |
|------|------|------|
| frontend-admin | 8081 | 管理后台前端 |
| gateway-proxy | 8080 | 零信任网关代理 |
| backend-auth | 9000 | 认证中心后端 |
| backend-console | 9001 | 控制台后端 |
| mysql | 3306 | MySQL 数据库 |
| redis | 6379 | Redis 缓存 |

### 访问地址

- 管理后台：http://localhost:8081 （浏览器访问）
- 网关入口：http://localhost:8080 （API，健康检查：/health）
- 认证中心：http://localhost:9000 （API，健康检查：/actuator/health）
- 控制台 API：http://localhost:9001 （API，健康检查：/actuator/health）

> 注：除管理后台外，其他三个是后端 API 服务，不提供网页界面

## 测试账号

| 系统 | 用户名 | 密码 | 说明 |
|------|--------|------|------|
| 管理后台 | admin | admin123 | 控制台管理员 |
| 认证中心 | admin | admin123 | 测试用户 |

---

## 项目结构

```
zeroTrustIAP/
├── gateway-proxy/              # 同学A（黄豪杰）- 应用访问代理与反向代理网关 (Go)
├── backend-auth/               # 同学B（黄岐均）- 统一认证与授权中心 (Spring Boot)
├── backend-console/            # 同学C（吴姝）- 控制台后端 (Spring Boot)
├── frontend-admin/             # 同学C（吴姝）- 管理后台前端 (Vue3)
├── demo-app/                   # 示例受保护应用 (Nginx)
├── scripts/                    # 数据库初始化脚本
├── docs/                       # 项目文档
├── docker-compose.yml
├── .gitignore
└── README.md
```

## 系统架构

```
┌──────────────────────────────────────────────────────────────┐
│              frontend-admin (同学C - 管理后台)                │
│                        :8081                                 │
└──────────────────────────────────────────────────────────────┘
                              │
┌──────────┐    ┌─────────────────────────────────────────────┐
│  Client  │───▶│      gateway-proxy (同学A - 网关 PEP)        │
│          │    │              :8080                          │
└──────────┘    └─────────────────────────────────────────────┘
                              │
          ┌───────────────────┼───────────────────┐
          ▼                   ▼                   ▼
   ┌─────────────┐     ┌─────────────┐     ┌─────────────┐
   │backend-auth │     │  demo-app   │     │  其他应用   │
   │(同学B-IdP)  │     │   (示例)    │     │             │
   │   :9000     │     │             │     │             │
   └─────────────┘     └─────────────┘     └─────────────┘
          │
          ▼
   ┌─────────────┐
   │backend-     │
   │console      │
   │(同学C-后端) │
   │   :9001     │
   └─────────────┘
```

## 本地开发

### 环境要求

| 依赖 | 版本 |
|------|------|
| Go | >= 1.21 |
| Java | >= 17 |
| Node.js | >= 20 |
| MySQL | >= 8.0 |
| Redis | >= 7.0 |

### 启动步骤

```bash
# 1. 启动 MySQL 和 Redis
mysql -u root -p < scripts/init.sql

# 2. 启动认证中心
cd backend-auth && ./mvnw spring-boot:run

# 3. 启动控制台后端
cd backend-console && ./mvnw spring-boot:run

# 4. 启动前端
cd frontend-admin && npm install && npm run dev

# 5. 启动网关（需修改 config/config.yaml 中的地址为 localhost）
cd gateway-proxy && go run cmd/main.go
```

## 技术栈

| 模块 | 技术 |
|------|------|
| gateway-proxy | Go 1.21 + Gin |
| backend-auth | Java 17 + Spring Boot 3.2 |
| backend-console | Java 17 + Spring Boot 3.2 |
| frontend-admin | Vue 3.4 + Element Plus |
| 数据库 | MySQL 8.0 |
| 缓存 | Redis 7 |
