# YouCC Blog

> 基于 **Spring Boot 3 + Nuxt 3 SSR** 的个人博客系统 —— 前台 SSR 展示、后台全功能管理、预留 Spring AI 扩展能力。

![Java](https://img.shields.io/badge/Java-17-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5-6DB33F)
![Nuxt 3](https://img.shields.io/badge/Nuxt-3-00DC82)
![MySQL](https://img.shields.io/badge/MySQL-8.4-4479A1)
![MinIO](https://img.shields.io/badge/MinIO-latest-C72E49)
![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?logo=docker&logoColor=white)

---

## 📖 项目简介

YouCC Blog 是一个前后端分离的个人博客系统，采用 **Nuxt 3 SSR** 渲染公开页面以保证 SEO，**Spring Boot 3** 提供 REST API，**MySQL** 存储文章数据，**MinIO** 托管图片，整体通过 **Docker Compose** 一键部署。后台为纯 SPA（`/admin`），配备 Markdown 编辑、草稿自动保存、评论管理、访问统计等完整能力。

- 🚀 页面全部服务端渲染，对搜索引擎友好
- ✍️ Markdown 分屏编辑 + 实时预览 + 图片粘贴上传
- 💬 免审核评论，内置蜜罐与限流防刷
- 🔍 基于 MySQL 全文索引的中文搜索，无需 Elasticsearch
- 🌙 深色模式、响应式移动端适配
- 🤖 已预留 Spring AI 接入（默认关闭，按需启用摘要生成、标签推荐、语义检索等）

## ✨ 功能特性

**前台**

- 首页 / 文章详情（TOC、代码高亮、相关文章）
- 分类 / 标签 / 归档 / 搜索
- 评论（含回复）/ 友链 / 关于页
- RSS 订阅、sitemap、SEO meta 与 JSON-LD
- 深色模式、移动端适配

**后台**

- 文章管理（草稿 / 发布 / 置顶 / 推荐、30s 草稿自动保存）
- 分类、标签、友链管理
- 评论管理（隐藏 / 删除）
- 图库管理（MinIO 上传 / 复制链接 / 删除）
- 数据统计（PV/UV 趋势、热门文章 Top10）
- 站点设置（站点信息、公告、关于页、备案号等）

**AI（预留）**

- Spring AI 1.x，OpenAI 兼容协议（可切 DeepSeek / 通义千问 / Ollama 等）
- 开关式装配，未配置任何 AI 变量也能正常启动

## 🛠 技术栈

| 层 | 技术 |
|---|---|
| 后端 | Java 17 · Spring Boot 3.5 · MyBatis-Plus · Spring Security + JWT |
| 数据库 | MySQL 8.4（FULLTEXT ngram 中文全文索引） |
| 前端 | Nuxt 3 SSR · Vue 3 · TypeScript · Tailwind CSS · Element Plus（后台） |
| 编辑器 | md-editor-v3 · flexmark-java（后端渲染） |
| 存储 | MinIO（S3 兼容） |
| AI 预留 | Spring AI 1.x |
| 部署 | Docker Compose · Nginx · certbot |

## 🏗 系统架构

```
                     ┌─────────────────────────────────────┐
 浏览器 ──HTTPS──▶   │  Nginx :443 (TLS)                   │
                     └──┬──────────────┬───────────────────┘
                        │ /            │ /api/            │ /media/
                        ▼              ▼                  ▼
             ┌──────────────────┐ ┌─────────────────┐ ┌────────────────┐
             │ Nuxt 3 SSR       │ │ Spring Boot 3   │ │ MinIO          │
             │ 前台 + /admin SPA │ │ REST API + JWT  │ │ 图片对象存储     │
             └──────────────────┘ └────────┬────────┘ └────────────────┘
                                           ▼
                                     ┌──────────┐
                                     │  MySQL   │
                                     └──────────┘
```

## 📁 目录结构

```
youcc_web/
├── docs/DEVELOPMENT.md   # 详细开发文档（唯一开发基准）
├── youcc-weblog/         # Spring Boot 后端
├── youcc-vue/            # Nuxt 3 前端
└── deploy/               # Docker Compose、Nginx、init.sql、环境变量样例
```

## 🚀 快速开始

### 环境要求

- JDK 17+、Maven 3.9+
- Node.js 22+（pnpm / npm）
- Docker + Docker Compose v2

### 本地开发

```bash
# 1. 启动依赖服务（MySQL + MinIO）
docker compose -f deploy/docker-compose.dev.yml up -d

# 2. 启动后端（默认 dev profile，端口 8080）
cd youcc-weblog && mvn spring-boot:run

# 3. 启动前端（端口 3000，/api 已自动代理到 8080）
cd youcc-vue && npm install && npm run dev
```

- 前台：<http://localhost:3000>
- 后台：<http://localhost:3000/admin>
- 初始管理员账号由后端首次启动时创建，密码见启动日志或 `ADMIN_INIT_PASSWORD` 环境变量

### 生产部署

```bash
cd deploy
cp .env.example .env        # 填写数据库密码、JWT_SECRET、域名等
docker compose up -d --build
```

Nginx 对外路由：`/` → Nuxt SSR，`/api` → Spring Boot，`/media` → MinIO。

## ⚙️ 配置

全部配置项见 `deploy/.env.example`，核心包括：

| 变量 | 说明 |
|---|---|
| `MYSQL_*` | 数据库连接信息 |
| `MINIO_*` | 对象存储账号与 bucket |
| `JWT_SECRET` | JWT 签名密钥（`openssl rand -base64 48` 生成） |
| `ADMIN_INIT_PASSWORD` | 初始管理员密码（留空则随机生成） |
| `AI_ENABLED` / `AI_API_KEY` / `AI_BASE_URL` / `AI_MODEL` | Spring AI 预留配置，留空不影响启动 |

## 🗺 开发路线图

- [ ] **M1** 项目骨架（前后端初始化、数据库、Docker 编排）
- [ ] **M2** 认证与文章内核（登录、文章 / 分类 / 标签、Markdown 编辑、自动保存）
- [ ] **M3** 前台展示与 SEO（首页 / 详情 / 分类 / 标签 / 归档 / 搜索、深色模式）
- [ ] **M4** 评论与统计完善、RSS / sitemap
- [ ] **M5** 图片管理、访问统计、站点设置
- [ ] **M6** 打磨与质量（性能、空状态、兼容性）
- [ ] **M7** 部署上线（v1.0.0）
- [ ] **M8+** AI 能力接入（摘要生成、标签推荐、垃圾评论识别、RAG 问答）

## 📚 文档

- [开发文档](docs/DEVELOPMENT.md) —— 架构设计、数据库结构、API 规范、里程碑验收标准

## 📄 License

暂未指定。
