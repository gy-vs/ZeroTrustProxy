# 依赖管理策略

> **模块对应**：
> - gateway-proxy (Go) → 同学A（黄豪杰）应用访问代理与反向代理网关
> - backend-auth (Java/Maven) → 同学B（黄岐均）统一认证与授权中心
> - backend-console (Java/Maven) + frontend-admin (JavaScript/NPM) → 同学C（吴姝）策略配置与访问审计控制台

## 概述

本项目采用多技术栈架构，使用三种依赖管理工具：

| 模块 | 语言 | 依赖管理工具 | 配置文件 |
|------|------|--------------|----------|
| gateway-proxy | Go | Go Modules | go.mod |
| backend-auth | Java | Maven | pom.xml |
| backend-console | Java | Maven | pom.xml |
| frontend-admin | JavaScript | NPM | package.json |

## 版本锁定策略

### 原则

1. **明确版本号**：所有依赖必须指定明确版本，禁止使用 `latest` 或 `*`
2. **锁定文件**：提交锁定文件（go.sum、package-lock.json）到版本控制
3. **定期更新**：每月检查依赖更新，评估安全补丁
4. **兼容性测试**：升级依赖前必须通过所有测试

---

## Go 依赖管理 (gateway-proxy)

### 配置文件：go.mod

```go
module github.com/zerotrust/gateway

go 1.21

require (
    github.com/gin-gonic/gin v1.9.1
    github.com/golang-jwt/jwt/v5 v5.2.0
    github.com/redis/go-redis/v9 v9.3.0
    gopkg.in/yaml.v3 v3.0.1
)
```

### 依赖说明

| 依赖 | 版本 | 用途 |
|------|------|------|
| gin-gonic/gin | v1.9.1 | HTTP Web 框架 |
| golang-jwt/jwt | v5.2.0 | JWT 解析与验证 |
| redis/go-redis | v9.3.0 | Redis 客户端 |
| gopkg.in/yaml.v3 | v3.0.1 | YAML 配置解析 |

### 常用命令

```bash
# 下载依赖
go mod download

# 整理依赖（移除未使用的）
go mod tidy

# 更新依赖
go get -u github.com/gin-gonic/gin

# 更新所有依赖
go get -u ./...

# 查看依赖树
go mod graph

# 验证依赖
go mod verify
```

### 版本选择建议

- 使用稳定版本（非 alpha/beta/rc）
- 优先选择语义化版本 v1.x.x 以上
- 关注安全公告，及时更新有漏洞的依赖

---

## Java 依赖管理 (backend-auth, backend-console)

### 配置文件：pom.xml

```xml
<parent>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-parent</artifactId>
    <version>3.2.0</version>
</parent>

<properties>
    <java.version>17</java.version>
    <jjwt.version>0.12.3</jjwt.version>
    <totp.version>1.7.1</totp.version>
</properties>

<dependencies>
    <!-- Spring Boot Starters -->
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-web</artifactId>
    </dependency>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-data-jpa</artifactId>
    </dependency>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-security</artifactId>
    </dependency>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-validation</artifactId>
    </dependency>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-data-redis</artifactId>
    </dependency>
    
    <!-- JWT -->
    <dependency>
        <groupId>io.jsonwebtoken</groupId>
        <artifactId>jjwt-api</artifactId>
        <version>${jjwt.version}</version>
    </dependency>
    
    <!-- TOTP for MFA -->
    <dependency>
        <groupId>dev.samstevens.totp</groupId>
        <artifactId>totp</artifactId>
        <version>${totp.version}</version>
    </dependency>
    
    <!-- Database -->
    <dependency>
        <groupId>mysql</groupId>
        <artifactId>mysql-connector-java</artifactId>
        <version>8.0.33</version>
        <scope>runtime</scope>
    </dependency>
    
    <!-- Lombok -->
    <dependency>
        <groupId>org.projectlombok</groupId>
        <artifactId>lombok</artifactId>
        <optional>true</optional>
    </dependency>
    
    <!-- Test -->
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-test</artifactId>
        <scope>test</scope>
    </dependency>
    <dependency>
        <groupId>com.h2database</groupId>
        <artifactId>h2</artifactId>
        <scope>test</scope>
    </dependency>
</dependencies>
```

### 依赖说明

| 依赖 | 版本 | 用途 |
|------|------|------|
| spring-boot-starter-parent | 3.2.0 | Spring Boot 父 POM，统一管理版本 |
| spring-boot-starter-web | (继承) | Web MVC 支持 |
| spring-boot-starter-data-jpa | (继承) | JPA 数据访问 |
| spring-boot-starter-security | (继承) | 安全框架 |
| spring-boot-starter-data-redis | (继承) | Redis 支持 |
| jjwt | 0.12.3 | JWT 签发与验证 |
| totp | 1.7.1 | TOTP 动态口令 |
| mysql-connector-java | 8.0.33 | MySQL 驱动 |
| lombok | (继承) | 代码简化 |
| h2 | (继承) | 测试用内存数据库 |

### 常用命令

```bash
# 下载依赖
./mvnw dependency:resolve

# 查看依赖树
./mvnw dependency:tree

# 检查依赖更新
./mvnw versions:display-dependency-updates

# 检查插件更新
./mvnw versions:display-plugin-updates

# 分析依赖冲突
./mvnw dependency:analyze

# 强制更新快照
./mvnw clean install -U
```

### 版本管理最佳实践

1. **使用 BOM**：通过 spring-boot-starter-parent 统一管理 Spring 生态版本
2. **属性定义**：在 `<properties>` 中定义版本号，便于统一修改
3. **依赖范围**：正确设置 scope（compile/runtime/test/provided）
4. **排除冲突**：使用 `<exclusions>` 排除传递依赖冲突

---

## JavaScript 依赖管理 (frontend-admin)

### 配置文件：package.json

```json
{
  "name": "zerotrust-admin-console",
  "version": "1.0.0",
  "scripts": {
    "dev": "vite",
    "build": "vite build",
    "preview": "vite preview",
    "lint": "eslint src --ext .vue,.js",
    "test": "vitest"
  },
  "dependencies": {
    "vue": "^3.4.0",
    "vue-router": "^4.2.5",
    "pinia": "^2.1.7",
    "axios": "^1.6.2",
    "element-plus": "^2.4.4",
    "echarts": "^5.4.3"
  },
  "devDependencies": {
    "@vitejs/plugin-vue": "^4.5.2",
    "vite": "^5.0.10"
  }
}
```

### 依赖说明

| 依赖 | 版本 | 用途 |
|------|------|------|
| vue | ^3.4.0 | 前端框架 |
| vue-router | ^4.2.5 | 路由管理 |
| pinia | ^2.1.7 | 状态管理 |
| axios | ^1.6.2 | HTTP 客户端 |
| element-plus | ^2.4.4 | UI 组件库 |
| echarts | ^5.4.3 | 图表库 |
| vite | ^5.0.10 | 构建工具 |
| @vitejs/plugin-vue | ^4.5.2 | Vite Vue 插件 |

### 常用命令

```bash
# 安装依赖
npm install

# 安装并保存到 dependencies
npm install <package> --save

# 安装并保存到 devDependencies
npm install <package> --save-dev

# 更新依赖
npm update

# 检查过时依赖
npm outdated

# 审计安全漏洞
npm audit

# 修复安全漏洞
npm audit fix

# 查看依赖树
npm ls

# 清理缓存
npm cache clean --force
```

### 版本范围说明

| 符号 | 含义 | 示例 |
|------|------|------|
| ^1.2.3 | 兼容版本 | >=1.2.3 <2.0.0 |
| ~1.2.3 | 补丁版本 | >=1.2.3 <1.3.0 |
| 1.2.3 | 精确版本 | =1.2.3 |
| * | 任意版本 | 不推荐使用 |

### 锁定文件

- 提交 `package-lock.json` 到版本控制
- CI/CD 中使用 `npm ci` 而非 `npm install`
- 定期运行 `npm audit` 检查安全漏洞

---

## 依赖更新流程

### 1. 检查更新

```bash
# Go
go list -m -u all

# Maven
./mvnw versions:display-dependency-updates

# NPM
npm outdated
```

### 2. 评估影响

- 查看 CHANGELOG
- 检查 Breaking Changes
- 评估安全公告

### 3. 更新依赖

```bash
# Go
go get -u <package>@<version>
go mod tidy

# Maven
# 修改 pom.xml 中的版本号
./mvnw clean install

# NPM
npm update <package>
# 或
npm install <package>@<version>
```

### 4. 运行测试

```bash
# Go
go test ./...

# Maven
./mvnw test

# NPM
npm test
```

### 5. 提交变更

```bash
git add go.mod go.sum pom.xml package.json package-lock.json
git commit -m "chore: update dependencies"
```

---

## 安全扫描

### 定期扫描

建议每周运行依赖安全扫描：

```bash
# Go - 使用 govulncheck
go install golang.org/x/vuln/cmd/govulncheck@latest
govulncheck ./...

# Maven - 使用 OWASP Dependency Check
./mvnw org.owasp:dependency-check-maven:check

# NPM
npm audit
```

### CI/CD 集成

在 CI 流程中添加安全扫描步骤，发现高危漏洞时阻止合并。
