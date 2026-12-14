# YouCC 个人博客 · 开发文档

> 本文档是项目**唯一开发基准**。后续所有代码、配置、部署与迭代均以本文档为准；实现与文档冲突时，先改文档再改代码。

| 项目 | 内容 |
|---|---|
| 项目名 | youcc_web（YouCC 个人博客） |
| 仓库位置 | `D:\word_ycc\java\youcc_web` |
| 文档版本 | v1.0 |
| 创建日期 | 2026-12-14 |
| 状态 | 已确认，可据此开发 |

---

## 目录

1. [项目概述](#1-项目概述)
2. [已确认决策记录](#2-已确认决策记录)
3. [技术栈与版本](#3-技术栈与版本)
4. [总体架构](#4-总体架构)
5. [功能需求](#5-功能需求)
6. [数据库设计](#6-数据库设计)
7. [API 设计](#7-api-设计)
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

- **前台**：面向访客的内容展示站，SSR 渲染，包含文章、分类、标签、归档、搜索、评论、友链、关于、RSS，支持深色模式与移动端。
- **后台**：单人管理员使用的管理面板，包含文章 Markdown 编辑（草稿自动保存）、分类标签管理、评论管理、图片管理、数据统计、站点设置。
- **AI 预留**：从架构层面预留 Spring AI 接入能力，默认关闭、不影响主流程，后续按需启用写作辅助、垃圾评论识别、语义问答等能力。

### 1.2 定位

个人单作者博客，访问量级为中小规模（日 PV 数千以内），**不引入** Elasticsearch、Redis、消息队列等额外基础设施；一切以「零额外运维组件」为原则。

### 1.3 非目标（本期不做）

- 多用户 / 读者注册登录
- 评论审核流（评论免审核直出，仅保留隐藏/删除能力）
- 多主题切换（仅浅色/深色）
- 全文搜索集群化、向量检索上线（RAG 仅预留接口）
- 多租户、国际化

---

## 2. 已确认决策记录

| # | 决策点 | 结论 | 备注 |
|---|---|---|---|
| D1 | 功能范围 | **完整版**：文章/分类标签/Markdown/登录/评论/搜索/归档/友链/关于/图片/统计/RSS/草稿自动保存/深色模式/SEO | 见第 5 章 |
| D2 | 前端形态 | **Nuxt 3 SSR** | 公开页 SSR；`/admin/**` 降级 SPA |
| D3 | 数据库/ORM | **MySQL 8 + MyBatis-Plus** | 不引入 ES，搜索用 FULLTEXT ngram |
| D4 | 部署 | **Docker Compose**，部署到**已有的云服务器** | nginx / youcc-vue / youcc-weblog / mysql / minio |
| D5 | 图片存储 | **MinIO** | bucket 公开只读，经 Nginx 同域代理 `/media/` |
| D6 | 评论策略 | **免审核直接展示** | IP 限流 + 蜜罐防刷，后台可隐藏/删除 |
| D7 | 认证方式 | JWT（**Bearer Header**），后台 SPA 存储 token | 避开 Cookie CSRF 问题；见 4.3 |
| D8 | 文章 URL | `/post/{slug}` | slug 拼音/手填，见 8.1 |
| D9 | AI 接入 | **预留**：Spring AI BOM + 开关 + 接口隔离，默认关闭 | 见第 9 章；提供方未绑定 |
| D10 | AI 预留粒度 | **纯预留骨架**（阶段 1 建好依赖/开关/接口/空实现，不实现具体 AI 功能） | 功能按第 5.3 章 backlog 分批启用 |

---

## 3. 技术栈与版本

| 层 | 技术 | 版本 | 说明 |
|---|---|---|---|
| 语言 | Java | 17 | LTS |
| 后端框架 | Spring Boot | 3.5.x | Web / Validation / Security / Actuator |
| ORM | MyBatis-Plus | 3.5.x | 分页插件、逻辑删除、自动填充 |
| 数据库 | MySQL | 8.4 LTS | InnoDB + ngram 全文索引 |
| 认证 | Spring Security + jjwt | jjwt 0.12.x | HS256，Bearer Token |
| Markdown | flexmark-java | 0.64.x | 后端渲染 + 扩展（表格/TOC/任务列表） |
| XSS 清洗 | OWASP Java HTML Sanitizer | 20240325+ | store 层清洗 |
| AI（预留） | Spring AI | 1.x（BOM 管理） | OpenAI 兼容 starter；默认关闭 |
| 后端构建 | Maven | 3.9+ | Spring Boot Parent |
| 前端框架 | Nuxt 3 + Vue 3 | Nuxt 3.x（稳定版） | TypeScript 严格模式 |
| UI（前台） | Tailwind CSS | 4.x（不兼容则回落 3.4） | 自定义主题 |
| UI（后台） | Element Plus | 2.x | 经 `@element-plus/nuxt` 接入 |
| 编辑器 | md-editor-v3 | 4.x | `ClientOnly` 包裹 |
| SEO | @nuxtjs/seo | 3.x | sitemap / robots / og |
| 深色模式 | @nuxtjs/color-mode | 3.x | class 策略 |
| 代码高亮 | highlight.js | 11.x | 前端 hydration 后高亮，CSS 主题随深浅色切换 |
| 图表 | ECharts | 5.x | 仅后台按需异步加载 |
| 对象存储 | MinIO | 最新稳定版 | S3 兼容，Java SDK |
| 运行时 | Node.js | 22 LTS | Nuxt 构建与运行 |
| 反向代理 | Nginx | 1.27+ | TLS、路由分流 |
| 容器编排 | Docker Compose | v2 | 5 个服务 |

> 版本升级原则：小版本跟随最新稳定版；大版本升级需评估并更新本文档。

---

## 4. 总体架构

### 4.1 部署拓扑

```
                     ┌─────────────────────────────────────┐
 浏览器 ──HTTPS──▶   │  Nginx :443 (TLS / certbot)         │
                     └──┬──────────────┬───────────────────┘
                        │ /            │ /api/            │ /media/
                        ▼              ▼                  ▼
             ┌──────────────────┐ ┌─────────────────┐ ┌────────────────┐
             │ youcc-vue        │ │ youcc-weblog    │ │ minio :9000    │
             │ Nuxt 3 SSR :3000 │ │ Spring Boot     │ │ bucket:youcc-  │
             │ 前台 + /admin SPA │ │ :8080 REST API  │ │ web (公开只读) │
             └──────────────────┘ └────────┬────────┘ └────────────────┘
                                           ▼
                                    ┌──────────────┐
                                    │ MySQL :3306  │
                                    └──────────────┘
```

- 所有服务位于同一 Docker 内网，仅 Nginx 暴露 80/443。
- 同域部署：`/`、`/api`、`/media` 同域名 → 无 CORS、无第三方 Cookie 问题。
- MySQL、MinIO 数据使用命名卷持久化。

### 4.2 Nuxt SSR 请求双通道

| 场景 | 调用方 | API 基础地址 |
|---|---|---|
| 服务端渲染（SSR） | Nitro 服务端 | `http://youcc-weblog:8080`（内网，生产）/ `http://localhost:8080`（开发） |
| 客户端导航 / 交互 | 浏览器 | `/api`（相对路径，经 Nginx） |

- 用 `runtimeConfig` 区分：`apiBaseServer`（server-only）与 `public.apiBase = '/api'`。
- 开发环境用 `nitro.devProxy` 将 `/api` 代理到 `localhost:8080`，**开发与生产均无需配置 CORS**。
- 数据获取统一封装 `useApiFetch`（封装 `useAsyncData` + `$fetch`，自动选择双通道、统一错误处理）。

### 4.3 认证模型

- **仅有后台需要认证**。公开 API 全部匿名可读。
- 登录接口返回 JWT（有效期 7 天），后台 SPA 将 token 存入 `localStorage`，之后所有 `/api/admin/**` 请求携带 `Authorization: Bearer <token>`。
- 不使用 Cookie 认证 → **天然免疫 CSRF**；token 泄露风险通过「同域 + CSP + 输入输出清洗 + 无第三方脚本」控制，符合个人博客的安全模型。
- 前端路由中间件 `admin`：无 token → 跳登录；有 token → 调 `/api/admin/auth/me` 校验，401 则清除并回登录页。
- 登录接口限流：单 IP 5 次/分钟，连续失败 10 次锁定 15 分钟（Caffeine 内存计数）。
- 管理员账号由后端 `DataInitializer` 首次启动时创建（用户名 `admin`，密码取环境变量 `ADMIN_INIT_PASSWORD`，未设置则随机生成并打印到启动日志）。后台提供修改密码接口。

### 4.4 仓库目录结构

```
youcc_web/
├── docs/
│   └── DEVELOPMENT.md            # 本文档
├── youcc-weblog/                 # Spring Boot 后端
│   ├── pom.xml
│   └── src/main/
│       ├── java/com/youcc/blog/
│       │   ├── BlogApplication.java
│       │   ├── common/           # Result、错误码、全局异常、工具
│       │   ├── config/           # Security、MyBatisPlus、Jackson、MVC、限流
│       │   ├── controller/
│       │   │   ├── publicapi/    # /api 公开接口
│       │   │   └── admin/        # /api/admin 管理接口
│       │   ├── service/          # 业务逻辑（含 storage/ 子包）
│       │   ├── mapper/
│       │   ├── entity/
│       │   ├── dto/              # 入参/出参 DTO
│       │   ├── security/         # JWT 工具、过滤器
│       │   └── ai/               # Spring AI 预留包（见第 9 章）
│       └── resources/
│           ├── application.yml
│           ├── application-dev.yml
│           └── application-prod.yml
├── youcc-vue/                    # Nuxt 3 前端
│   ├── nuxt.config.ts
│   ├── app.vue
│   ├── assets/css/               # Tailwind 入口、主题变量
│   ├── components/               # 通用组件 + admin/ 子目录
│   ├── composables/              # useApiFetch、useSeo、useAdmin
│   ├── layouts/                  # default / admin
│   ├── middleware/               # admin.ts（鉴权守卫）
│   ├── pages/
│   │   ├── index.vue             # 首页
│   │   ├── post/[slug].vue
│   │   ├── category/[slug].vue
│   │   ├── tag/[slug].vue
│   │   ├── archive.vue
│   │   ├── search.vue
│   │   ├── about.vue
│   │   ├── links.vue
│   │   └── admin/                # 后台（ssr:false）
│   ├── server/routes/            # rss.xml.ts 等
│   └── types/                    # 与后端 DTO 对应的 TS 类型
└── deploy/
    ├── docker-compose.yml        # 生产编排（5 服务）
    ├── docker-compose.dev.yml    # 本地依赖（mysql + minio）
    ├── nginx/nginx.conf
    ├── mysql/init.sql            # 建库建表脚本
    └── .env.example              # 全部环境变量样例
```

---

## 5. 功能需求

### 5.1 前台（访客）

| 编号 | 功能 | 说明 |
|---|---|---|
| F-01 | 首页 | 文章列表（分页 + 搜索关键字透传）、置顶文章、侧栏：博主卡片、分类、标签云、最新评论、友链入口 |
| F-02 | 文章详情 | SSR 输出正文 HTML；TOC 目录；代码高亮；上一篇/下一篇；相关文章（同标签）；浏览量上报；评论区（文章可关闭评论） |
| F-03 | 分类页 | 按分类筛选文章列表 + 分页 |
| F-04 | 标签页 | 按标签筛选文章列表 + 分页 |
| F-05 | 归档页 | 按年份→月份分组，一次请求返回全量摘要（个人博客量级无需分页） |
| F-06 | 搜索页 | `/search?keyword=`，MySQL FULLTEXT 检索，返回标题/摘要/命中片段高亮 |
| F-07 | 评论 | 免审核直出；昵称/邮箱/网站/内容；支持一级回复；分页；蜜罐 + 限流防刷 |
| F-08 | 友链页 | 展示后台维护的友链卡片 |
| F-09 | 关于页 | 渲染后台设置中的 Markdown 关于内容 |
| F-10 | SEO | SSR + 每页动态 meta（title/description/keywords/og）、canonical、sitemap.xml、robots.txt、RSS |
| F-11 | 深色模式 | 跟随系统 + 手动切换，持久化；无闪烁（SSR 阶段注入 class） |
| F-12 | 移动端 | 全站响应式；移动端导航抽屉 |
| F-13 | 错误页 | 404 / 500 自定义页面 |

### 5.2 后台（管理员，`/admin/**`，SSR 关闭 = 纯 SPA）

| 编号 | 功能 | 说明 |
|---|---|---|
| A-01 | 登录 / 登出 / 改密码 | Bearer JWT；限流防爆破 |
| A-02 | 数据概览 | 文章数、评论数、总浏览量；近 N 天 PV/UV 趋势图；热门文章 Top10 |
| A-03 | 文章列表 | 草稿/已发布筛选、关键词搜索、分页、置顶/取消置顶、删除（逻辑删除） |
| A-04 | 文章编辑 | Markdown 分屏编辑（md-editor-v3）、实时预览、图片粘贴上传、封面设置、分类/标签选择（标签可即时新建）、摘要（可手填，预留 AI 生成入口）、slugs 手填或自动生成、发布/存草稿、**每 30s 自动保存草稿 + localStorage 兜底** |
| A-05 | 分类管理 | 增删改、排序；删除前校验是否被文章引用 |
| A-06 | 标签管理 | 增删改；删除自动清理关联 |
| A-07 | 评论管理 | 列表（按文章筛选）、隐藏/恢复、删除 |
| A-08 | 图片管理 | 上传（≤5MB，jpg/png/webp/gif）、分页图库、复制 URL、删除（同时删 MinIO 对象） |
| A-09 | 友链管理 | 增删改、排序、显隐 |
| A-10 | 站点设置 | 站点名/副标题/描述/关键词/公告/关于页 Markdown/页脚版权/ICP 备案号/社交链接/博主昵称头像 |
| A-11 | AI 预留入口 | 后台 AI 设置页占位（显示启用状态、模型、调用日志），默认显示「未启用」 |

### 5.3 AI 功能 Backlog（预留，按需启用，本期不实现）

| 优先级 | 功能 | 依赖 |
|---|---|---|
| P1 | 一键生成文章摘要 | ChatModel |
| P1 | 推荐标签 / 分类 | ChatModel |
| P1 | 标题润色 / SEO 描述生成 | ChatModel |
| P2 | 垃圾评论语义识别（增强 IP 限流） | ChatModel |
| P2 | 写作辅助对话（SSE 流式） | ChatModel 流式 |
| P3 | 相似文章推荐 / 博客知识库 RAG 问答 | EmbeddingModel + VectorStore（选型待定） |

---

## 6. 数据库设计

### 6.1 建库

```sql
CREATE DATABASE IF NOT EXISTS youcc_web
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE youcc_web;
```

MySQL 配置要求：`ngram_token_size=2`（默认值即可）；`innodb_ft_min_token_size` 对 ngram 无效，无需调整。

### 6.2 表结构（完整 DDL）

> 实际脚本位于 `deploy/mysql/init.sql`，此处为设计基准。所有时间字段为 `DATETIME`（应用层按 UTC 存储，展示层转本地时区）。`created_at/updated_at` 由 MyBatis-Plus 自动填充，DDL 默认值兜底。

```sql
-- 管理员
CREATE TABLE `user` (
  `id`            BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY COMMENT '主键 ID',
  `username`      VARCHAR(50)  NOT NULL COMMENT '登录用户名',
  `password`      VARCHAR(100) NOT NULL COMMENT '登录密码，BCrypt 哈希',
  `nickname`      VARCHAR(50)  NOT NULL COMMENT '昵称，前台展示名',
  `avatar`        VARCHAR(500) NULL COMMENT '头像地址',
  `email`         VARCHAR(100) NULL COMMENT '邮箱',
  `last_login_at` DATETIME NULL COMMENT '最后登录时间',
  `created_at`    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at`    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  UNIQUE KEY `uk_username` (`username`) -- 用户名唯一
) ENGINE=InnoDB COMMENT='管理员';

-- 分类
CREATE TABLE `category` (
  `id`          BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY COMMENT '主键 ID',
  `name`        VARCHAR(50)  NOT NULL COMMENT '分类名称',
  `slug`        VARCHAR(100) NOT NULL COMMENT '分类别名，URL 唯一标识',
  `description` VARCHAR(255) NULL COMMENT '分类描述',
  `sort`        INT NOT NULL DEFAULT 0 COMMENT '排序值，越小越靠前',
  `created_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  UNIQUE KEY `uk_slug` (`slug`) -- 别名唯一
) ENGINE=InnoDB COMMENT='分类';

-- 标签
CREATE TABLE `tag` (
  `id`         BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY COMMENT '主键 ID',
  `name`       VARCHAR(50)  NOT NULL COMMENT '标签名称',
  `slug`       VARCHAR(100) NOT NULL COMMENT '标签别名，URL 唯一标识',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  UNIQUE KEY `uk_name` (`name`), -- 标签名唯一
  UNIQUE KEY `uk_slug` (`slug`)  -- 别名唯一
) ENGINE=InnoDB COMMENT='标签';

-- 文章
CREATE TABLE `article` (
  `id`           BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY COMMENT '主键 ID',
  `title`        VARCHAR(200) NOT NULL COMMENT '文章标题',
  `slug`         VARCHAR(200) NOT NULL COMMENT '文章别名，URL 唯一标识',
  `summary`      VARCHAR(500) NULL COMMENT '摘要，为空时前台回退截取正文',
  `content_md`   MEDIUMTEXT NOT NULL COMMENT 'Markdown 源码',
  `content_html` MEDIUMTEXT NOT NULL COMMENT '后端渲染并清洗后的 HTML',
  `content_plain` MEDIUMTEXT NOT NULL COMMENT '去标记纯文本，供全文检索/片段',
  `cover`        VARCHAR(500) NULL COMMENT '封面，形如 /media/2026/12/xxx.webp',
  `category_id`  BIGINT UNSIGNED NULL COMMENT '所属分类 ID，可空',
  `status`       TINYINT NOT NULL DEFAULT 0 COMMENT '0=草稿 1=已发布',
  `is_top`       TINYINT NOT NULL DEFAULT 0 COMMENT '是否置顶 0=否 1=是',
  `is_featured`  TINYINT NOT NULL DEFAULT 0 COMMENT '首页推荐 0=否 1=是',
  `allow_comment` TINYINT NOT NULL DEFAULT 1 COMMENT '是否允许评论 0=否 1=是',
  `views`        BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '浏览量',
  `reading_time` SMALLINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '预估阅读分钟数',
  `published_at` DATETIME NULL COMMENT '发布时间，草稿为空',
  `deleted`      TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除 0=正常 1=已删除',
  `created_at`   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at`   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  UNIQUE KEY `uk_slug` (`slug`), -- 别名唯一
  KEY `idx_status_pub` (`status`, `published_at`), -- 已发布文章按时间倒序列表
  KEY `idx_category` (`category_id`), -- 按分类筛选文章
  FULLTEXT KEY `ft_search` (`title`, `summary`, `content_plain`) WITH PARSER ngram -- 中文全文检索
) ENGINE=InnoDB COMMENT='文章';

-- 文章-标签关联
CREATE TABLE `article_tag` (
  `article_id` BIGINT UNSIGNED NOT NULL COMMENT '文章 ID',
  `tag_id`     BIGINT UNSIGNED NOT NULL COMMENT '标签 ID',
  PRIMARY KEY (`article_id`, `tag_id`), -- 联合主键，避免重复关联
  KEY `idx_tag` (`tag_id`) -- 按标签反查文章
) ENGINE=InnoDB COMMENT='文章标签关联';

-- 评论
CREATE TABLE `comment` (
  `id`         BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY COMMENT '主键 ID',
  `article_id` BIGINT UNSIGNED NOT NULL COMMENT '所属文章 ID',
  `parent_id`  BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '父评论 ID，0=顶级评论',
  `nickname`   VARCHAR(50)  NOT NULL COMMENT '评论人昵称',
  `email`      VARCHAR(100) NOT NULL COMMENT '评论人邮箱，不对外展示',
  `website`    VARCHAR(200) NULL COMMENT '评论人网站地址',
  `content`    VARCHAR(2000) NOT NULL COMMENT '评论内容',
  `status`     TINYINT NOT NULL DEFAULT 1 COMMENT '0=已隐藏 1=正常',
  `ip`         VARCHAR(64) NULL COMMENT '评论人 IP',
  `user_agent` VARCHAR(255) NULL COMMENT '评论人浏览器 UA',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  KEY `idx_article` (`article_id`, `status`, `created_at`), -- 文章下按状态+时间查评论
  KEY `idx_parent` (`parent_id`) -- 查某条评论的回复
) ENGINE=InnoDB COMMENT='评论';

-- 友链
CREATE TABLE `friend_link` (
  `id`          BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY COMMENT '主键 ID',
  `name`        VARCHAR(50)  NOT NULL COMMENT '站点名称',
  `url`         VARCHAR(255) NOT NULL COMMENT '站点地址',
  `avatar`      VARCHAR(500) NULL COMMENT '站点头像/图标',
  `description` VARCHAR(255) NULL COMMENT '站点描述',
  `sort`        INT NOT NULL DEFAULT 0 COMMENT '排序值，越小越靠前',
  `visible`     TINYINT NOT NULL DEFAULT 1 COMMENT '是否展示 0=隐藏 1=显示',
  `created_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'
) ENGINE=InnoDB COMMENT='友链';

-- 附件（MinIO 对象）
CREATE TABLE `attachment` (
  `id`            BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY COMMENT '主键 ID',
  `object_key`    VARCHAR(500) NOT NULL COMMENT 'MinIO 对象键，如 2026/12/uuid.webp',
  `original_name` VARCHAR(255) NOT NULL COMMENT '上传时的原始文件名',
  `size`          BIGINT UNSIGNED NOT NULL COMMENT '文件大小，单位字节',
  `mime_type`     VARCHAR(100) NOT NULL COMMENT 'MIME 类型，如 image/webp',
  `created_at`    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  UNIQUE KEY `uk_object_key` (`object_key`) -- 对象键唯一，防止重复入库
) ENGINE=InnoDB COMMENT='图片附件';

-- 站点设置（key-value）
CREATE TABLE `setting` (
  `id`           BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY COMMENT '主键 ID',
  `config_key`   VARCHAR(100) NOT NULL COMMENT '配置键名',
  `config_value` TEXT NULL COMMENT '配置值，可存 JSON 字符串',
  `updated_at`   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  UNIQUE KEY `uk_key` (`config_key`) -- 配置键唯一
) ENGINE=InnoDB COMMENT='站点设置';

-- 每日访问汇总（PV）
CREATE TABLE `visit_daily` (
  `stat_date` DATE NOT NULL PRIMARY KEY COMMENT '统计日期',
  `pv`        BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '当日页面浏览量'
) ENGINE=InnoDB COMMENT='每日 PV';

-- 每日独立访客（IP 哈希去重，UV = COUNT）
CREATE TABLE `visit_uv` (
  `stat_date`  DATE NOT NULL COMMENT '统计日期',
  `ip_hash`    CHAR(64) NOT NULL COMMENT '访问者 IP 哈希 SHA-256(IP+salt)',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '首次访问时间',
  PRIMARY KEY (`stat_date`, `ip_hash`) -- 日期+IP 哈希联合主键，实现当日去重
) ENGINE=InnoDB COMMENT='每日 UV 去重';

-- AI 调用日志（预留，启用 AI 后写入）
CREATE TABLE `ai_call_log` (
  `id`                BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY COMMENT '主键 ID',
  `scene`             VARCHAR(50)  NOT NULL COMMENT '调用场景 summarize/suggestTags/...',
  `provider`          VARCHAR(50)  NULL COMMENT '模型提供方，如 openai/deepseek',
  `model`             VARCHAR(100) NULL COMMENT '模型名称',
  `prompt_tokens`     INT NULL COMMENT '输入 token 数',
  `completion_tokens` INT NULL COMMENT '输出 token 数',
  `latency_ms`        INT NULL COMMENT '调用耗时，单位毫秒',
  `status`            TINYINT NOT NULL DEFAULT 1 COMMENT '1=成功 0=失败',
  `error_msg`         VARCHAR(500) NULL COMMENT '失败原因',
  `created_at`        DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  KEY `idx_created` (`created_at`) -- 按时间检索日志
) ENGINE=InnoDB COMMENT='AI 调用日志';
```

### 6.3 设置键（`setting.config_key` 约定）

| config_key | 说明 |
|---|---|
| `site_title` / `site_subtitle` | 站点名 / 副标题 |
| `site_description` / `site_keywords` | 默认 SEO 描述 / 关键词 |
| `announcement` | 首页公告（可空） |
| `about_content` | 关于页 Markdown |
| `footer_copyright` | 页脚版权 |
| `icp_number` | ICP 备案号 |
| `social_links` | JSON 数组 `[{name,url,icon}]` |
| `owner` | JSON：博主昵称、头像、简介 |

初始值由后端 `DataInitializer` 在首次启动时写入默认值（与管理员账号初始化同一机制）。

### 6.4 数据一致性约定

- 文章删除为**逻辑删除**（`deleted=1`），前台/列表/搜索全部过滤；不物理删除。
- 分类/标签删除前校验引用；文章-标签关联用显式重新写入（删除旧关联→插入新关联）保证一致。
- 评论删除为物理删除（连同子回复）；隐藏为 `status=0`。
- 附件删除：先删对象（MinIO 失败则中止），再删记录。
- 所有写操作在 `@Transactional` 内完成（涉及多表时）。

---

## 7. API 设计

### 7.1 通用约定

**Base path**：公开接口 `/api`，管理接口 `/api/admin`，认证接口 `/api/admin/auth`。

**统一响应体**：

```json
{ "code": 0, "message": "ok", "data": { } }
```

- `code=0` 成功；失败时 `code` 为业务错误码，HTTP 状态码同步语义（400/401/403/404/429/500）。
- 分页响应 `data`：`{ "records": [], "total": 0, "page": 1, "size": 10 }`。
- JSON 字段 **camelCase**；时间 **ISO-8601**（如 `2026-12-14T10:30:00Z`）。
- ID 使用数字；所有接口默认返回 JSON。

**错误码表**：

| code | HTTP | 含义 |
|---|---|---|
| 0 | 200 | 成功 |
| 40001 | 400 | 参数校验失败 |
| 40101 | 401 | 未登录 / token 无效或过期 |
| 40301 | 403 | 无权限 |
| 40401 | 404 | 资源不存在 |
| 40901 | 409 | 冲突（如 slug 已存在、分类被引用） |
| 42901 | 429 | 请求过于频繁 |
| 50001 | 500 | 服务器内部错误 |
| 50301 | 503 | AI 功能未启用 |

**管理接口**：全部需 `Authorization: Bearer <token>`。

### 7.2 公开接口（`/api`，匿名）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/articles` | 文章分页列表；参数 `page,size,categoryId,tagId,keyword,sort(latest\|hot)`；仅返回已发布、未删除 |
| GET | `/articles/{slug}` | 文章详情（含标签列表、上一篇/下一篇 id+slug+title） |
| GET | `/articles/{slug}/related?limit=5` | 相关文章（同标签优先，按浏览量） |
| POST | `/articles/{id}/view` | 浏览量 +1（服务端按 IP 限频 5 次/分钟/篇；同时累计 PV/UV） |
| GET | `/categories` | 分类列表（含每分类已发布文章数） |
| GET | `/tags` | 标签列表（含使用次数） |
| GET | `/archives` | 归档：`[{year, month, articles:[{id,title,slug,publishedAt}]}]`，倒序 |
| GET | `/search?keyword=&page=&size=` | 全文检索；返回文章摘要卡片 + `snippet`（纯文本命中片段，前后各约 80 字符，命中词用 `<mark>` 包裹后前端渲染，后端已转义） |
| GET | `/comments?articleId=&page=&size=` | 文章评论分页（含嵌套回复，仅正常状态，email 不返回） |
| POST | `/comments` | 发表评论；入参 `{articleId,parentId,nickname,email,website,content,honeypot}` |
| GET | `/friend-links` | 可见友链列表 |
| GET | `/settings/public` | 公开设置子集：站点信息、公告、关于内容、备案号、社交链接、博主信息 |
| GET | `/health` | 健康检查（Actuator 简化出口） |

### 7.3 管理接口（`/api/admin`，需 Bearer）

**认证**

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/auth/login` | `{username, password}` → `{token, expiresAt, user}`；限流 |
| POST | `/auth/logout` | 无状态，前端清除 token 即可；接口仅记录审计日志（可选 204） |
| GET | `/auth/me` | 当前用户信息（用于路由守卫校验） |
| PUT | `/auth/password` | `{oldPassword, newPassword}` |

**文章**

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/articles?page=&size=&status=&keyword=` | 管理列表（含草稿） |
| GET | `/articles/{id}` | 编辑详情（含 contentMd、标签 id 列表） |
| POST | `/articles` | 新建（默认草稿） |
| PUT | `/articles/{id}` | 更新（完整保存） |
| PUT | `/articles/{id}/draft` | 草稿自动保存（轻量，忽略 slug 校验等严格字段） |
| PUT | `/articles/{id}/publish` | 发布；`published_at` 为空时写入当前时间 |
| PUT | `/articles/{id}/unpublish` | 转为草稿 |
| PUT | `/articles/{id}/top` | `{isTop}` 切置顶 |
| DELETE | `/articles/{id}` | 逻辑删除 |
| GET | `/articles/slug-available?slug=` | slug 可用性校验；`?suggest=1` 时附带建议值 |

**分类 / 标签 / 友链**

| 方法 | 路径 | 说明 |
|---|---|---|
| GET/POST/PUT/DELETE | `/categories`、`/categories/{id}` | CRUD；删除校验引用（409） |
| GET/POST/PUT/DELETE | `/tags`、`/tags/{id}` | CRUD |
| GET/POST/PUT/DELETE | `/friend-links`、`/friend-links/{id}` | CRUD |

**评论**

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/comments?page=&size=&articleId=&status=` | 管理列表 |
| PUT | `/comments/{id}/status` | `{status: 0\|1}` 隐藏 / 恢复 |
| DELETE | `/comments/{id}` | 删除（含子回复） |

**附件与统计**

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/attachments` | multipart 上传（≤5MB，校验 MIME 与扩展名），返回 `{id,url,originalName,size}` |
| GET | `/attachments?page=&size=` | 图库分页 |
| DELETE | `/attachments/{id}` | 删记录 + 删 MinIO 对象 |
| GET | `/stats/overview?days=30` | `{totals:{articles,comments,views}, trend:[{date,pv,uv}], hotArticles:[{id,title,views}]}` |
| GET/PUT | `/settings` | 读取/批量更新设置（JSON 对象） |

**AI（预留，未启用时返回 50301）**

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/ai/summarize` | `{contentMd}` → 摘要 |
| POST | `/ai/suggest-tags` | `{contentMd}` → 标签候选 |
| GET | `/ai/logs?page=&size=` | 调用日志 |
| GET | `/ai/status` | `{enabled, provider, model}` |

### 7.4 关键接口细节

**登录响应**

```json
{
  "code": 0, "message": "ok",
  "data": {
    "token": "eyJhbGciOiJIUzI1NiJ9...",
    "expiresAt": "2026-12-21T10:30:00Z",
    "user": { "id": 1, "username": "admin", "nickname": "YouCC", "avatar": null }
  }
}
```

**评论提交**：校验昵称 1–50 字符、邮箱格式、内容 1–1000 字符；`honeypot` 字段必须为空（前端隐藏域，被填充则**静默丢弃并返回成功**，防爬虫识别）；单 IP 60 秒 1 条、每小时 5 条。

**上传约束**：允许 `image/jpeg,png,webp,gif`；扩展名白名单；服务端重命名（UUID）；对象键 `yyyy/MM/{uuid}.{ext}`；返回 URL `/media/{objectKey}`。

**文章保存管线**（服务端）：内容校验 → slug 生成/校验 → flexmark 渲染 HTML → HTML 清洗 → 提取纯文本 → 计算阅读时长 → 更新标签关联 → 写库（发布时补 `published_at`）。

---

## 8. 核心设计

### 8.1 Markdown 管线与 slug

**渲染（保存时，后端）**

1. flexmark 解析 `content_md`，启用：Tables、Autolink、TaskList、Strikethrough、AnchorLink（生成标题 id，供 TOC 锚点）。
2. 输出 HTML 经 OWASP Java HTML Sanitizer 清洗：允许常用标签与 `class`（代码高亮用）；`<script>`、事件属性、内联 `javascript:` 一律移除；`<img src>` 仅允许 `/media/` 或 `https://`。
3. 同时提取 `content_plain`（去所有标签、合并空白），用于全文检索与摘要回退。
4. 阅读时长：`ceil((中文字符数 / 400) + (英文单词数 / 200))`，最小 1 分钟。
5. 摘要为空时：取 `content_plain` 前 120 字。

**前端展示**：`v-html` 渲染 `content_html`（已清洗，可直接信任）；hydration 后用 highlight.js 高亮 `<pre><code>`；TOC 由前端从渲染后的标题节点提取（h2/h3）。

**slug 规则**

- 后台可手填（`[a-z0-9-]{1,200}`）；不填时由标题经 pinyin4j 转拼音、空格转 `-`；
- 纯符号/空结果时回退 `post-{yyyyMMdd}-{6位随机}`；
- 冲突时自动追加 `-2`、`-3`…；发布后 slug 仍可改（旧 URL 不做重定向，个人博客可接受）。

### 8.2 图片存储（MinIO）

- bucket：`youcc-web`；策略：**公开只读 GetObject，禁止 ListBucket**（对象键含 UUID，不可枚举）。
- 上传：后端（MinIO Java SDK）→ 返回对象键；数据库 `attachment` 存对象键；返回给前端的 URL 为 `/media/{objectKey}`。
- 访问：Nginx `location /media/ { proxy_pass http://minio:9000/youcc-web/; }`，缓存头 `Cache-Control: public, max-age=31536000, immutable`。
- MinIO 控制台端口**不对外暴露**；仅内网。
- 抽象 `StorageService` 接口（`upload/delete/url`），实现为 `MinioStorageService`——未来切换云 OSS 只增实现。
- 图床安全：Nginx 对 `/media/` 可加 Referer 防盗链（可选启用）。

### 8.3 搜索

- 索引：`FULLTEXT(title, summary, content_plain) WITH PARSER ngram`。
- 查询：`MATCH(title, summary, content_plain) AGAINST (? IN NATURAL LANGUAGE MODE)`，按相关度 + 发布时间排序；空格分隔多词按 AND 语义处理（多词时构造 `+词1 +词2`）。
- 范围：仅 `status=1 AND deleted=0`，只返回文章卡片字段（不返回正文）。
- 片段：服务端在 `content_plain` 中定位首个命中词，截取 ±80 字符，转义 HTML 后用 `<mark>` 包裹命中词，作为 `snippet` 返回。
- 不做：Elasticsearch、分词插件。数据量增大（>10 万篇）再评估。

### 8.4 评论与防刷

- 免审核直出，`status` 仅用于管理员隐藏/恢复。
- 防刷三层：
  1. **蜜罐**：前端表单含隐藏字段 `honeypot`（视觉隐藏、无 label、`tabindex=-1`），有值即静默丢弃；
  2. **限流**：单 IP 60s/条、5 条/小时（Caffeine 内存限流，重启即清，可接受）；
  3. **内容校验**：长度限制、连续 URL 数 ≤ 2、空内容拒绝。
- 嵌套回复仅一级（对顶级评论回复）；渲染时按「顶级 + 其回复」分组。
- 展示：昵称（必填）、网站（可选，有则昵称加链接并 `rel="nofollow noopener"`）、时间（相对时间）；邮箱永不展示。
- 前端提交后即时 local 插入显示，无需刷新。

### 8.5 访问统计

- 每次文章浏览上报：`article.views + 1`；当日 `visit_daily.pv + 1`（UPSERT）；`visit_uv` 插入 `(today, sha256(ip+salt))`，重复忽略。
- UV = 当日 `visit_uv` 行数；IP 仅存哈希，不落明文。
- 后台趋势图按天查询 `visit_daily` + `COUNT(visit_uv)`；热门文章按 `views` Top10。
- 不引入 Redis；所有统计为 MySQL 单表操作。

### 8.6 SEO

- 全部公开页 SSR；每页 `useSeoMeta`：`title`、`description`、`og:*`、`twitter:*`、canonical。
- 文章页 `description` = 摘要；`og:type=article` + `publishedTime`。
- `sitemap.xml`：@nuxtjs/seo 动态源，从 `/api/sitemap-data`（新增公开接口，返回已发布文章 slug + 更新时间 + 分类/标签页）生成。
- `robots.txt`：允许全站，声明 sitemap 地址。
- RSS：Nuxt server route `/rss.xml` 手写生成（最近 20 篇，含全文或摘要——采用摘要 + 链接）。
- 结构化数据：文章页注入 `BlogPosting` JSON-LD。

### 8.7 深色模式

- `@nuxtjs/color-mode`，class 策略 + `prefers-color-scheme`；SSR 时通过插件在 `<html>` 注入 class，避免闪烁。
- Tailwind 配置 `darkMode: 'class'`；主题色以 CSS 变量定义（`--color-bg/--color-text/--color-primary`），两套变量。
- 代码高亮主题同步切换（CSS import 两个主题，按 `.dark` 生效）。

### 8.8 草稿自动保存

- 编辑器变更后 30 秒防抖调用 `PUT /api/admin/articles/{id}/draft`（仅已有 id 的文章；新建文章首次手动保存后开始）。
- 同时每 10 秒写 `localStorage["draft:{id}"]`（含内容 + 时间戳）。
- 进入编辑器时若 localStorage 草稿比服务端新 → 顶部提示「检测到本地未保存内容，恢复 / 丢弃」。
- 保存成功清除 localStorage 草稿；页面离开时如有未保存变更弹出浏览器确认。

---

## 9. Spring AI 预留设计

### 9.1 目标

默认关闭、零配置可启动；启用时只增实现，不改核心业务代码。

### 9.2 依赖与开关

- `pom.xml` 使用 `spring-ai-bom`（1.x）统一版本，引入 **OpenAI 兼容 starter**（`spring-ai-starter-model-openai`）——通过 `base-url + api-key + model` 即可切换 DeepSeek / 通义千问（DashScope 兼容模式）/ 智谱 / OpenAI；本地调试可另加 Ollama starter（dev profile 可选依赖）。
- 配置：

```yaml
blog:
  ai:
    enabled: false            # 总开关，默认关闭
spring:
  ai:
    openai:
      base-url: ${AI_BASE_URL:https://api.openai.com}
      api-key: ${AI_API_KEY:}
      chat:
        options:
          model: ${AI_MODEL:gpt-4o-mini}
          temperature: 0.7
```

- 所有 AI Bean 标注 `@ConditionalOnProperty(prefix="blog.ai", name="enabled", havingValue="true")`；关闭时注入 `NoopBlogAiService`，接口返回 `BizException(50301)`。**未填任何 AI 变量时应用正常启动。**

### 9.3 代码结构

```
com.youcc.blog.ai
├── config/
│   ├── AiProperties.java        # enabled、超时、场景参数
│   └── AiConfig.java            # ChatClient 构建、条件装配
├── service/
│   ├── BlogAiService.java       # 业务接口（核心模块只依赖此接口）
│   │   ├── summarize(String contentMd)
│   │   ├── suggestTags(String contentMd)
│   │   ├── polishTitle(String title)
│   │   ├── generateSeoDesc(String contentMd)
│   │   ├── moderateComment(String content)   // 返回是否垃圾及原因
│   │   └── ragAnswer(String question)        // 预留，未实现前抛 50301
│   ├── impl/DefaultBlogAiService.java        # ChatClient 实现
│   └── impl/NoopBlogAiService.java           # 关闭时空实现
├── task/AiTaskService.java      # @Async 包装 + ai_call_log 落库（tokens/耗时）
└── controller/admin/AiController.java  # 7.3 中 AI 接口
```

### 9.4 既定的接入约束（启用功能时遵守）

- **异步**：AI 调用一律走 `@Async` 或 SSE 流式，禁止在事务内同步调用；
- **日志**：每次调用写 `ai_call_log`（场景、模型、tokens、耗时、状态）；
- **降级**：AI 调用失败不影响主流程（如摘要生成失败仅提示，不阻断保存）；
- **配额**：管理接口按「每分钟调用次数」限流（AiProperties 配置），防止误用超支；
- **提示词**：集中放在 `resources/prompts/*.txt`，便于调整；
- **RAG（P3）**：届时选型向量库（候选：PostgreSQL+pgvector 单独实例 / Qdrant / Redis Stack），在本文档增补设计后再实现。

---

## 10. 部署

### 10.1 服务编排（`deploy/docker-compose.yml`）

| 服务 | 镜像/构建 | 端口 | 说明 |
|---|---|---|---|
| nginx | `nginx:1.27-alpine` | 80/443 | 唯一对外入口；TLS；路由分流；`/media` 反代 MinIO |
| youcc-vue | 构建 `youcc-vue/Dockerfile`（Node 22，多阶段） | 内网 3000 | Nuxt SSR |
| youcc-weblog | 构建 `youcc-weblog/Dockerfile`（Maven 构建 + JRE 17） | 内网 8080 | Spring Boot |
| mysql | `mysql:8.4` | 内网 3306 | 命名卷 `mysql-data`；首次启动执行 `init.sql` |
| minio | `minio/minio` | 内网 9000 | 命名卷 `minio-data`；初始化容器用 `mc` 建 bucket 并设 `public-read` 策略（禁 List） |

依赖关系：youcc-weblog → mysql（healthcheck 后启动）；nginx → youcc-vue、youcc-weblog、minio。

本地开发用 `deploy/docker-compose.dev.yml` 仅启动 **mysql + minio**；前后端本地运行（`mvn spring-boot:run`、`npm run dev`），Nuxt `devProxy` 转发 `/api`。

本地开发环境已按开发机上既有容器对齐（详见 `deploy/docker-compose.dev.yml` 文件头注释）：MySQL 用宿主 **3307**（root / 123456）、镜像 `mysql:8.0.27`；MinIO 用 **9000（API）/ 9090（控制台）**、账号 `quanxiaoha`、bucket `youcc-web`；数据目录复用 `E:\docker\mysql8` 与 `E:\docker\minio`，启动前需先停掉旧的 `mysql8` / `minio` 容器。后端默认连接参数见 `application.yml`：`DB_HOST=localhost DB_PORT=3307 DB_NAME=youcc_web DB_USER=root DB_PASSWORD=123456`。

### 10.2 Nginx 路由

```nginx
server {
    listen 443 ssl http2;
    server_name blog.example.com;   # 实际域名见 .env / 待定

    client_max_body_size 20m;

    location /api/ {
        proxy_pass http://youcc-weblog:8080;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }

    location /media/ {
        proxy_pass http://minio:9000/youcc-web/;
        expires 365d;
        add_header Cache-Control "public, immutable";
    }

    location / {
        proxy_pass http://youcc-vue:3000;
        proxy_set_header Host $host;
        proxy_set_header X-Forwarded-Proto $scheme;
    }
}
# 80 端口仅做 301 → https
```

TLS：certbot（webroot 模式）签发与自动续期（cron）。

### 10.3 环境变量（`deploy/.env.example`）

```bash
# MySQL
MYSQL_ROOT_PASSWORD=change-me
MYSQL_DATABASE=youcc_web
MYSQL_USER=blog
MYSQL_PASSWORD=change-me

# MinIO
MINIO_ROOT_USER=youcc
MINIO_ROOT_PASSWORD=change-me-strong
MINIO_BUCKET=youcc-web

# 后端
JWT_SECRET=           # openssl rand -base64 48 生成
JWT_EXPIRE_DAYS=7
ADMIN_INIT_PASSWORD=  # 留空则首次启动随机生成并打印日志
SPRING_PROFILES_ACTIVE=prod

# AI（预留，全部留空即可正常启动）
AI_ENABLED=false
AI_API_KEY=
AI_BASE_URL=
AI_MODEL=

# 前端
NUXT_PUBLIC_SITE_URL=https://blog.example.com
```

### 10.4 上线清单

1. 服务器安装 Docker + Compose 插件；
2. 拉取代码，`cp .env.example .env` 并填写；
3. `docker compose up -d --build`；
4. 配置域名 A 记录 → certbot 签证书 → 重载 Nginx；
5. 首次登录后台（初始密码见启动日志或 `.env`），立即修改密码并完善站点设置。

### 10.5 备份

- **MySQL**：每日 cron `mysqldump --single-transaction` 压缩导出，保留 14 天，可同步到异地。
- **MinIO**：`mc mirror` 到备份卷/对象存储，每周一次。
- **配置**：`deploy/.env` 单独安全保存（不入库）。

---

## 11. 开发里程碑

> 每个里程碑结束时对照「验收标准」逐项勾选；通过后打 tag（`m1` … `m7`），再进入下一阶段。

### M1 项目骨架（tag: m1）

**交付**：monorepo 目录结构；Spring Boot 骨架（`/api/health`、Result/错误码/全局异常、MyBatis-Plus 配置、逻辑删除/自动填充、Security 基础放行、JWT 工具）；Nuxt 骨架（Tailwind、layouts、首页占位、devProxy、runtimeConfig 双通道、useApiFetch）；`deploy` 全套（compose dev/prod、init.sql、nginx.conf、.env.example）；Spring AI 预留包与空实现（默认关闭）；DataInitializer（管理员 + 默认设置）。

**验收**：
- [ ] `docker compose -f deploy/docker-compose.dev.yml up -d` 后 MySQL/MinIO 正常；
- [ ] 后端启动成功，`GET /api/health` 返回 `{code:0}`；未配置 AI 变量也能启动；
- [ ] `npm run dev` 首页 SSR 输出 HTML（查看源代码非空）；
- [ ] `/api` 经 devProxy 打通（页面能拿到 health 数据）；
- [ ] init.sql 表结构与本文件第 6 章一致。

### M2 认证与文章内核（tag: m2）

**交付**：登录/登出/me/改密码 + 限流；文章/分类/标签管理 API 与后台页面；Markdown 渲染管线（flexmark + 清洗 + 纯文本 + 阅读时长）；slug 生成与校验；草稿自动保存；后台布局与 Element Plus 接入。

**验收**：
- [ ] 登录后 token 存储、请求自动携带、401 自动回登录页；
- [ ] 文章 CRUD、发布/撤回、置顶完整可用；
- [ ] 富文本（表格/代码块/引用/图片链接）保存后 `content_html` 渲染正确且无 XSS（提交 `<script>` 被清洗）；
- [ ] 自动保存 30s 生效，刷新后 localStorage 兜底提示正常出现。

### M3 前台展示与 SEO（tag: m3）

**交付**：首页、详情、分类、标签、归档、搜索页、友链、关于页；TOC/代码高亮/上一篇下一篇/相关文章；深色模式；404/500 页；基础 SEO meta 与 JSON-LD。

**验收**：
- [ ] 全站 SSR 可被抓取（`curl` 查看源码含正文）；
- [ ] 移动端布局正常（375px 宽）；
- [ ] 深色模式切换无闪烁、持久化；
- [ ] 搜索命中与片段高亮正常。

### M4 评论与搜索完善、RSS（tag: m4）

**交付**：评论发布/列表/回复/展示；蜜罐与限流；后台评论管理；sitemap.xml、robots.txt、RSS；搜索片段打磨。

**验收**：
- [ ] 连续刷评论被限流（429）；填蜜罐内容静默丢弃；
- [ ] 隐藏评论前台不可见；
- [ ] `/rss.xml`、`/sitemap.xml` 输出合法 XML。

### M5 图片、统计与设置（tag: m5）

**交付**：MinIO 上传/图库/删除；编辑器粘贴上传；访问统计（PV/UV、趋势图、热门 Top10）；友链/设置管理；关于页与公告数据驱动。

**验收**：
- [ ] 编辑器内粘贴图片 → 自动上传 → 插入 `/media/...` 链接且可访问；
- [ ] 非图片文件/超 5MB 被拒；
- [ ] 浏览文章后 PV/UV 当日增长，后台趋势图正确；
- [ ] 修改站点设置即时反映到前台。

### M6 打磨与质量（tag: m6）

**交付**：草稿恢复体验完善、空状态/加载态/错误提示、图片懒加载、首屏性能优化、Nginx 缓存策略、无障碍基础项、浏览器兼容检查（Chrome/Edge/Firefox/Safari 移动端）。

**验收**：
- [ ] 首页 LCP（移动端模拟）≤ 2.5s；
- [ ] 全站无原生 `alert`/控制台报错；
- [ ] 核心页面 Lighthouse Performance ≥ 85（模拟移动端，本地网络）。

### M7 部署上线（tag: v1.0.0）

**交付**：生产 compose 完善、Dockerfile 优化（多阶段、非 root）、TLS 签发、备份脚本、部署文档（README 简版 + 运维手册要点）。

**验收**：
- [ ] 域名 HTTPS 可访问，HTTP 自动跳转；
- [ ] 重启服务器后全部服务自恢复（`restart: unless-stopped`）；
- [ ] 备份脚本可正常产出并校验可恢复；
- [ ] 生产环境首页/后台/图片/评论全链路走查通过。

### 后续（M8+，不阻塞 v1.0）

AI 功能按 5.3 章 backlog 分批实现；性能与功能迭代围绕本文档增补章节。

---

## 12. 编码规范与协作约定

### 12.1 后端

- 分层：`controller → service → mapper`；DTO 与 Entity 分离，Entity 不出 Controller。
- 统一返回 `Result<T>`；业务异常统一抛 `BizException(code, message)`，全局异常处理器转换；参数校验用 Jakarta Validation。
- MyBatis-Plus：`@TableLogic`（article.deleted）、`MetaObjectHandler` 自动填充时间、分页插件统一启用。
- 事务：写操作涉及多表时 `@Transactional`；AI 调用禁止在事务内。
- 日志：Slf4j，禁止 `System.out`；敏感信息（密码、token、AI key）不落日志。
- 配置：环境相关一律走环境变量/profile，代码中无硬编码密钥。

### 12.2 前端

- TypeScript 严格模式，禁止 `any`（必要时 `unknown` + 收窄）；
- 数据请求统一走 `useApiFetch`（SSR/客户端双通道），禁止裸 `fetch`；
- 后台状态用 composable/Pinia（仅 auth 需要全局态，其余页面局部状态）；
- 组件命名 PascalCase，页面目录小写；提交结构化错误提示（ElMessage）。
- 样式：Tailwind 工具类为主，主题色走 CSS 变量；禁止魔法色值散落。

### 12.3 Git

- 分支：`main` 可部署；功能开发用 `feature/xxx` 短分支，自测后合入。
- 提交信息：`feat|fix|docs|chore|refactor(scope): 描述`（Conventional Commits）。
- 里程碑打 tag：`m1`…`m7`、`v1.0.0`。

---

## 13. 风险与备选方案

| 风险 | 影响 | 应对 |
|---|---|---|
| Spring AI 1.x API 变动 | 预留代码需小调 | 版本由 BOM 锁定，升级时同步更新本文档第 9 章 |
| MySQL ngram 召回质量一般 | 搜索体验有限 | 数据量小可接受；后续可切换 Meilisearch（单二进制）作为备选 |
| MinIO 公开 bucket 被滥用 | 流量/存储风险 | 对象键 UUID 不可枚举、禁 List、上传需鉴权；必要时启用 Nginx Referer 防盗链 |
| Nuxt SSR 与后端网络/启动顺序 | 首页 502 | compose `depends_on` + healthcheck + 前端错误兜底页 |
| AI 成本 | 误调用超支 | 默认关闭 + 管理端限流 + 调用日志 |
| 单管理员遗忘密码 | 无法登录 | 提供改密码接口；极端情况可直接改库 BCrypt 值（运维手册记录） |

---

## 14. 待定事项

以下项不影响开发启动，按「默认值」推进，确定后更新本文档：

| 事项 | 默认假设 |
|---|---|
| AI 模型服务提供方 | 未定；配置按 OpenAI 兼容协议占位（`AI_BASE_URL/AI_MODEL` 可切 DeepSeek/通义/OpenAI/Ollama） |
| 向量库（RAG） | P3 时选型 |
| 域名与 ICP 备案 | 部署前确定；设置界面已支持备案号展示 |
| 服务器规格/系统 | 已有服务器；部署前确认 2C4G 以上与 443 端口可用 |
| 图床防盗链 | 默认不启用，上线后视情况开启 |

---

## 15. 变更记录

| 版本 | 日期 | 变更 |
|---|---|---|
| v1.0 | 2026-12-14 | 初版：确认 D1–D10 全部决策，输出完整开发文档 |
