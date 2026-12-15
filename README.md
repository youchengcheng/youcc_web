# YouCC Blog

> 基于 **Spring Boot 3 + Nuxt 3 SSR** 的个人博客系统 —— 前台 SSR 展示、后台全功能管理、Redis 缓存加速、Meilisearch 全文搜索、预留 Spring AI 扩展。

![Java](https://img.shields.io/badge/Java-17-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5-6DB33F)
![Nuxt 3](https://img.shields.io/badge/Nuxt-3-00DC82)
![MySQL](https://img.shields.io/badge/MySQL-8-4479A1)
![Redis](https://img.shields.io/badge/Redis-7-DC382D)
![Meilisearch](https://img.shields.io/badge/Meilisearch-1.x-FF5CAA)
![MinIO](https://img.shields.io/badge/MinIO-latest-C72E49)
![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?logo=docker&logoColor=white)

---

## 📖 项目简介

YouCC Blog 是一个前后端分离的个人博客系统。**Nuxt 3 SSR** 渲染公开页面以保证 SEO，**Spring Boot 3** 提供 REST API，**MySQL** 存储主数据，**MinIO** 托管图片，**Redis** 承担缓存/计数/限流，**Meilisearch** 提供全文搜索。整体通过 **Docker Compose** 部署到一台 2C2G 云服务器。

- 🚀 页面全部服务端渲染，对搜索引擎友好
- ⚡ Redis 缓存公开接口与 SSR 数据，浏览量内存计数批量落库
- 🔍 Meilisearch 全文检索：中文分词、拼写容错、高亮、联想、热搜；故障自动降级 MySQL
- ✍️ Markdown 分屏编辑 + 实时预览 + 图片粘贴上传 + 草稿自动保存
- 💬 免审核评论，蜜罐 + Redis 限流防刷
- 🌙 深色模式、响应式移动端适配
- 🧱 **2G 内存可运行**：不引入 Elasticsearch，7 个容器均有内存上限
- 🤖 已预留 Spring AI 接入（默认关闭，可启用摘要、标签推荐、语义检索等）

## ✨ 功能特性

**前台**

- 首页 / 文章详情（TOC、代码高亮、相关文章）
- 分类 / 标签 / 归档
- 搜索（联想、热搜、筛选排序）/ 评论（含回复）
- 友链 / 关于
- RSS 订阅、sitemap、SEO meta 与 JSON-LD
- 深色模式、移动端适配

**后台**

- 文章管理（草稿 / 发布 / 置顶 / 推荐、30s 草稿自动保存）
- 分类、标签、友链管理
- 评论管理（隐藏 / 删除）
- 图库管理（MinIO 上传 / 复制链接 / 删除）
- 数据统计（PV/UV 趋势、热门文章、缓存命中率、搜索索引状态）
- 站点设置
- **搜索索引管理**（状态、单篇/全量重建、进度）
- **缓存管理**（按组失效、统计）

**AI（预留）**

- Spring AI 1.x，OpenAI 兼容协议（可切 DeepSeek / 通义千问 / Ollama）
- 开关式装配，未配置任何 AI 变量也能正常启动

## 🛠 技术栈

| 层 | 技术 |
|---|---|
| 后端 | Java 17 · Spring Boot 3.5 · MyBatis-Plus · Spring Security + JWT |
| 数据 | MySQL 8（主数据）· Redis 7（缓存/计数/限流） |
| 搜索 | Meilisearch 1.x（中文分词、容错、高亮；MySQL FULLTEXT 降级） |
| 前端 | Nuxt 3 SSR · Vue 3 · TypeScript · Tailwind CSS · Element Plus（后台） |
| 编辑器 | md-editor-v3 · flexmark-java（后端渲染 + XSS 清洗） |
| 存储 | MinIO（S3 兼容） |
| AI 预留 | Spring AI 1.x |
| 部署 | Docker Compose（7 容器）· Nginx · certbot |

## 🏗 系统架构

```
                        ┌──────────────────────────────────────────┐
 浏览器 ──HTTPS──▶      │  Nginx :443 (TLS)                        │
                        └──┬──────────┬───────────┬────────────────┘
                           │ /        │ /api/     │ /media/
                           ▼          ▼           ▼
                ┌────────────────┐ ┌────────────┐ ┌──────────────┐
                │ Nuxt 3 SSR     │ │ Spring Boot│ │ MinIO        │
                │ 前台 + /admin  │ │ REST + JWT │ │ 图片存储      │
                └────────────────┘ └─────┬──────┘ └──────────────┘
                                         │
                     ┌───────────────────┼────────────────────┐
                     ▼                   ▼                    ▼
              ┌─────────────┐     ┌─────────────┐      ┌──────────────┐
              │   MySQL     │     │    Redis    │      │ Meilisearch  │
              │  主数据      │     │ 缓存/计数/限流│     │  全文搜索     │
              └─────────────┘     └─────────────┘      └──────────────┘
```

> 设计说明见 [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)：2G 内存预算、缓存失效策略、搜索降级、ADR。

## 📁 目录结构

```
youcc_web/
├── docs/
│   ├── DEVELOPMENT.md     # 开发文档（唯一基准）
│   ├── API.md             # 接口文档
│   └── ARCHITECTURE.md    # 架构文档
├── youcc-weblog/          # Spring Boot 后端
├── youcc-vue/             # Nuxt 3 前端
└── deploy/                # Docker Compose、Nginx、init.sql、环境变量样例
```

## 🚀 快速开始

### 环境要求

- JDK 17+、Maven 3.9+
- Node.js 22+（npm）
- Docker + Docker Compose v2

### 本地开发

```bash
# 1. 启动依赖服务（MySQL + MinIO + Redis + Meilisearch）
docker compose -f deploy/docker-compose.dev.yml up -d

# 2. 启动后端（dev profile，端口 8080）
cd youcc-weblog && mvn spring-boot:run

# 3. 启动前端（端口 3000，/api 自动代理到 8080）
cd youcc-vue && npm install && npm run dev
```

- 前台：<http://localhost:3000>
- 后台：<http://localhost:3000/admin>
- 初始管理员由后端首次启动创建，密码见启动日志或 `ADMIN_INIT_PASSWORD`

### 生产部署

```bash
cd deploy
cp .env.example .env        # 填写数据库密码、JWT_SECRET、MEILI_MASTER_KEY、域名等
docker compose up -d --build
```

Nginx 对外路由：`/` → Nuxt SSR，`/api` → Spring Boot，`/media` → MinIO。Redis 与 Meilisearch 仅内网。

## ⚙️ 配置

全部配置见 `deploy/.env.example`，核心包括：

| 变量 | 说明 |
|---|---|
| `MYSQL_*` | 数据库连接 |
| `MINIO_*` | 对象存储账号与 bucket |
| `REDIS_*` | 缓存地址与内存上限 |
| `MEILI_*` | 搜索地址、master key、索引名 |
| `SEARCH_ENABLED` | 搜索开关（关闭则降级 MySQL） |
| `JWT_SECRET` | JWT 签名密钥（`openssl rand -base64 48`） |
| `ADMIN_INIT_PASSWORD` | 初始管理员密码 |
| `AI_*` | Spring AI 预留配置，留空不影响启动 |

## 🗺 开发路线图

- [ ] **M1** 项目骨架（前后端、数据库、7 容器编排、Redis/Meili 客户端）
- [ ] **M2** 认证与文章内核（登录、文章/分类/标签、Markdown 编辑、自动保存）
- [ ] **M3** 前台展示与 SEO（首页/详情/分类/标签/归档、深色模式）
- [ ] **M4** 搜索与评论（Meilisearch 接入、联想、热搜、降级、重建；评论；RSS）
- [ ] **M5** 缓存与存储（Redis 缓存层与失效、计数落库、限流、MinIO、统计、设置）
- [ ] **M6** 打磨与质量（性能、2G 内存实测、兼容性）
- [ ] **M7** 部署上线（v1.0.0）
- [ ] **M8+** AI 能力接入

## 📚 文档

- [开发文档](docs/DEVELOPMENT.md) —— 技术决策、功能需求、数据库、里程碑验收
- [接口文档](docs/API.md) —— 全部接口的参数、响应示例、错误码
- [架构文档](docs/ARCHITECTURE.md) —— 部署拓扑、内存预算、缓存/搜索架构、ADR

## 📄 License

暂未指定。
