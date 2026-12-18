# YouCC 个人博客 · 开发文档

> 本文档是项目**唯一开发基准**。后续所有代码、配置、部署与迭代均以本文档为准；实现与文档冲突时，先改文档再改代码。

| 项目 | 内容 |
|---|---|
| 项目名 | youcc_web（youcc-weblog + youcc-vue） |
| 文档版本 | v2.1 |
| 创建日期 | 2026-12-14 |
| 最近更新 | 2026-12-16（v2.1：本地开发 Meilisearch 环境口径统一） |
| 状态 | 已确认，可据此开发 |

**关联文档**

| 文档 | 内容 |
|---|---|
| [docs/API.md](API.md) | 接口文档：全部接口的参数、响应示例、错误码 |
| [docs/ARCHITECTURE.md](ARCHITECTURE.md) | 架构文档：部署拓扑、2G 内存预算、缓存/搜索架构、时序与降级 |
| [README.md](../README.md) | 仓库首页简介与快速开始 |

---

## 目录

1. [项目概述](#1-项目概述)
2. [已确认决策记录](#2-已确认决策记录)
3. [技术栈与版本](#3-技术栈与版本)
4. [总体架构](#4-总体架构)
5. [功能需求](#5-功能需求)
6. [数据库设计](#6-数据库设计)
7. [接口总览](#7-接口总览)
8. [核心设计](#8-核心设计)
9. [Spring AI 预留设计](#9-spring-ai-预留设计)
10. [部署](#10-部署)
11. [开发里程碑](#11-开发里程碑)
12. [编码规范与协作约定](#12-编码规范与协作约定)
13. [风险与备选方案](#13-风险与备选方案)
14. [待定事项](#14-待定事项)
15. [变更记录](#15-变更记录)

---

## 1. 项目概述

### 1.1 目标

构建一个功能完整、可长期维护、SEO 友好的个人技术博客：

- **前台**：面向访客的内容展示站。SSR 渲染，包含文章、分类、标签、归档、搜索（Meilisearch）、评论、友链、关于、RSS，支持深色模式与移动端。
- **后台**：单人管理员使用的管理面板。包含文章 Markdown 编辑（草稿自动保存）、分类标签管理、评论管理、图片管理、数据统计、站点设置、搜索索引管理。
- **AI 预留**：从架构层面预留 Spring AI 接入能力，默认关闭、不影响主流程，后续按需启用写作辅助、垃圾评论识别、语义问答。

### 1.2 定位与硬约束

个人单作者博客，日 PV 数千以内。**服务器为 2 核 2G 单台云服务器**，这是所有技术选型的第一约束：

- 引入两个**轻量**组件：**Redis**（约 40–60MB）承担缓存/计数/限流；**Meilisearch**（约 60–100MB）承担全文搜索。
- 明确**不引入**：Elasticsearch（JVM 堆 ≥1GB，2G 服务器不可接受）、Kafka/消息队列、K8s、服务网格、独立 ClickHouse。
- 全部组件由单机 Docker Compose 编排，一条命令启停；内存上限全部显式声明。

### 1.3 非目标（本期不做）

- 多用户 / 读者注册登录
- 评论审核流（评论免审核直出，仅保留隐藏/删除能力）
- 多主题切换（仅浅色/深色）
- 向量检索上线（RAG 仅预留接口）
- 多租户、国际化

### 1.4 关键能力一览

| 领域 | 方案 |
|---|---|
| 搜索 | **Meilisearch**：中文分词、拼写容错、同义词、高亮、联想、筛选排序；MySQL FULLTEXT 作为降级备胎 |
| 缓存 | **Redis**：公开接口读缓存、文章浏览量/PV/UV 计数缓冲、接口限流、索引重建分布式锁、热搜词 |
| 内容 | Markdown 编辑、后端渲染 + XSS 清洗、30s 草稿自动保存、图片存 MinIO |
| 展示 | Nuxt 3 SSR、SEO meta/JSON-LD、sitemap、RSS、深色模式 |
| 运维 | Docker Compose 7 个常驻容器、2G 内存预算表、完整降级矩阵 |

---

## 2. 已确认决策记录

| # | 决策点 | 结论 | 备注 |
|---|---|---|---|
| D1 | 功能范围 | **完整版**：文章/分类标签/Markdown/登录/评论/搜索/归档/友链/关于/图片/统计/RSS/草稿自动保存/深色模式/SEO | 见第 5 章 |
| D2 | 前端形态 | **Nuxt 3 SSR** | 公开页 SSR；`/admin/**` 降级 SPA |
| D3 | 数据库/ORM | **MySQL 8 + MyBatis-Plus** | FULLTEXT ngram 保留为搜索降级通道 |
| D4 | 部署 | **Docker Compose**，部署到已有的 **2C2G** 云服务器 | 7 容器，见 10.1 |
| D5 | 图片存储 | **MinIO** | bucket 公开只读，经 Nginx 同域代理 `/media/` |
| D6 | 评论策略 | **免审核直接展示** | IP 限流 + 蜜罐防刷，后台可隐藏/删除 |
| D7 | 认证方式 | **Redis 令牌**（不透明随机串，Bearer Header），滑动过期 | 可随时吊销；无 Cookie → 免疫 CSRF；见 4.4 |
| D8 | 文章 URL | `/post/{slug}` | slug 拼音/手填，见 8.1 |
| D9 | AI 接入 | **预留**：Spring AI BOM + 开关 + 接口隔离，默认关闭 | 见第 9 章 |
| D10 | AI 预留粒度 | **纯预留骨架**，不实现具体 AI 功能 | backlog 见 5.3 |
| D11 | 缓存 | **引入 Redis 7.x**，单实例，`maxmemory 128mb` + `allkeys-lru` | 用途见 8.5 |
| D12 | 搜索引擎 | **Meilisearch 1.x**（放弃 Elasticsearch，内存不允许） | 用途见 8.4 |
| D13 | 搜索接入方式 | 引入 **Meilisearch 官方 Java SDK**（`meilisearch-java` 0.22.1） | 写入为异步任务模型，用 `waitForTask` 等待完成，避免自写轮询 |
| D14 | 缓存一致性 | **Cache-Aside + 事务提交后删除 + TTL 兜底**；不做进程内二级缓存 | 见 8.5.4 |

---

## 3. 技术栈与版本

| 层 | 技术 | 版本 | 说明 |
|---|---|---|---|
| 语言 | Java | 17 | LTS |
| 后端框架 | Spring Boot | 3.5.0 | Web / Validation / Security / Actuator |
| ORM | MyBatis-Plus | 3.5.12 | 分页、逻辑删除、自动填充 |
| 数据库 | MySQL | 8.0+（本地 8.0.27） | InnoDB + ngram 全文索引（降级） |
| 缓存 | Redis | 7.x | Lettuce 客户端（spring-boot-starter-data-redis） |
| 搜索 | Meilisearch | 1.x | 中文分词内置；Java SDK 接入 |
| 认证 | Spring Security + Redis 令牌 | — | BCrypt 密码；不透明令牌存 Redis，滑动过期 |
| Markdown | flexmark-java | 0.64.8 | 后端渲染 + TOC/表格/任务列表 |
| XSS 清洗 | OWASP Java HTML Sanitizer | 20240325.1 | 存储前清洗 |
| AI（预留） | Spring AI | 1.0.0（BOM） | OpenAI 兼容 starter，默认关闭 |
| 构建 | Maven | 3.9+ | |
| 前端 | Nuxt 3 + Vue 3 + TS | Nuxt 3.16+ | 严格模式 |
| UI | Tailwind CSS / Element Plus | 4.x / 2.x | 前台自定义，后台组件库 |
| 编辑器 | md-editor-v3 | 4.x | ClientOnly 包裹 |
| SEO / 深色 / 图表 | @nuxtjs/seo / color-mode / ECharts | 3.x / 3.x / 5.x | |
| 对象存储 | MinIO | 本地 RELEASE.2023-09-30 | S3 兼容，Java SDK |
| 运行时 | Node.js | 22 LTS | |
| 网关 | Nginx | 1.27+ | TLS + 路由分流 |
| 编排 | Docker Compose | v2 | 7 服务 |

> 版本升级原则：小版本跟随最新稳定版；大版本升级需评估并更新本文档。当前优先保证 2G 内存可运行，而非追新。

---

## 4. 总体架构

### 4.1 部署拓扑

```
                        ┌──────────────────────────────────────────┐
 浏览器 ──HTTPS──▶      │  Nginx :443 (TLS / certbot)              │
                        └──┬──────────┬───────────┬────────────────┘
                           │ /        │ /api/     │ /media/
                           ▼          ▼           ▼
                ┌────────────────┐ ┌────────────┐ ┌──────────────┐
                │ youcc-vue      │ │youcc-weblog│ │ minio :9000  │
                │ Nuxt SSR :3000 │ │ Spring Boot│ │ bucket:      │
                │ 前台 + /admin  │ │ :8080      │ │ youcc-web    │
                └────────────────┘ └─────┬──────┘ └──────────────┘
                                         │
                     ┌───────────────────┼────────────────────┐
                     ▼                   ▼                    ▼
              ┌─────────────┐     ┌─────────────┐      ┌──────────────┐
              │ MySQL :3306 │     │ Redis :6379 │      │Meilisearch   │
              │ 主数据      │     │ 缓存/计数/限流│     │ :7700 索引    │
              └─────────────┘     └─────────────┘      └──────────────┘
```

- 所有服务同一 Docker 内网；仅 Nginx 暴露 80/443。
- 同域部署：`/`、`/api`、`/media` 同域名 → 无 CORS、无第三方 Cookie 问题。
- Redis 不持久化业务数据（可丢弃）；Meilisearch 索引可由 MySQL 全量重建（可丢弃）；**MySQL 与 MinIO 是仅有的权威数据**。

### 4.2 数据权威与派生关系

| 数据 | 权威来源 | 派生/副本 | 丢失后恢复方式 |
|---|---|---|---|
| 文章、评论、设置 | MySQL | Redis 缓存、Meilisearch 索引 | 缓存自然重建；索引全量重建 |
| 图片 | MinIO | 经 Nginx 代理 | 备份卷恢复 |
| 浏览量/PV/UV | MySQL（延迟落库） | Redis 计数缓冲 | 丢 ≤60s 增量，可接受 |
| 站内搜索 | Meilisearch | MySQL FULLTEXT 降级 | 后台一键重建 |

### 4.3 Nuxt SSR 请求双通道

| 场景 | 调用方 | API 基础地址 |
|---|---|---|
| 服务端渲染（SSR） | Nitro 服务端 | `http://youcc-weblog:8080`（生产内网）/ `http://localhost:8080`（开发） |
| 客户端导航 / 交互 | 浏览器 | `/api`（相对路径，经 Nginx） |

- `runtimeConfig` 区分 `apiBaseServer`（server-only）与 `public.apiBase = '/api'`。
- 开发环境 `nitro.devProxy` 把 `/api` 代理到 `localhost:8080`，开发/生产均无需 CORS。
- 数据获取统一封装 `useApiFetch`（封装 `useAsyncData` + `$fetch`，自动选择双通道）。

### 4.4 认证模型

- 仅后台需要认证，公开接口全部匿名。
- 登录签发**不透明随机令牌**（非 JWT），服务端副本存 Redis：`blog:auth:token:{token} → userId`，TTL 7 天；前端存 `localStorage`，请求携带 `Authorization: Bearer <token>`。
- **滑动过期**：剩余有效期低于 3 天时自动续到 7 天，用户在使用过程中不会突然掉线；连续 7 天未使用才需重新登录。
- 令牌可随时吊销：登出删除当前令牌；修改密码吊销该用户全部令牌。
- 不用 Cookie → 天然免疫 CSRF；风险由「同域 + CSP + 输入输出清洗 + 无第三方脚本」控制。
- 前端中间件 `admin`：无 token 跳登录；有 token 调 `/api/admin/auth/me` 校验，401 则清除并回登录页。
- Redis 不可用时管理接口返回 503（`50303`），不误报「未登录」。
- 登录限流（Redis）：单 IP 5 次/分钟，连续失败 10 次锁定 15 分钟。
- 管理员由 `DataInitializer` 首启创建（密码取 `ADMIN_INIT_PASSWORD`，未设置则随机生成并打印日志）。

### 4.5 仓库目录结构

```
youcc_web/
├── docs/
│   ├── DEVELOPMENT.md            # 本文档（唯一基准）
│   ├── API.md                    # 接口文档
│   └── ARCHITECTURE.md           # 架构文档
├── youcc-weblog/
│   ├── pom.xml
│   └── src/main/
│       ├── java/com/youcc/blog/
│       │   ├── BlogApplication.java
│       │   ├── common/           # Result、错误码、全局异常、工具
│       │   ├── config/           # Security、MyBatisPlus、Redis、Meili、限流
│       │   ├── controller/
│       │   │   ├── publicapi/    # /api 公开接口
│       │   │   └── admin/        # /api/admin 管理接口
│       │   ├── service/          # 业务接口（AuthService、TokenService、MinioService 等）
│       │   │   └── impl/         # 业务实现类
│       │   ├── mapper/  entity/  dto/
│       │   ├── security/         # 令牌过滤器、认证处理
│       │   └── ai/               # Spring AI 预留
│       └── resources/
│           ├── application.yml
│           ├── application-dev.yml
│           └── application-prod.yml
├── youcc-vue/
│   ├── nuxt.config.ts
│   ├── app.vue
│   ├── assets/css/
│   ├── components/  composables/  layouts/  middleware/
│   ├── pages/                    # 含 admin/
│   ├── server/routes/            # rss.xml 等
│   └── types/
└── deploy/
    ├── docker-compose.yml        # 生产（7 服务）
    ├── docker-compose.dev.yml    # 本地依赖（mysql/minio/redis/meili）
    ├── nginx/nginx.conf
    ├── mysql/init.sql
    └── .env.example
```

## 5. 功能需求

### 5.1 前台（访客）

| 编号 | 功能 | 说明 |
|---|---|---|
| F-01 | 首页 | 文章列表（分页）、置顶文章、侧栏：博主卡片、分类、标签云、最新评论、友链入口；数据走 Redis 缓存 |
| F-02 | 文章详情 | SSR 输出正文 HTML；TOC；代码高亮；上一篇/下一篇；相关文章（Meilisearch 相似文档）；浏览量上报（异步）；评论区 |
| F-03 | 分类页 | 按分类筛选文章列表 + 分页 |
| F-04 | 标签页 | 按标签筛选文章列表 + 分页 |
| F-05 | 归档页 | 年→月分组，一次请求返回全量摘要 |
| F-06 | 搜索页 | `/search?keyword=`，Meilisearch 检索；高亮、联想、拼写容错；失败自动降级 MySQL |
| F-07 | 评论 | 免审核直出；一级回复；分页；蜜罐 + Redis 限流 |
| F-08 | 友链页 | 后台维护的友链卡片（缓存） |
| F-09 | 关于页 | 渲染设置中的 Markdown（缓存） |
| F-10 | SEO | SSR + 动态 meta/og、canonical、sitemap、robots、RSS、JSON-LD |
| F-11 | 深色模式 | 跟随系统 + 手动切换，持久化，SSR 无闪烁 |
| F-12 | 移动端 | 全站响应式，导航抽屉 |
| F-13 | 错误页 | 404 / 500 自定义页 |
| F-14 | 搜索建议 | 搜索框输入 ≥200ms 防抖请求 `/api/search/suggest`，返回 Top5 标题联想 + 标签补全 |
| F-15 | 热门搜索 | 侧栏/搜索页展示近 7 日热搜词 Top10（Redis 计数） |

### 5.2 后台（管理员，`/admin/**`，SPA）

| 编号 | 功能 | 说明 |
|---|---|---|
| A-01 | 登录 / 登出 / 改密码 | Redis 令牌（滑动过期）；Redis 限流防爆破 |
| A-02 | 数据概览 | 文章/评论/总浏览；近 N 天 PV/UV 趋势；热门文章 Top10；缓存命中率与搜索索引状态卡片 |
| A-03 | 文章列表 | 草稿/已发布筛选、关键词搜索、分页、置顶、逻辑删除 |
| A-04 | 文章编辑 | Markdown 分屏、实时预览、粘贴上传、封面、分类/标签（可即时新建）、摘要、slug 校验、发布/存草稿、30s 自动保存 + localStorage 兜底 |
| A-05 | 分类管理 | CRUD、排序；删除校验引用 |
| A-06 | 标签管理 | CRUD；删除清理关联 |
| A-07 | 评论管理 | 按文章筛选、隐藏/恢复、删除（含子回复） |
| A-08 | 图片管理 | 上传 ≤5MB（jpg/png/webp/gif）、图库分页、复制 URL、删除对象 |
| A-09 | 友链管理 | CRUD、排序、显隐 |
| A-10 | 站点设置 | 站点名/副标题/描述/关键词/公告/关于/页脚/备案号/社交链接/博主信息；**保存后自动失效相关缓存** |
| A-11 | AI 预留入口 | AI 设置页占位（启用状态、模型、调用日志） |
| A-12 | 搜索索引管理 | 查看索引状态（文档数、健康）、**全量重建**、按 id 单条重建、删除测试索引；重建为异步任务并显示进度 |
| A-13 | 缓存管理 | 查看关键 Key 组、按组失效（首页/文章/分类/标签/设置）、查看命中率估算 |

### 5.3 AI 功能 Backlog（预留，按需启用）

| 优先级 | 功能 | 依赖 |
|---|---|---|
| P1 | 一键生成摘要 / 推荐标签 / 标题润色 / SEO 描述 | ChatModel |
| P2 | 垃圾评论语义识别（与 Redis 限流互补） | ChatModel |
| P2 | 写作辅助对话（SSE 流式） | ChatModel 流式 |
| P3 | 相似文章推荐 / 知识库 RAG 问答 | EmbeddingModel + VectorStore（选型待定；可复用 Meilisearch 向量搜索） |

### 5.4 缓存（Redis）— 用在什么地方、提供什么能力

> 立场：这是个人博客，缓存只为**降低 DB 压力、提升 SSR 首屏速度、支撑计数与限流**，不追求复杂一致性。所有缓存**可随时清空**，系统只是变慢，不会出错。

| 编号 | 缓存场景 | 缓存什么 | Key | TTL | 失效时机 | 收益 |
|---|---|---|---|---|---|---|
| C-01 | 首页文章列表 | 分页结果（卡片字段，不含正文） | `blog:home:list:{page}:{size}` | 5 min | 文章发布/撤回/编辑/置顶/删除 | 首页 SSR 从 3 次查询降为 1 次 GET |
| C-02 | 文章详情 | 完整详情 DTO（含 html、标签、前后篇） | `blog:article:{slug}` | 30 min | 该文章保存/发布/撤回/删除 | 详情页最热路径，SSR 免查 |
| C-03 | 分类/标签全量 | 列表 + 文章数统计 | `blog:category:all` / `blog:tag:all` | 30 min | 分类标签增删改、文章发布 | 侧栏每页都用，避免 COUNT |
| C-04 | 归档列表 | 年/月分组摘要 | `blog:archive:all` | 30 min | 文章发布/撤回/删除 | 归档只读，命中率极高 |
| C-05 | 站点设置 | 公开设置子集 | `blog:setting:public` | 60 min | 后台保存设置 | 每个页面 SSR 都读取 |
| C-06 | 友链列表 | 可见友链 | `blog:friend:list` | 60 min | 友链增删改/显隐 | |
| C-07 | 关于页 | 渲染后 HTML | `blog:page:about` | 60 min | 设置更新 | |
| C-08 | 评论区第一页 | 评论树（隐藏 email） | `blog:comment:{articleId}:p1` | 10 min | 新评论/隐藏/删除 | |
| C-09 | 浏览量计数 | 文章增量计数 | `blog:view:incr:{articleId}` | 持久（落库后删） | 定时任务每 60s 落库 | 高并发写合并，文章页无写放大 |
| C-10 | 每日 PV/UV | `INCR` 计数 + UV SET | `blog:stat:pv:{yyyyMMdd}` / `blog:stat:uv:{yyyyMMdd}` | 2 天 | 定时任务每 60s 落库 | 浏览上报零 DB 写 |
| C-11 | 热搜词 | 搜索词 ZSET 计数 | `blog:search:hot:{yyyyMMdd}` | 8 天 | 自然过期 | 热门搜索榜 |
| C-12 | 接口限流 | 各限流计数器 | `blog:rl:{scene}:{ip}` | 场景而定 | 自然过期 | 评论/登录/上传/搜索防刷 |
| C-13 | 搜索联想防抖缓存 | 热门前缀联想结果 | `blog:suggest:{hash}` | 5 min | 文章索引变更清空 | 搜索框高频请求保护 |
| C-14 | 索引重建锁 | 分布式锁（防并发重建） | `blog:lock:search:rebuild` | 30 min（自动续期） | 任务结束手动释放 | 保证同一时刻只一个重建任务 |
| C-15 | 登录令牌（非缓存） | 令牌 → 用户 ID 映射 | `blog:auth:token:{token}` / `blog:auth:user:{userId}` | 7 天（滑动） | 登出 / 改密码 / 过期 | 认证与吊销 |

**缓存带来的具体功能能力**

1. **SSR 加速**：公开页全部数据来自缓存，Nitro 服务端渲染耗时稳定在几十毫秒。
2. **接口合并**：首页原先「列表 + 分类 + 标签 + 设置 + 友链」5 次查询合并为并行 5 次 GET（多数命中）。
3. **写压合并**：浏览量从「每次访问 UPDATE」变为「内存 INCR + 60s 批量落库」，MySQL 写入量降低 1–2 个数量级。
4. **限流与防刷**：评论 60s/条、5 条/小时；登录 5 次/分钟、失败 10 次锁 15 分钟；上传 20 次/分钟；搜索 30 次/分钟。
5. **分布式锁**：索引重建、定时任务幂等（单实例也保证不会并发重复执行）。
6. **可观测**：后台展示缓存键数量、命中率、热点 Key（`INFO` + 计数器统计）。

**明确不做**：不做进程内 Caffeine 二级缓存（多实例/热部署下更易脏）、不缓存后台管理接口、不缓存用户私有数据（本来也没有）、不做缓存预热（首次访问自然回填）。

### 5.5 搜索（Meilisearch）— 用在什么地方、提供什么能力

| 编号 | 检索场景 | 能力 | 入口 |
|---|---|---|---|
| S-01 | 全站文章搜索 | 标题/摘要/正文/标签混合检索，相关度排序 | `/search` 页、首页搜索框 |
| S-02 | 中文分词 | Meilisearch 内置 CJK 分词（无需插件），"分布式缓存"可切出词 | 全站 |
| S-03 | 拼写容错 | Typo 容错（默认 1–2 个字符），"meilssearch" 也能命中 | 全站 |
| S-04 | 搜索建议 | 输入联想：Top5 标题 + Top3 标签，200ms 防抖 | 搜索框下拉 |
| S-05 | 结果高亮 | 返回 `_formatted` 字段，前端渲染 `highlighted` 片段（服务端已转义） | 搜索结果卡片 |
| S-06 | 关键词筛选 | 按分类、标签、年份筛选；按时间/浏览量排序 | 搜索结果侧栏 |
| S-07 | 同义词 | 自定义词库（如 `springboot → spring boot`），后台可维护 JSON | 全站 |
| S-08 | 停用词 | 过滤「的、了、是」等，提升相关度 | 全站 |
| S-09 | 相似文章 | 以当前文章摘要做检索（排除自身），返回 5 篇相似 | 文章详情「相关文章」 |
| S-10 | 热门搜索 | 结合 Redis ZSET 统计近 7 日检索词 | 搜索页侧栏 |
| S-11 | 索引同步 | 文章发布/更新/撤回/删除时异步增量更新索引（1 条文档） | 后台/文章保存 |
| S-12 | 索引重建 | 从 MySQL 全量重建（分批 500 条），Redis 锁防并发，后台显示进度 | 后台索引管理 |
| S-13 | 搜索降级 | Meilisearch 不可用时自动回退 MySQL FULLTEXT，响应标记 `degraded:true` | 全站 |
| S-14 | 搜索日志 | 记录检索词、结果数、耗时（采样），后台可看「零结果词」以优化内容 | 后台 |
| S-15 | 索引健康检查 | 定时探测 Meilisearch 健康并上报 Actuator/后台状态卡片 | 运维 |

**索引文档结构**（`articles` 索引，主键 `slug`）：

```json
{
  "id": "spring-boot-redis-cache",
  "slug": "spring-boot-redis-cache",
  "title": "Spring Boot 中使用 Redis 做缓存",
  "summary": "缓存一致性与失效策略…",
  "content": "去标记纯文本全文",
  "categoryName": "Java",
  "categorySlug": "java",
  "tags": ["Redis", "Spring Boot"],
  "tagSlugs": ["redis", "spring-boot"],
  "publishedAt": 1765756800,
  "views": 128,
  "cover": "/media/2026/12/xxx.webp",
  "readingTime": 8
}
```

可检索字段 `title, summary, content, categoryName, tags`；可筛选 `categorySlug, tagSlugs, publishedAt`；可排序 `publishedAt, views`；`title` 权重高于 `summary`，高于 `content`。

---

## 6. 数据库设计

### 6.1 建库

```sql
CREATE DATABASE IF NOT EXISTS youcc_web
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

实际脚本：`deploy/mysql/init.sql`（字段与索引均带 COMMENT 说明）。MySQL 需 `ngram_token_size=2`（默认值）。

### 6.2 表清单（12 张）

| 表 | 说明 | 与缓存/搜索的关系 |
|---|---|---|
| `user` | 管理员 | 无 |
| `category` | 分类 | 缓存 C-03；索引字段 |
| `tag` | 标签 | 缓存 C-03；索引字段 |
| `article` | 文章（md/html/plain 三份内容） | 缓存 C-01/02/04；索引源 |
| `article_tag` | 文章-标签关联 | 索引源 |
| `comment` | 评论 | 缓存 C-08 |
| `friend_link` | 友链 | 缓存 C-06 |
| `attachment` | MinIO 对象记录 | 无 |
| `setting` | 站点设置 KV | 缓存 C-05/07 |
| `visit_daily` | 每日 PV | 缓存 C-10 落库目标 |
| `visit_uv` | 每日 UV 去重 | 缓存 C-10 落库目标 |
| `ai_call_log` | AI 调用日志（预留） | 无 |

> 不新增搜索/缓存表：索引在 Meilisearch、缓存与计数在 Redis，MySQL 保持纯粹的主数据。

### 6.3 关键字段约定

| 字段 | 约定 |
|---|---|
| `article.content_md` | 原始 Markdown，编辑回显用 |
| `article.content_html` | 后端 flexmark 渲染 + Sanitizer 清洗结果，前台直接输出 |
| `article.content_plain` | 去标记纯文本，进 Meilisearch 的 `content` 字段 + 摘要回退 + MySQL 降级检索 |
| `article.status` | 0 草稿 / 1 发布；仅发布文章进索引与缓存 |
| `article.deleted` | 逻辑删除；MyBatis-Plus `@TableLogic` |
| `comment.email/ip` | 永不对外返回（DTO 层面剔除） |
| `visit_uv.ip_hash` | SHA-256(IP + salt)，不存明文 |

### 6.4 设置键（`setting.config_key`）

| config_key | 说明 | 缓存 |
|---|---|---|
| `site_title` / `site_subtitle` | 站点名 / 副标题 | C-05 |
| `site_description` / `site_keywords` | 默认 SEO 描述 / 关键词 | C-05 |
| `announcement` | 首页公告 | C-05 |
| `about_content` | 关于页 Markdown | C-07 |
| `footer_copyright` | 页脚版权 | C-05 |
| `icp_number` | ICP 备案号 | C-05 |
| `social_links` | JSON 数组 `[{name,url,icon}]` | C-05 |
| `owner` | JSON：昵称、头像、简介 | C-05 |
| `search_synonyms` | JSON：同义词表（增量推送到 Meilisearch） | — |

### 6.5 数据一致性约定

- 文章逻辑删除，前台/列表/搜索/索引全部过滤。
- 分类/标签删除前校验引用；文章-标签关联采用「删旧→插新」。
- 评论删除含子回复；隐藏为 `status=0` 并清 C-08。
- 附件删除先删对象再删记录，失败则中止。
- 多表写操作 `@Transactional`；**缓存失效在事务提交后执行**（`TransactionSynchronizationManager` 或 `@TransactionalEventListener(AFTER_COMMIT)`）；索引同步异步执行。

## 7. 接口总览

> 完整接口文档见 **[docs/API.md](API.md)**（参数、响应 JSON、错误码、示例）。本章只列清单与公共约定。

### 7.1 公共约定

- Base path：公开 `/api`；管理 `/api/admin`（需 `Authorization: Bearer <token>`）。
- 统一响应：`{ "code": 0, "message": "ok", "data": ... }`；分页 `data = {records,total,page,size}`。
- JSON camelCase；时间 UTC `yyyy-MM-dd HH:mm:ss`；错误码见 API.md 第 2 章。
- 命中缓存的公开接口响应头附 `X-Cache: HIT|MISS`；搜索响应附 `X-Search-Engine: meili|mysql-degraded`。

### 7.2 公开接口（13 + 新增 4）

| 方法 | 路径 | 说明 | 缓存 |
|---|---|---|---|
| GET | `/api/articles` | 文章分页列表 | C-01 |
| GET | `/api/articles/{slug}` | 文章详情 | C-02 |
| GET | `/api/articles/{slug}/related` | 相关文章（Meili 相似） | — |
| POST | `/api/articles/{id}/view` | 浏览上报（Redis 计数） | C-09/C-10 |
| GET | `/api/categories/list` | 分类列表 + 文章数 | C-03 |
| GET | `/api/tags/list` | 标签列表 + 使用次数 | C-03 |
| GET | `/api/archives` | 归档分组 | C-04 |
| GET | `/api/search` | **Meilisearch 搜索**（降级 MySQL） | — |
| GET | `/api/search/suggest` | **搜索联想 Top5 标题 + Top3 标签** | C-13 |
| GET | `/api/search/hot` | **近 7 日热搜词 Top10** | C-11 |
| GET | `/api/comments` | 评论分页 | C-08 |
| POST | `/api/comments` | 发表评论（限流） | 清 C-08 |
| GET | `/api/friend-links` | 可见友链 | C-06 |
| GET | `/api/settings/public` | 公开设置 | C-05 |
| GET | `/api/sitemap-data` | sitemap 数据源 | — |
| GET | `/api/health` | 健康检查（含 Redis/Meili 状态） | — |

### 7.3 管理接口（需 Bearer）

| 分类 | 接口 |
|---|---|
| 认证 | `POST /auth/login`、`POST /auth/logout`、`GET /auth/me`、`PUT /auth/password` |
| 文章 | `GET/POST /articles`、`GET/PUT/DELETE /articles/{id}`、`PUT /articles/{id}/draft`、`/publish`、`/unpublish`、`/top`、`GET /articles/slug-available` |
| 分类 | `GET /categories/list`、`POST /categories/create`、`PUT /categories/{id}/update`、`DELETE /categories/{id}/delete` |
| 标签 | `GET /tags/list`、`POST /tags/create`、`PUT /tags/{id}/update`、`DELETE /tags/{id}/delete` |
| 评论 | `GET /comments`、`PUT /comments/{id}/status`、`DELETE /comments/{id}` |
| 友链 | `GET/POST /friend-links`、`PUT/DELETE /friend-links/{id}` |
| 附件 | `POST /attachments`、`GET /attachments`、`DELETE /attachments/{id}` |
| 统计 | `GET /stats/overview` |
| 设置 | `GET/PUT /settings` |
| 搜索索引 | `GET /search/index/status`、`POST /search/index/rebuild`、`PUT /search/index/articles/{slug}`、`DELETE /search/index/articles/{slug}`、`GET /search/index/rebuild/status` |
| 缓存 | `GET /cache/stats`、`DELETE /cache/groups/{group}` |
| AI（预留） | `POST /ai/summarize`、`POST /ai/suggest-tags`、`GET /ai/status`、`GET /ai/logs` |

---

## 8. 核心设计

### 8.1 Markdown 管线与 slug

**渲染（保存时，后端）**

1. flexmark 解析 `content_md`：Tables、Autolink、TaskList、Strikethrough、AnchorLink（标题 id 供 TOC）。
2. 输出 HTML 经 OWASP Java HTML Sanitizer 清洗：允许常用标签与 `class`；`<script>`、事件属性、`javascript:` 移除；`<img src>` 仅允许 `/media/` 或 `https://`。
3. 同时提取 `content_plain`（去标签、合并空白），进 MySQL FULLTEXT 与 Meilisearch `content` 字段。
4. 阅读时长：`ceil(中文字数/400 + 英文词数/200)`，最小 1 分钟。
5. 摘要为空时取 `content_plain` 前 120 字。

**前端**：`v-html` 渲染已清洗 HTML；hydration 后 highlight.js 高亮；TOC 由前端从 h2/h3 提取。

**slug 规则**

- 手填须满足 `[a-z0-9-]{1,200}`；不填则标题经 pinyin4j 转拼音、空格转 `-`。
- 纯符号/空结果回退 `post-{yyyyMMdd}-{6位随机}`；冲突追加 `-2`、`-3`。
- 发布后仍可改（不做旧 URL 重定向，个人博客可接受）；改 slug 时同步删除旧索引文档。

### 8.2 图片存储（MinIO）

- bucket `youcc-web`（本地已创建）；策略公开只读 GetObject、禁 ListBucket。
- 上传：后端 MinIO SDK → 对象键 `yyyy/MM/{uuid}.{ext}` → `attachment` 表 → 返回 `/media/{objectKey}`。
- 访问：Nginx `location /media/ { proxy_pass http://minio:9000/youcc-web/; }`，`Cache-Control: public, max-age=31536000, immutable`。
- MinIO 控制台不对外暴露。抽象 `StorageService`，未来可切云 OSS。
- 本地开发复用已有 minio 容器：API 9000、控制台 **9090**，账号 `quanxiaoha/quanxiaoha`。

### 8.3 搜索架构（Meilisearch）

#### 8.3.1 接入方式

- 后端用 Meilisearch 官方 Java SDK（`meilisearch-java`）连接 `http://meilisearch:7700`（开发 `localhost:7700`），构造 `Client` 时传入 master key。
- 只用到三个能力：`index.addDocuments`（增量写）、`index.search`（检索）、`index.deleteDocuments`（删除）。
- 写入后统一 `client.waitForTask(taskUid, timeout)` 确认索引任务完成（默认 10s 超时，超时记 WARN 并交给后台重建兜底）。
- 配置集中 `blog.search.*`：`enabled`、`host`、`api-key`、`index-name`、`timeout`、`synonyms`。

#### 8.3.2 索引设置（启动时幂等下发）

| 设置 | 值 |
|---|---|
| `searchableAttributes` | `["title","summary","tags","categoryName","content"]`（顺序即权重） |
| `filterableAttributes` | `["categorySlug","tagSlugs","publishedAt","status"]` |
| `sortableAttributes` | `["publishedAt","views"]` |
| `rankingRules` | `["words","typo","proximity","attribute","sort","exactness","publishedAt:desc"]` |
| `stopWords` | 内置中文常见虚词 |
| `synonyms` | 读取 `setting.search_synonyms` |
| `pagination.maxTotalHits` | 1000（避免深分页） |

#### 8.3.3 同步策略（写路径）

| 触发 | 动作 | 时机 |
|---|---|---|
| 文章发布/编辑（已发布） | addOrUpdate 1 条文档 | 事务提交后异步 |
| 文章转为草稿/删除 | delete 1 条文档 | 事务提交后异步 |
| 分类/标签改名 | 批量更新受影响文章文档（按分类/标签查 id 集合） | 异步 |
| 全量重建 | 分批 500 条 addOrUpdate，Redis 锁保护 | 后台手动/运维 |

- 异步用 `TaskExecutor`（有界队列 200，拒绝策略 DiscardOldest），失败写日志并允许后台「单条重建」修复。
- 同步实现为 `SearchSyncService`，业务代码只发 Spring 事件（`ArticleChangedEvent`），解耦。

#### 8.3.4 查询与降级

1. 请求进 `SearchService.search(q, filters, page)`。
2. 若 `blog.search.enabled=false` 或 Meilisearch 探测失败（连续 3 次或 1s 超时）→ 走 MySQL FULLTEXT 降级：`MATCH(...) AGAINST(...)`，返回结构保持一致，`degraded=true`。
3. 健康探测结果缓存 30s（避免每请求都探测）；后台状态卡片直读该值。
4. 检索词写入 Redis ZSET（C-11），供热搜榜。

#### 8.3.5 为什么选 Meilisearch 而不是 Elasticsearch

| 维度 | Meilisearch | Elasticsearch |
|---|---|---|
| 常驻内存 | 约 60–100MB | JVM 堆建议 ≥1GB |
| 启动时间 | <2s | 10–30s |
| 中文分词 | 内置 CJK | 需 IK 插件 |
| 运维 | 单二进制/单容器 | 单节点也需调 JVM/分片 |
| 2G 服务器 | 可行 | **不可行** |

### 8.4 缓存架构（Redis）

#### 8.4.1 部署与配置

- 单实例 Redis 7，容器 `command: ["redis-server","--appendonly","no","--maxmemory","128mb","--maxmemory-policy","allkeys-lru"]`（不落盘，纯缓存）。
- Spring：`spring-boot-starter-data-redis`（Lettuce，共享连接）。
- 序列化：Value 用 `GenericJackson2JsonRedisSerializer`（带类型信息），Key 用 String 序列化，统一 `blog:` 前缀。

#### 8.4.2 访问方式

- 业务通过 `CacheService`（封装 `RedisTemplate`）而不是直接注入 `RedisTemplate`：提供 `get(key, type, loader, ttl)` 读穿、`evict(group)` 按组失效、`incr`、`zincr`、`tryLock`。
- 读穿（Cache-Aside）：`get` 未命中 → 加载 → 写入；为了避免缓存穿透，空结果也缓存（短 TTL 60s）。

#### 8.4.3 组失效（避免 SCAN 全库）

每个缓存组维护一个版本号 Key：`blog:version:{group}`。
- 读 Key 时把版本号拼进 Key：`blog:home:list:v3:{page}:{size}`。
- 失效某组只需 `INCR blog:version:{group}`，旧 Key 自然过期，**无需 SCAN/KEYS**。

组划分：`home`、`article`、`category`、`tag`、`archive`、`setting`、`friend`、`comment`、`suggest`。

#### 8.4.4 一致性策略

1. 写操作（保存文章等）在 **事务内**只处理 MySQL。
2. 事务提交后（`AFTER_COMMIT`）执行：`INCR 版本号`（组失效）+ 异步同步搜索索引。
3. 所有 Key 均带 TTL（最长 60 min）作为兜底，防止漏删导致永久脏数据。
4. 后台提供「按组失效」和「全部失效」按钮，运维兜底。
5. 不做双写、不做事前删除、不做进程内二级缓存 —— 简单优先，2G 服务器上的一致性收益远小于复杂度成本。

#### 8.4.5 计数缓冲（浏览量/PV/UV）

- 浏览上报：`INCR blog:view:incr:{id}`、`INCR blog:stat:pv:{date}`、`SADD blog:stat:uv:{date} {ipHash}`，**全部内存操作**，同 IP 去重（按文章 5 次/分钟用 Redis 限流 Key 控制）。
- 每 60s `@Scheduled` 任务：`GETDEL` 各文章增量 → `UPDATE article SET views = views + ?`；PV 增量落 `visit_daily`（UPSERT）；UV 集合 `SCARD` 后按需落 `visit_uv`（或直接以 Redis 集合作为当日 UV 源，次日转存 MySQL）。
- 进程优雅停机时执行一次 flush，损失 ≤60s 计数可接受。

#### 8.4.6 限流（Redis 实现）

| 场景 | 规则 | Key |
|---|---|---|
| 评论 | 60s 1 条 / 1h 5 条 | `blog:rl:comment:{ip}` |
| 登录频率 | 5 次/分钟 | `blog:rl:login:{ip}` |
| 登录连续失败计数 | 10 次锁定 15 分钟 | `blog:rl:login:fail:{ip}` |
| 登录锁定标记 | 有效期即锁定时长（15 分钟） | `blog:rl:login:lock:{ip}` |
| 上传 | 20 次/分钟 | `blog:rl:upload:{ip}` |
| 搜索 | 30 次/分钟（含联想） | `blog:rl:search:{ip}` |
| 浏览上报 | 每文章每 IP 5 次/分钟 | `blog:rl:view:{ip}:{id}` |

- 实现：Lua 脚本原子执行 `INCR` + 首次 `EXPIRE`（固定窗口）；统一 `RateLimiter` 工具，超限抛 `42901`。
- 单实例无需考虑多节点同步；Key 全部带 TTL 自动清理。

#### 8.4.7 Redis 内存预算

`maxmemory 128mb`，`allkeys-lru`。文章缓存通常 10–30MB，计数与限流 Key 数 MB，128MB 足够且有 LRU 兜底。

### 8.5 评论与防刷

- 免审核直出，`status` 仅用于隐藏。
- 三层防刷：蜜罐（隐藏字段有值即静默丢弃并返回成功）；Redis 限流（8.4.6）；内容校验（长度、连续 URL ≤2、空内容拒绝）。
- 嵌套回复仅一级；渲染按「顶级 + 回复」分组。邮箱永不展示；外链 `rel="nofollow noopener"`。

### 8.6 访问统计

- 采集：Redis（8.4.5）；落库：60s 定时；展示：后台趋势图查 `visit_daily` + UV；热门文章 `ORDER BY views`。
- IP 仅存哈希（SHA-256 + salt），不落明文。

### 8.7 SEO

- 公开页全 SSR；`useSeoMeta` 输出 title/description/og/twitter/canonical。
- 文章页 `og:type=article` + `publishedTime`，注入 `BlogPosting` JSON-LD。
- sitemap 由 @nuxtjs/seo 动态源读取 `/api/sitemap-data`；robots 声明 sitemap；RSS 由 Nitro route 生成（20 篇摘要 + 链接）。

### 8.8 深色模式

- `@nuxtjs/color-mode`（class 策略），SSR 注入 class 防闪烁；Tailwind `dark` 变体 + CSS 变量双套主题；代码高亮主题随深浅切换。

### 8.9 草稿自动保存

- 变更后 30s 防抖调 `PUT /api/admin/articles/{id}/draft`；每 10s 写 `localStorage`；进入编辑器时本地草稿较新则提示恢复；保存成功清除本地草稿。

---

## 9. Spring AI 预留设计

### 9.1 目标

默认关闭、零配置可启动；启用只增实现，不改核心业务。

### 9.2 依赖与开关

- pom 用 `spring-ai-bom` 1.0.0；`spring-ai-starter-model-openai` 依赖先注释保留，启用时取消注释。
- 配置：`blog.ai.enabled=false`；AI Bean 全部 `@ConditionalOnProperty`，关闭时注入 `NoopBlogAiService` 抛 `50301`。

### 9.3 代码结构

```
com.youcc.blog.ai
├── config/  AiProperties, AiConfig
├── service/ BlogAiService（接口）, impl/DefaultBlogAiService, impl/NoopBlogAiService
├── task/    AiTaskService（@Async + ai_call_log 落库）
└── controller/admin/AiController
```

### 9.4 启用时遵守的约束

- 异步/流式调用，禁止在事务内；每次调用写 `ai_call_log`（scene/model/tokens/latency/status）。
- 失败降级不影响主流程；管理端按分钟限流（Redis）；提示词集中在 `resources/prompts/`。
- P3 的 RAG 可评估直接使用 Meilisearch 的向量搜索能力，避免新增组件。

---

## 10. 部署

### 10.1 服务编排（生产 `deploy/docker-compose.yml`，7 容器）

| 服务 | 镜像/构建 | 内存上限 | 说明 |
|---|---|---|---|
| nginx | nginx:1.27-alpine | 64m | 唯一对外入口 |
| youcc-vue | Node 22 多阶段构建 | 384m | Nuxt SSR |
| youcc-weblog | Maven + JRE 17 多阶段 | 640m | Spring Boot（`-Xmx384m` 建议） |
| mysql | mysql:8.0 | 512m | 权威数据，命名卷 |
| minio | 本地固定版本 | 256m | 图片 |
| redis | redis:7-alpine | 160m | `maxmemory 128mb` |
| meilisearch | getmeili/meilisearch:v1.53.3 | 256m | `MEILI_MAX_INDEXING_MEMORY=128Mb` |

内存合计上限约 2.27G（含系统与构建余量），运行时实际占用预计 1.3–1.6G，2C2G 可运行；**构建阶段不在服务器上进行**（本地/CI 构建镜像后推送或上传，或在服务器临时加 swap）。

依赖顺序：weblog → mysql/redis/meili（healthcheck）；nginx → vue/weblog/minio。

本地开发 `deploy/docker-compose.dev.yml` 启动 mysql/minio/redis/meili；前后端在宿主机运行。

本机开发环境约定（与 `docker-compose.dev.yml` 保持一致，改一边必须同步另一边）：

- 镜像固定 `getmeili/meilisearch:v1.53.3`，**不使用 `latest`**；升级为单向迁移（启动时自动改索引格式，不能回退），升级前先备份数据目录；
- 容器名 `meilisearch`，仅绑定 `127.0.0.1:7700`，不暴露到局域网；
- 数据目录 `E:\docker\meilisearch\data`（挂载到容器 `/meili_data`），不用命名卷，与 mysql8/minio 的落盘习惯一致；
- master key 默认 `dev-master-key-change-me`，与后端 `application.yml` 的 `MEILI_MASTER_KEY` 默认值一致；后端只存在一把管理钥匙（master/admin key），搜索请求由后端代理，前端不直连 Meilisearch；
- 索引可由 MySQL 全量重建，因此不纳入备份；删除容器不会删掉 E 盘数据，需要彻底清空时手动删除 `E:\docker\meilisearch\data` 目录。


### 10.2 Nginx 路由

```nginx
location /api/ { proxy_pass http://youcc-weblog:8080; ... }
location /media/ { proxy_pass http://minio:9000/youcc-web/; expires 365d; }
location / { proxy_pass http://youcc-vue:3000; ... }
```

Redis 与 Meilisearch **仅内网**，不映射到宿主机（开发环境例外，仅绑定 127.0.0.1）。

### 10.3 环境变量（`deploy/.env.example` 新增）

```bash
# Redis
REDIS_HOST=redis
REDIS_PORT=6379
REDIS_PASSWORD=
REDIS_MAXMEMORY=128mb

# Meilisearch
MEILI_HOST=http://meilisearch:7700
MEILI_MASTER_KEY=change-me-16chars-min   # 开发环境默认 dev-master-key-change-me（与 application.yml 一致）
MEILI_INDEX=articles
SEARCH_ENABLED=true
```

### 10.4 上线清单

1. 服务器装 Docker + Compose；
2. 本地构建镜像（或 GitHub Actions）后传输/推送；
3. `cp .env.example .env` 填好密码与 `MEILI_MASTER_KEY`；
4. `docker compose up -d`；
5. 后台执行「全量重建索引」；
6. 域名 + certbot + Nginx reload；
7. 登录后台改密码、完善站点设置。

### 10.5 备份

- MySQL：每日 `mysqldump --single-transaction` 压缩，保留 14 天。
- MinIO：`mc mirror` 到备份卷，每周。
- Redis/Meilisearch：**不备份**（可重建）。
- `.env`：单独安全保存。

---

## 11. 开发里程碑

> 每阶段结束对照验收标准逐项勾选，通过后打 tag（`m1`…`m7`）再进入下一阶段。

### M1 项目骨架（tag: m1）

**交付**：目录结构；Spring Boot 骨架（health、Result/错误码/异常、MyBatis-Plus、Security 放行、Redis/Meili 客户端配置但**可关闭**）；Nuxt 骨架（Tailwind、布局、首页占位、双通道、devProxy）；deploy 全套（compose dev/prod 7 服务、init.sql、nginx、.env.example）；AI 预留；DataInitializer。

**验收**：
- [ ] dev compose 起 mysql/minio/redis/meili，全部 healthy；
- [ ] 后端启动成功，未配置 AI/Meili 也能启动；`/api/health` 返回依赖状态；
- [ ] 前端 SSR 首页可访问，`/api` 经 devProxy 打通；
- [ ] init.sql 与第 6 章一致。

### M2 认证与文章内核（tag: m2）

**交付**：登录/登出/me/改密码（Redis 限流）；文章/分类/标签管理；Markdown 管线；slug；草稿自动保存；后台布局。

**验收**：
- [ ] token 存储/自动携带/401 回登录；
- [ ] 文章 CRUD、发布/撤回、置顶可用；
- [ ] `<script>` 注入被清洗；
- [ ] 30s 自动保存 + localStorage 兜底提示。

### M3 前台展示与 SEO（tag: m3）

**交付**：首页/详情/分类/标签/归档/友链/关于；TOC/高亮/前后篇；深色模式；404/500；SEO meta 与 JSON-LD。

**验收**：
- [ ] 全站源码含正文（SSR 可抓取）；
- [ ] 375px 移动端正常；
- [ ] 深色模式无闪烁并持久化。

### M4 搜索与评论、RSS（tag: m4）

**交付**：Meilisearch 接入（索引设置、同步、查询、降级、重建）；搜索页 + 联想 + 热搜；评论；sitemap/robots/RSS。

**验收**：
- [ ] 发布文章后 2s 内可搜到；草稿不可搜；
- [ ] 中文检索命中、拼写容错生效、高亮正常；
- [ ] 停掉 Meilisearch 后搜索自动降级且页面不报错；
- [ ] 后台全量重建索引完成且文档数 = 已发布文章数；
- [ ] 连续刷评论被限流 429，蜜罐静默丢弃；
- [ ] `/rss.xml`、`/sitemap.xml` 合法。

### M5 缓存、图片、统计与设置（tag: m5）

**交付**：Redis 缓存层（C-01~C-08、C-13）与组失效；计数缓冲落库（C-09/10）；限流全面接入；MinIO 上传/图库；统计图表；友链/设置；后台缓存管理与索引管理页。

**验收**：
- [ ] 二次访问公开接口响应头 `X-Cache: HIT`；
- [ ] 保存文章后相关缓存组版本号变化，列表立即更新；
- [ ] 浏览量 60s 内落库，重启不丢超过 60s；
- [ ] 编辑器粘贴图片自动上传并可访问；
- [ ] 后台按组失效生效，缓存统计可读。

### M6 打磨与质量（tag: m6）

**交付**：空状态/加载态/错误提示、图片懒加载、首屏优化、Nginx 缓存、无障碍、兼容性、2G 内存实测（`docker stats` 记录）。

**验收**：
- [ ] 移动端首页 LCP ≤ 2.5s；
- [ ] 全站无控制台报错；
- [ ] Lighthouse Performance ≥ 85；
- [ ] 全服务稳定运行 24h，峰值内存 ≤ 1.8G。

### M7 部署上线（tag: v1.0.0）

**交付**：生产 compose、Dockerfile 优化（多阶段、非 root、`-Xmx` 限制）、TLS、备份脚本、运维手册。

**验收**：
- [ ] HTTPS 可访问并且 HTTP 301；
- [ ] 重启服务器全服务自恢复；
- [ ] 备份可产出并校验恢复；
- [ ] 全链路走查通过（含搜索降级演练）。

### 后续（M8+）

AI 功能按 5.3 backlog 分批实现。

---

## 12. 编码规范与协作约定

### 12.1 后端

- 分层 `controller → service → mapper`；DTO 与 Entity 分离。
- Service 采用「接口 + 实现类」：**实现类中调用另一个 Service 时直接注入实现类 `XxxServiceImpl`（如 `AuthServiceImpl` 注入 `TokenServiceImpl`），不要注入接口**；接口仅由 Controller、过滤器、RPC 等外部调用方注入。
- 统一 `Result<T>`；`BizException(code,message)` + 全局异常处理；Jakarta Validation 参数校验。
- MyBatis-Plus：`@TableLogic`、`MetaObjectHandler`、分页插件。
- 缓存：业务不直接注入 `RedisTemplate`，一律走 `CacheService`；Key 必须带 group 版本号与 TTL。
- 搜索：业务只发 `ArticleChangedEvent`，不直接调 Meili；`SearchService` 负责降级。
- 事务：多表写用 `@Transactional`；缓存失效与索引同步用 `AFTER_COMMIT`；AI 禁止在事务内。
- 日志：Slf4j；密码/token/AI key 不落日志；限流与降级必须打日志（便于排查）。

### 12.2 前端

- TS 严格模式，禁 `any`；请求统一 `useApiFetch`；后台状态用 composable/Pinia（仅 auth 全局）。
- 组件 PascalCase；错误提示统一 `ElMessage`；主题色走 CSS 变量。

### 12.3 Git

- `main` 可部署；功能用 `feature/xxx`；Conventional Commits；里程碑 tag。

---

## 13. 风险与备选方案

| 风险 | 影响 | 应对 |
|---|---|---|
| 2C2G 内存不足，OOM | 容器被 kill | 各服务声明内存上限；`Xmx384m`；构建不在服务器执行；`docker stats` 实测（M6 验收） |
| 服务器加 swap 拖慢 | 磁盘抖动 | 只允许小 swap（1G）作兜底；优先调低 `MEILI_MAX_INDEXING_MEMORY` |
| Redis 未持久化（appendonly no） | 重启丢计数/缓存 | 可接受：缓存自动重建，计数最多丢 60s |
| Meilisearch 不可用 | 搜索不可用 | 自动降级 MySQL FULLTEXT，页面不报错，响应标记 degraded |
| 缓存与 DB 不一致 | 展示旧数据 | 事务后组失效 + TTL 兜底 + 后台手动失效 |
| 索引与 DB 不一致 | 搜索结果异常 | 后台单条重建 + 全量重建入口 |
| Spring AI 1.x API 变动 | 预留代码需小调 | BOM 锁版本，升级同步改文档 |
| MinIO 公开 bucket 滥用 | 流量/存储 | UUID 键不可枚举、禁 List、上传鉴权，可选 Referer 防盗链 |
| Nuxt SSR 与后端启动顺序 | 首页 502 | healthcheck + depends_on + 前端错误兜底页 |
| 单管理员遗忘密码 | 无法登录 | 改密码接口；极端情况改库 BCrypt 值 |

---

## 14. 待定事项

| 事项 | 默认假设 |
|---|---|
| AI 模型提供方 | 未定；OpenAI 兼容协议占位，可切 DeepSeek/通义/Ollama |
| RAG 向量库 | P3 时评估复用 Meilisearch 向量搜索，避免新增组件 |
| 域名与 ICP 备案 | 部署前确定 |
| 服务器实际规格确认 | 用户称 2C2G；M6 实测再校内存上限表 |
| 图床防盗链 | 默认不启用 |
| 镜像构建与发布方式 | 默认本机构建 + 手动上传；可选 GitHub Actions |

---

## 15. 变更记录

| 版本 | 日期 | 变更 |
|---|---|---|
| v1.0 | 2026-12-14 | 初版：确认 D1–D10，输出完整开发文档 |
| v2.0 | 2026-12-15 | 新增 Redis 缓存（D11/D14）与 Meilisearch 搜索（D12/D13）；补充缓存 15 类场景、搜索 15 项能力、降级矩阵、2G 内存预算；拆出 docs/API.md 与 docs/ARCHITECTURE.md；里程碑重排（M4 搜索与评论、M5 缓存与存储） |
| v2.1 | 2026-12-16 | 本地开发 Meilisearch 环境口径统一：镜像固定 v1.53.3、容器名 `meilisearch`、仅绑定 127.0.0.1:7700、数据目录 `E:\docker\meilisearch\data`、master key 与 `application.yml` 默认值一致 |
