# ZeroTrust IAP 管理后台

## 功能介绍

管理后台提供以下功能：

### 1. 安全态势（Dashboard）

- 近 7 天访问统计（总数、允许、拒绝）
- 活跃应用数量
- 访问趋势图表
- 近期拒绝访问记录

### 2. 应用管理

- 查看所有受保护应用
- 新增/编辑/删除应用
- 启用/停用应用
- 配置应用后端地址和路由规则

### 3. 策略配置

- 查看所有访问策略
- 新增/编辑/删除策略
- 配置允许访问的用户组
- 配置 IP 白名单（CIDR 格式）
- 配置是否强制 MFA
- 设置策略优先级

### 4. 访问审计

- 查询访问日志
- 按用户/应用/时间筛选
- 查看访问结果（允许/拒绝）
- 查看拒绝原因
- 导出日志为 CSV

## 本地开发

```bash
# 安装依赖
npm install

# 启动开发服务器
npm run dev

# 构建生产版本
npm run build

# 预览生产版本
npm run preview
```

## 技术栈

- Vue 3.4
- Vue Router 4
- Pinia（状态管理）
- Element Plus（UI 组件库）
- ECharts（图表）
- Axios（HTTP 客户端）
- Vite（构建工具）

## 目录结构

```
src/
├── api/            # API 调用封装
│   └── index.js
├── router/         # 路由配置
│   └── index.js
├── stores/         # Pinia 状态管理
│   └── user.js
├── views/          # 页面组件
│   ├── Login.vue       # 登录页
│   ├── Dashboard.vue   # 安全态势
│   ├── Applications.vue # 应用管理
│   ├── Policies.vue    # 策略配置
│   └── AuditLogs.vue   # 访问审计
├── App.vue         # 根组件
└── main.js         # 入口文件
```

## 配置说明

### API 代理

开发环境 API 代理配置在 `vite.config.js`：

```javascript
server: {
  port: 8081,
  proxy: {
    '/api': {
      target: 'http://localhost:9001',
      changeOrigin: true
    }
  }
}
```

### 生产环境

生产环境通过 Nginx 代理 API 请求，配置在 `nginx.conf`。
