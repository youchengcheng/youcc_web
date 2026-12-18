# YouCC 个人博客 · 接口文档

> 基准文档：[DEVELOPMENT.md](DEVELOPMENT.md)。本文档描述全部 HTTP 接口，前后端联调以此为准。
> 版本 v2.1 · 更新于 2026-12-17（时间格式统一为 UTC `yyyy-MM-dd HH:mm:ss`）

---

## 目录

1. [通用约定](#1-通用约定)
2. [错误码](#2-错误码)
3. [公共数据结构](#3-公共数据结构)
4. [认证接口（/api/admin/auth）](#4-认证接口apiadminauth)
5. [文章接口](#5-文章接口)
6. [搜索接口](#6-搜索接口)
7. [分类 / 标签 / 归档](#7-分类--标签--归档)
8. [评论接口](#8-评论接口)
9. [友链 / 设置 / 健康检查](#9-友链--设置--健康检查)
10. [管理端：文章](#10-管理端文章)
11. [管理端：分类 / 标签 / 友链](#11-管理端分类--标签--友链)
12. [管理端：评论 / 附件](#12-管理端评论--附件)
13. [管理端：统计 / 设置](#13-管理端统计--设置)
14. [管理端：搜索索引 / 缓存](#14-管理端搜索索引--缓存)
15. [管理端：AI（预留）](#15-管理端ai预留)
16. [变更记录](#16-变更记录)

---

## 1. 通用约定

### 1.1 基础路径

| 前缀 | 说明 |
|---|---|
| `/api` | 公开接口，匿名可访问 |
| `/api/admin` | 管理接口，需 `Authorization: Bearer <token>` |

### 1.2 统一响应

```json
{
  "code": 0,
  "message": "ok",
  "data": {}
}
```

- `code = 0` 表示成功；非 0 时 HTTP 状态码与错误语义一致。
- 分页数据：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "records": [],
    "total": 128,
    "page": 1,
    "size": 10
  }
}
```

### 1.3 通用约定

| 项 | 约定 |
|---|---|
| 字段命名 | camelCase |
| 时间 | UTC `yyyy-MM-dd HH:mm:ss`，如 `2026-12-15 10:30:00` |
| ID | 数字（JSON number） |
| 请求体 | `application/json; charset=utf-8`（上传除外） |
| 分页参数 | `page` 从 1 开始；`size` 默认 10，最大 100 |
| 缓存响应头 | `X-Cache: HIT \| MISS`（公开读接口） |
| 搜索响应头 | `X-Search-Engine: meili \| mysql-degraded` |
| 请求 ID | 响应头 `X-Request-Id`（排障用） |

### 1.4 限流

超限返回 HTTP 429：

```json
{ "code": 42901, "message": "请求过于频繁，请稍后再试", "data": null }
```

响应头附 `Retry-After: 60`（秒）。

---

## 2. 错误码

| code | HTTP | 场景 |
|---|---|---|
| 0 | 200 | 成功 |
| 40001 | 400 | 参数校验失败（data 含 `fields`） |
| 40101 | 401 | 未登录 / token 无效或过期 |
| 40301 | 403 | 无权限 |
| 40401 | 404 | 资源不存在 |
| 40901 | 409 | 冲突（slug 已存在、分类被引用等） |
| 42901 | 429 | 请求过于频繁 |
| 50001 | 500 | 服务器内部错误 |
| 50301 | 503 | AI 功能未启用 |
| 50302 | 503 | 搜索引擎不可用且降级失败 |
| 50303 | 503 | 认证服务暂不可用（Redis 不可用） |

**参数校验失败示例**

```json
{
  "code": 40001,
  "message": "参数校验失败",
  "data": {
    "fields": {
      "title": "标题不能为空",
      "nickname": "昵称长度需在 1-50 之间"
    }
  }
}
```

---

## 3. 公共数据结构

### 3.1 ArticleCard（列表卡片）

```json
{
  "id": 12,
  "title": "Spring Boot 中使用 Redis 做缓存",
  "slug": "spring-boot-redis-cache",
  "summary": "缓存一致性与失效策略的实践总结…",
  "cover": "/media/2026/12/a1b2c3.webp",
  "category": { "id": 2, "name": "Java", "slug": "java" },
  "tags": [ { "id": 5, "name": "Redis", "slug": "redis" } ],
  "views": 128,
  "readingTime": 8,
  "isTop": false,
  "isFeatured": true,
  "publishedAt": "2026-12-10 08:00:00"
}
```

### 3.2 ArticleDetail（详情）

在 ArticleCard 基础上增加：

```json
{
  "contentHtml": "<h2 id=\"...\">…</h2>",
  "allowComment": true,
  "prev": { "slug": "prev-post", "title": "上一篇" },
  "next": null,
  "related": [ { "slug": "x", "title": "推荐阅读 1" } ]
}
```

> 详情接口**不返回** `contentMd`（仅管理端返回）。

### 3.3 Comment

```json
{
  "id": 100,
  "parentId": 0,
  "nickname": "小明",
  "website": "https://example.com",
  "content": "写得很好，学到了！",
  "createdAt": "2026-12-15 02:11:00",
  "replies": []
}
```

> 永不返回 `email`、`ip`、`userAgent`。

### 3.4 TagStat / CategoryStat

```json
{ "id": 5, "name": "Redis", "slug": "redis", "articleCount": 12 }
```

---

## 4. 认证接口（/api/admin/auth）

### 4.1 登录

`POST /api/admin/auth/login` · 匿名

**请求**

```json
{ "username": "admin", "password": "your-password" }
```

**成功**

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "token": "K7xP9mQ2vR8sT4wY6zA1bC3dE5fG7hJ9kL0mN",
    "expiresAt": "2026-12-22 02:11:00",
    "user": { "id": 1, "username": "admin", "nickname": "YouCC", "avatar": null }
  }
}
```

> 令牌为不透明随机串（非 JWT），服务端副本存于 Redis，有效期 7 天且**滑动续期**
> （剩余不足 3 天时自动续满）。登出、修改密码会立即吊销对应令牌。

**失败**

| code | 场景 |
|---|---|
| 40101 | 用户名或密码错误 |
| 42901 | 触发登录限流（单 IP 5 次/分钟）或连续失败 10 次锁定 15 分钟，响应头 `Retry-After` 为剩余秒数 |
| 40001 | 参数校验失败（如用户名/密码为空） |

### 4.2 当前用户

`GET /api/admin/auth/me` · 需认证

```json
{ "code": 0, "message": "ok", "data": { "id": 1, "username": "admin", "nickname": "YouCC", "avatar": null } }
```

### 4.3 登出

`POST /api/admin/auth/logout` · 需认证

服务端立即删除 Redis 中的当前令牌（真正失效），返回 `{ "code": 0, "message": "ok", "data": null }`。

### 4.4 修改密码

`PUT /api/admin/auth/password` · 需认证

```json
{ "oldPassword": "old", "newPassword": "new-password-8+" }
```

成功后**吊销该用户全部令牌**（所有设备需重新登录）。旧密码错误返回 `40001`。

---

## 5. 文章接口

### 5.1 文章列表

`GET /api/articles`

| 参数 | 类型 | 默认 | 说明 |
|---|---|---|---|
| page | int | 1 | 页码 |
| size | int | 10 | 每页条数（≤50） |
| categoryId | long | — | 按分类筛选 |
| tagId | long | — | 按标签筛选 |
| sort | string | latest | `latest` \| `hot` |

**响应** `data` 为 ArticleCard 分页。响应头 `X-Cache: HIT|MISS`。

### 5.2 文章详情

`GET /api/articles/{slug}`

**成功** `data` 为 ArticleDetail。

**失败** `40401` 文章不存在或未发布。

### 5.3 相关文章

`GET /api/articles/{slug}/related?limit=5`

优先走 Meilisearch 相似检索；降级时取同标签文章按浏览量排序。

```json
{
  "code": 0,
  "message": "ok",
  "data": [
    { "slug": "redis-basics", "title": "Redis 入门", "cover": null, "publishedAt": "2026-11-02 03:00:00" }
  ]
}
```

### 5.4 浏览上报

`POST /api/articles/{id}/view` · 可匿名

- 服务端：`INCR blog:view:incr:{id}`、`INCR blog:stat:pv:{date}`、`SADD blog:stat:uv:{date} {ipHash}`。
- 同 IP 每文章 5 次/分钟限流；超限静默丢弃仍返回成功。

```json
{ "code": 0, "message": "ok", "data": null }
```

---

## 6. 搜索接口

> 由 Meilisearch 提供；不可用时自动降级 MySQL FULLTEXT。响应头 `X-Search-Engine` 标识实际引擎。

### 6.1 搜索

`GET /api/search`

| 参数 | 类型 | 默认 | 说明 |
|---|---|---|---|
| keyword | string | 必填 | 检索词，1–64 字符 |
| page | int | 1 | |
| size | int | 10 | |
| category | string | — | 分类 slug |
| tag | string | — | 标签 slug |
| year | int | — | 按发布年份筛选 |
| sort | string | relevance | `relevance` \| `latest` \| `hot` |

**成功**

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "records": [
      {
        "id": 12,
        "title": "Spring Boot 中使用 Redis 做缓存",
        "slug": "spring-boot-redis-cache",
        "summary": "缓存一致性与失效策略…",
        "snippet": "…使用 <mark>Redis</mark> 做缓存时…",
        "category": { "id": 2, "name": "Java", "slug": "java" },
        "tags": [{ "id": 5, "name": "Redis", "slug": "redis" }],
        "publishedAt": "2026-12-10 08:00:00",
        "views": 128
      }
    ],
    "total": 3,
    "page": 1,
    "size": 10,
    "degraded": false,
    "tookMs": 12
  }
}
```

- `snippet` 为**已转义 HTML**，仅含 `<mark>` 标签，前端可直接 `v-html`。
- `degraded=true` 表示走了 MySQL 降级；此时 `tookMs` 仍返回。

**失败**：`keyword` 为空返回 `40001`；限流返回 `42901`。

### 6.2 搜索联想

`GET /api/search/suggest?q=spr`

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "titles": [
      { "slug": "spring-boot-redis-cache", "title": "Spring Boot 中使用 Redis 做缓存" }
    ],
    "tags": [ { "slug": "spring", "name": "Spring" } ]
  }
}
```

- 最多 5 个标题 + 3 个标签；结果缓存 5 分钟（C-13）；`q` 长度 <2 时返回空数组。

### 6.3 热门搜索

`GET /api/search/hot?days=7&limit=10`

```json
{
  "code": 0,
  "message": "ok",
  "data": [
    { "keyword": "redis", "count": 42 },
    { "keyword": "缓存一致性", "count": 31 }
  ]
}
```

数据源：Redis ZSET `blog:search:hot:{yyyyMMdd}`，跨天求和（最多 8 天）。

---

## 7. 分类 / 标签 / 归档

### 7.1 分类列表

`GET /api/categories/list`

```json
{
  "code": 0,
  "message": "ok",
  "data": [
    { "id": 2, "name": "Java", "slug": "java", "description": "Java 相关", "articleCount": 12 }
  ]
}
```

按 `sort` 升序，仅统计已发布文章。响应头 `X-Cache`。

### 7.2 标签列表

`GET /api/tags/list`

```json
{
  "code": 0,
  "message": "ok",
  "data": [ { "id": 5, "name": "Redis", "slug": "redis", "articleCount": 12 } ]
}
```

按已发布文章数降序（相同按 `id` 升序），仅统计已发布文章。

### 7.3 归档

`GET /api/archives`

```json
{
  "code": 0,
  "message": "ok",
  "data": [
    {
      "year": 2026,
      "months": [
        {
          "month": 12,
          "articles": [
            { "id": 12, "title": "…", "slug": "…", "publishedAt": "2026-12-10 08:00:00" }
          ]
        }
      ]
    }
  ]
}
```

### 7.4 sitemap 数据

`GET /api/sitemap-data`

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "articles": [ { "slug": "x", "updatedAt": "2026-12-10 08:00:00" } ],
    "categories": [ "java" ],
    "tags": [ "redis" ]
  }
}
```

---

## 8. 评论接口

### 8.1 评论列表

`GET /api/comments?articleId=12&page=1&size=10`

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "records": [
      {
        "id": 100,
        "parentId": 0,
        "nickname": "小明",
        "website": "https://example.com",
        "content": "写得很好！",
        "createdAt": "2026-12-15 02:11:00",
        "replies": [
          { "id": 101, "parentId": 100, "nickname": "YouCC", "website": null, "content": "谢谢！", "createdAt": "2026-12-15 03:00:00", "replies": [] }
        ]
      }
    ],
    "total": 23,
    "page": 1,
    "size": 10
  }
}
```

- 仅返回 `status=1`；顶级评论分页，每条带其全部回复；第一页缓存 10 分钟（C-08）。

### 8.2 发表评论

`POST /api/comments`

```json
{
  "articleId": 12,
  "parentId": 0,
  "nickname": "小明",
  "email": "ming@example.com",
  "website": "https://example.com",
  "content": "写得很好！",
  "honeypot": ""
}
```

| 字段 | 规则 |
|---|---|
| nickname | 1–50 字符，必填 |
| email | 合法邮箱，必填，不展示 |
| website | 可空；须 `http(s)://` |
| content | 1–1000 字符，连续 URL ≤2 |
| honeypot | 必须为空字符串；非空则**静默丢弃并返回成功** |

**成功** `201`，`data` 为新评论 Comment（`replies: []`）。同时使 C-08 失效。

**失败**：`40001` 校验失败；`42901` 限流（60s/条、1h/5 条）；文章不存在或关闭评论 `40401`。

---

## 9. 友链 / 设置 / 健康检查

### 9.1 友链

`GET /api/friend-links`

```json
{
  "code": 0,
  "message": "ok",
  "data": [
    { "id": 1, "name": "示例站", "url": "https://example.com", "avatar": "/media/…", "description": "一个博客" }
  ]
}
```

仅 `visible=1`，按 `sort` 升序。

### 9.2 公开设置

`GET /api/settings/public`

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "siteTitle": "YouCC Blog",
    "siteSubtitle": "记录与分享",
    "siteDescription": "个人技术博客",
    "siteKeywords": "Java,Spring,Nuxt",
    "announcement": "欢迎来访",
    "aboutContentHtml": "<p>…</p>",
    "footerCopyright": "© 2026 YouCC",
    "icpNumber": "京ICP备00000000号",
    "socialLinks": [ { "name": "GitHub", "url": "https://github.com/x", "icon": "github" } ],
    "owner": { "nickname": "YouCC", "avatar": "/media/…", "bio": "后端工程师" }
  }
}
```

### 9.3 健康检查

`GET /api/health`

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "status": "UP",
    "components": {
      "db": "UP",
      "redis": "UP",
      "search": "UP",
      "storage": "UP"
    },
    "searchDegraded": false
  }
}
```

- 任一依赖 DOWN 时整体 `status=DEGRADED`（HTTP 仍 200）；DB DOWN 为 `DOWN` 且 HTTP 503。

---

## 10. 管理端：文章

> 以下均需 Bearer token。

### 10.1 管理列表

`GET /api/admin/articles?page=1&size=10&status=&keyword=`

`status`：`0` 草稿 / `1` 发布 / 空 全部。返回 ArticleCard，附加 `status`、`deleted`。

### 10.2 编辑详情

`GET /api/admin/articles/{id}`

在 ArticleDetail 基础上增加：

```json
{
  "contentMd": "# 标题\n…",
  "status": 1,
  "tagIds": [5, 8],
  "categoryId": 2,
  "slug": "spring-boot-redis-cache",
  "cover": "/media/…",
  "allowComment": true,
  "isTop": false,
  "isFeatured": true,
  "createdAt": "2026-12-01 00:00:00",
  "updatedAt": "2026-12-10 08:00:00"
}
```

### 10.3 新建

`POST /api/admin/articles`

```json
{
  "title": "标题",
  "slug": "",
  "summary": null,
  "contentMd": "# 内容",
  "cover": null,
  "categoryId": 2,
  "tagIds": [5],
  "allowComment": true,
  "isTop": false,
  "isFeatured": false,
  "status": 0
}
```

- `slug` 为空自动生成；返回完整 DTO（含 `id`）。
- 服务端执行渲染管线（8.1）。`status=1` 时补 `publishedAt` 并触发索引同步。

### 10.4 更新

`PUT /api/admin/articles/{id}` — 请求体同上，全量覆盖。断言：`40401` 不存在。

### 10.5 草稿自动保存

`PUT /api/admin/articles/{id}/draft`

轻量保存，**只处理** `{ title, contentMd, summary, cover, categoryId, tagIds }`，跳过严格 slug 校验、不渲染 HTML、不触发索引。

```json
{ "savedAt": "2026-12-15 04:00:00" }
```

### 10.6 发布 / 撤回

| 方法 | 路径 | 说明 |
|---|---|---|
| PUT | `/api/admin/articles/{id}/publish` | 转为发布；`publishedAt` 为空时写当前时间；同步索引 |
| PUT | `/api/admin/articles/{id}/unpublish` | 转为草稿；删除索引文档 |

### 10.7 置顶

`PUT /api/admin/articles/{id}/top`

```json
{ "isTop": true }
```

### 10.8 删除

`DELETE /api/admin/articles/{id}` — 逻辑删除；删除索引文档；清相关缓存组。

### 10.9 slug 可用性

`GET /api/admin/articles/slug-available?slug=my-post&suggest=1`

```json
{ "code": 0, "message": "ok", "data": { "available": false, "suggested": "my-post-2" } }
```

`suggest=1` 时返回建议值。

---

## 11. 管理端：分类 / 标签 / 友链

### 11.1 分类

| 方法 | 路径 | 请求体 | 说明 |
|---|---|---|---|
| GET | `/api/admin/categories/list` | — | 全量（含文章数） |
| POST | `/api/admin/categories/create` | `{ "name","slug","description","sort" }` | 新建 |
| PUT | `/api/admin/categories/{id}/update` | 同上 | 更新；改名触发受影响文章索引更新 |
| DELETE | `/api/admin/categories/{id}/delete` | — | 被引用时 `40901` |

### 11.2 标签

| 方法 | 路径 | 请求体 |
|---|---|---|
| GET | `/api/admin/tags/list` | — |
| POST | `/api/admin/tags/create` | `{ "name","slug" }` |
| PUT | `/api/admin/tags/{id}/update` | 同上 |
| DELETE | `/api/admin/tags/{id}/delete` | —（自动清理 `article_tag` 并更新索引） |

### 11.3 友链

| 方法 | 路径 | 请求体 |
|---|---|---|
| GET | `/api/admin/friend-links` | — |
| POST | `/api/admin/friend-links` | `{ "name","url","avatar","description","sort","visible" }` |
| PUT | `/api/admin/friend-links/{id}` | 同上 |
| DELETE | `/api/admin/friend-links/{id}` | — |

写操作后失效 C-06。

---

## 12. 管理端：评论 / 附件

### 12.1 评论列表

`GET /api/admin/comments?page=1&size=10&articleId=&status=`

返回全部状态评论（含隐藏），按创建时间倒序。

### 12.2 隐藏 / 恢复

`PUT /api/admin/comments/{id}/status`

```json
{ "status": 0 }
```

`status`：`0` 隐藏 / `1` 正常。失效 C-08。

### 12.3 删除评论

`DELETE /api/admin/comments/{id}` — 删除该评论及其子回复；失效 C-08。

### 12.4 上传图片

`POST /api/admin/attachments` · `multipart/form-data` · 字段 `file`

- 限制：≤5MB；`image/jpeg|png|webp|gif`；扩展名白名单；限流 20 次/分钟。
- 对象键 `yyyy/MM/{uuid}.{ext}`。

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "id": 88,
    "url": "/media/2026/12/7f3a1c.webp",
    "objectKey": "2026/12/7f3a1c.webp",
    "originalName": "screenshot.webp",
    "size": 184320
  }
}
```

### 12.5 图库

`GET /api/admin/attachments?page=1&size=20` — 按上传时间倒序。

### 12.6 删除图片

`DELETE /api/admin/attachments/{id}` — 先删 MinIO 对象，再删记录；对象删除失败返回 `50001` 且不删记录。

---

## 13. 管理端：统计 / 设置

### 13.1 数据概览

`GET /api/admin/stats/overview?days=30`

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "totals": { "articles": 42, "comments": 231, "views": 18234 },
    "trend": [
      { "date": "2026-12-14", "pv": 312, "uv": 128 }
    ],
    "hotArticles": [
      { "id": 12, "title": "…", "slug": "…", "views": 1280 }
    ],
    "cache": { "hitRate": 0.92, "keys": 1820 },
    "search": { "enabled": true, "documents": 42, "degraded": false }
  }
}
```

### 13.2 读取设置

`GET /api/admin/settings` — 返回全部 `config_key` 的键值对象（含未公开项）。

### 13.3 保存设置

`PUT /api/admin/settings`

```json
{
  "siteTitle": "YouCC Blog",
  "announcement": "新文章已发布",
  "searchSynonyms": { "springboot": ["spring boot"], "js": ["javascript"] }
}
```

- 服务端校验已知键；保存后失效 C-05/C-07，并把同义词增量推送到 Meilisearch。
- 返回 `{ "code": 0, "message": "ok", "data": { "updated": 3 } }`。

---

## 14. 管理端：搜索索引 / 缓存

### 14.1 索引状态

`GET /api/admin/search/index/status`

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "enabled": true,
    "healthy": true,
    "index": "articles",
    "documents": 42,
    "publishedArticles": 42,
    "lastRebuildAt": "2026-12-14 22:00:00",
    "degraded": false
  }
}
```

### 14.2 全量重建

`POST /api/admin/search/index/rebuild`

```json
{ "code": 0, "message": "ok", "data": { "taskId": "rebuild-1765756800", "startedAt": "2026-12-15 04:10:00" } }
```

- 异步执行；Redis 锁 `blog:lock:search:rebuild` 防并发；已在进行时返回 `40901`。
- 进度通过 14.5 查询。

### 14.3 重建单篇

`PUT /api/admin/search/index/articles/{slug}` — 从 MySQL 读取并覆盖该文档。

### 14.4 删除单篇索引

`DELETE /api/admin/search/index/articles/{slug}`

### 14.5 重建进度

`GET /api/admin/search/index/rebuild/status`

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "running": true,
    "processed": 1500,
    "total": 42,
    "startedAt": "2026-12-15 04:10:00",
    "finishedAt": null,
    "error": null
  }
}
```

### 14.6 缓存统计

`GET /api/admin/cache/stats`

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "usedMemoryHuman": "18.24M",
    "keys": 1820,
    "hitRate": 0.92,
    "groups": {
      "home": { "version": 12, "keys": 4 },
      "article": { "version": 340, "keys": 850 },
      "category": { "version": 5, "keys": 1 },
      "tag": { "version": 7, "keys": 1 },
      "archive": { "version": 9, "keys": 1 },
      "setting": { "version": 3, "keys": 2 },
      "friend": { "version": 2, "keys": 1 },
      "comment": { "version": 88, "keys": 120 },
      "suggest": { "version": 21, "keys": 45 }
    }
  }
}
```

### 14.7 按组失效

`DELETE /api/admin/cache/groups/{group}`

`group` 取值：`home|article|category|tag|archive|setting|friend|comment|suggest|all`。

```json
{ "code": 0, "message": "ok", "data": { "group": "home", "newVersion": 13 } }
```

---

## 15. 管理端：AI（预留）

> `blog.ai.enabled=false` 时全部返回 `50301`。

| 方法 | 路径 | 请求 | 响应 |
|---|---|---|---|
| POST | `/api/admin/ai/summarize` | `{ "contentMd": "…" }` | `{ "summary": "…" }` |
| POST | `/api/admin/ai/suggest-tags` | `{ "contentMd": "…" }` | `{ "tags": ["Redis","缓存"] }` |
| GET | `/api/admin/ai/status` | — | `{ "enabled": false, "provider": null, "model": null }` |
| GET | `/api/admin/ai/logs?page=&size=` | — | 分页 `ai_call_log` |

**未启用示例**

```json
{ "code": 50301, "message": "AI 功能未启用", "data": null }
```

---

## 16. 变更记录

| 版本 | 日期 | 变更 |
|---|---|---|
| v1.0 | 2026-12-14 | 初版接口设计（随 DEVELOPMENT.md v1.0） |
| v2.0 | 2026-12-15 | 新增搜索接口（搜索/联想/热搜）、索引管理、缓存统计与按组失效；公开读接口增加 `X-Cache`；搜索响应增加 `snippet`/`degraded`；设置接口增加 `searchSynonyms` |
| v2.1 | 2026-12-17 | 时间格式统一为 UTC `yyyy-MM-dd HH:mm:ss`；登录响应 `expiresAt` 同为该格式 |
