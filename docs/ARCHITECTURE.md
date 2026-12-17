# YouCC 个人博客 · 架构文档

> 基准文档：[DEVELOPMENT.md](DEVELOPMENT.md)（决策与需求）· [API.md](API.md)（接口契约）。
> 本文档聚焦**系统如何组成、如何运行、如何在 2 核 2G 服务器上稳定服务**。
> 版本 v1.0 · 2026-12-15

---

## 目录

1. [架构总览](#1-架构总览)
2. [组件职责](#2-组件职责)
3. [2C2G 资源预算](#3-2c2g-资源预算)
4. [缓存架构（Redis）](#4-缓存架构redis)
5. [搜索架构（Meilisearch）](#5-搜索架构meilisearch)
6. [关键链路时序](#6-关键链路时序)
7. [一致性与降级矩阵](#7-一致性与降级矩阵)
8. [可观测性](#8-可观测性)
9. [安全架构](#9-安全架构)
10. [部署与环境](#10-部署与环境)
11. [演进路线](#11-演进路线)
12. [架构决策记录（ADR）](#12-架构决策记录adr)

---

## 1. 架构总览

### 1.1 分层视图

```
┌──────────────────────────────────────────────────────────────────┐
│ 表现层      Nuxt 3 SSR（前台） / Vue 3 SPA（后台 /admin）          │
├──────────────────────────────────────────────────────────────────┤
│ 接入层      Nginx：TLS 终止、静态与动态路由、/media 反代、gzip      │
├──────────────────────────────────────────────────────────────────┤
│ 应用层      Spring Boot 3：REST API、认证、渲染管线、业务编排        │
│             ├─ 缓存层（Redis）  ├─ 搜索层（Meilisearch）           │
│             └─ 存储层（MinIO）                                     │
├──────────────────────────────────────────────────────────────────┤
│ 数据层      MySQL 8（权威数据）                                     │
└──────────────────────────────────────────────────────────────────┘
```

### 1.2 进程与容器视图

| 容器 | 技术 | 对外 | 依赖 |
|---|---|---|---|
| nginx | Nginx | 80/443 | vue / weblog / minio |
| youcc-vue | Node 22 + Nitro | 内网 3000 | weblog |
| youcc-weblog | Spring Boot 3 (JRE 17) | 内网 8080 | mysql / redis / meili / minio |
| mysql | MySQL 8 | 内网 3306 | — |
| redis | Redis 7 | 内网 6379 | — |
| meilisearch | Meilisearch 1.x | 内网 7700 | — |
| minio | MinIO | 内网 9000 | — |

### 1.3 请求路径矩阵

| 路径 | 去向 | 认证 | 缓存 |
|---|---|---|---|
| `/` `/post/*` `/category/*` 等 | youcc-vue（SSR） | 匿名 | Nuxt 内部经 `/api` 命中 Redis |
| `/admin/**` | youcc-vue（SPA 壳） | 客户端令牌（Bearer） | 不缓存 |
| `/api/**` | weblog | 按接口 | 公开读接口 Redis |
| `/media/**` | minio | 匿名只读 | 浏览器/Nginx 强缓存 1 年 |
| `/rss.xml` `/sitemap.xml` | Nitro route | 匿名 | Nginx 短缓存 10 分钟 |

---

## 2. 组件职责

### 2.1 youcc-vue（Nuxt 3）

- 公开页 SSR：在 Nitro 服务端调用 `http://youcc-weblog:8080`，输出完整 HTML。
- 后台 `/admin/**` 走 `routeRules: { ssr: false }`，纯 SPA。
- `useApiFetch` 统一封装：SSR 走内网 baseURL，客户端走 `/api`。
- 不直接访问 MySQL/Redis/Meili，只通过 `/api`。

### 2.2 youcc-weblog（Spring Boot）

按职责划分的子模块：

| 模块 | 职责 |
|---|---|
| `controller/publicapi` | 公开读接口，读缓存后回源 |
| `controller/admin` | 管理写接口，事务 + 事件 |
| `service/cache` | `CacheService`、Key 规范、组版本号、限流 |
| `service/search` | 索引同步、查询、降级、重建 |
| `service/storage` | MinIO 上传/删除/URL |
| `service/article` | 渲染管线、slug、事件发布 |
| `task` | 60s 计数落库、索引健康探测 |
| `security` | 令牌过滤器、认证处理、登录限流 |
| `ai` | Spring AI 预留（条件装配） |

### 2.3 数据组件

| 组件 | 事实上存什么 | 可否丢 |
|---|---|---|
| MySQL | 全部主数据 | **否** |
| MinIO | 图片二进制 | **否**（备份） |
| Redis | 缓存、计数增量、热搜、限流 | 是 |
| Meilisearch | 文章索引 | 是（可重建） |

---

## 3. 2C2G 资源预算

### 3.1 内存上限（compose 声明）

| 服务 | `mem_limit` | JVM/引擎参数 | 说明 |
|---|---|---|---|
| nginx | 64m | — | 静态+反代 |
| youcc-vue | 384m | Vitest 构建后仅 Node 运行时 | `NODE_OPTIONS=--max-old-space-size=256` |
| youcc-weblog | 640m | `-Xmx384m -Xss512k` | 堆外与元空间留余量 |
| mysql | 512m | `innodb_buffer_pool_size=128m` | 小型博客足够 |
| minio | 256m | `GOMEMLIMIT=200MiB` | |
| redis | 160m | `maxmemory 128mb` + `allkeys-lru` | |
| meilisearch | 256m | `MEILI_MAX_INDEXING_MEMORY=128Mb` | |
| **合计** | **≈2.27G（上限）** | 实际预计 **1.3–1.6G** | 系统/Nginx 与突发余量 |

> 上限之和略超 2G 是有意的：各服务不会同时打满，Linux 会按实际使用分配；真正的保护是 `mem_limit` 防止单服务失控拖垮整机。

### 3.2 关键调优决策

1. **构建不在服务器上进行**：Maven/Node 构建峰值远超 2G，本地或 CI 构建镜像后上传/推送。
2. **MySQL 缓冲池调小**（128m 默认 128m 已合适，不要再调大）。
3. **Meilisearch 索引内存上限**控制单次全量重建的峰值；重建分批 500 条。
4. **Redis 不做 RDB/AOF**：纯缓存，重启即空，省内存与磁盘 IO。
5. **1G swap 兜底**（可选）：仅在突发时防 OOM Killer，不依赖 swap 做常态内存。

### 3.3 容量估算（个人博客量级）

| 指标 | 假设 | 结论 |
|---|---|---|
| 文章数 | 500 篇 | Meilisearch 索引约 5–15MB，Redis 文章缓存约 15MB |
| 日 PV | 2000 | 平均 0.02 QPS，峰值 ≤50 QPS |
| 评论 | 1 万条 | 单表足够，无需归档 |
| 图片 | 2GB | MinIO 磁盘卷 |

结论：2C2G 有充足余量，性能瓶颈不会是应用层。

---

## 4. 缓存架构（Redis）

### 4.1 结构图

```
                    ┌───────────────────────────────┐
  GET /api/...  ──▶ │ CacheService                  │
                    │  get(group,key,loader,ttl)    │
                    └──────────┬────────────────────┘
                               │
                ┌──────────────┴───────────────┐
                ▼ 命中                          ▼ 未命中
        ┌──────────────┐              ┌────────────────────┐
        │ Redis GET    │              │ Service → MySQL    │
        │ X-Cache: HIT │              │ 回填 Redis (TTL)   │
        └──────────────┘              │ X-Cache: MISS      │
                                      └────────────────────┘

  写操作: @Transactional 提交 ──▶ AFTER_COMMIT ──▶ INCR blog:version:{group}
                                                 └▶ 异步同步索引
```

### 4.2 Key 规范

```
blog:{domain}:{group}:v{version}:{args...}
```

示例：

```
blog:article:article:v340:spring-boot-redis-cache
blog:home:home:v12:1:10
blog:setting:setting:v3:public
blog:comment:comment:v88:12:p1
```

- `{version}` 来自 `blog:version:{group}`，组失效只需 `INCR` 该 Key，旧 Key 靠 TTL 自然淘汰，**无需 SCAN**。
- 所有 Key 必须带 TTL（最长 60 分钟）。
- Key 中不出现用户输入原文（搜索联想用其哈希 `blog:suggest:{sha1}`）。

### 4.3 缓存项清单

| 组 | Key 前缀 | 缓存内容 | TTL |
|---|---|---|---|
| home | `blog:home:home:v{n}` | 列表页卡片 DTO | 5m |
| article | `blog:article:article:v{n}` | 详情 DTO | 30m |
| category | `blog:category:category:v{n}` | 分类+计数 | 30m |
| tag | `blog:tag:tag:v{n}` | 标签+计数 | 30m |
| archive | `blog:archive:archive:v{n}` | 归档分组 | 30m |
| setting | `blog:setting:setting:v{n}` | 公开设置 | 60m |
| friend | `blog:friend:friend:v{n}` | 友链 | 60m |
| comment | `blog:comment:comment:v{n}` | 评论第一页 | 10m |
| suggest | `blog:suggest:suggest:v{n}` | 联想结果（按 q 哈希） | 5m |

### 4.4 读穿实现要点

```java
// 伪代码
T get(Group g, String key, Class<T> type, long ttl, Supplier<T> loader) {
    String full = fullKey(g, key);                 // 拼当前版本号
    String json = redis.opsForValue().get(full);
    if (json != null) { hitCounter++; return deserialize(json); }
    missCounter++;
    T value = loader.get();                        // 可能为空
    redis.opsForValue().set(full, serialize(value), ttl);
    return value;
}
```

- 空结果也缓存（60s），防穿透。
- 反序列化异常视为未命中并删除 Key（防止脏格式卡死）。

### 4.5 计数器

| 用途 | Key | 数据结构 | 落库 |
|---|---|---|---|
| 文章浏览量 | `blog:view:incr:{articleId}` | STRING INCR | 60s |
| 每日 PV | `blog:stat:pv:{yyyyMMdd}` | STRING INCR | 60s |
| 每日 UV | `blog:stat:uv:{yyyyMMdd}` | SET（ipHash） | 次日 SCARD → `visit_daily` 或保留集合源 |
| 热搜词 | `blog:search:hot:{yyyyMMdd}` | ZSET | 不落库（8 天过期） |
| 缓存命中 | `blog:metric:cache:hit` / `:miss` | STRING INCR | 后台读取估算 |

### 4.6 限流实现

固定窗口（`INCR` + 首次 `EXPIRE`）实现简单且足够；对需要更平滑的场景（登录）用 Lua 脚本滑动窗口：

```lua
-- KEYS[1]=key ARGV[1]=limit ARGV[2]=windowSeconds
local c = redis.call('INCR', KEYS[1])
if c == 1 then redis.call('EXPIRE', KEYS[1], ARGV[2]) end
if c > tonumber(ARGV[1]) then return 0 end
return 1
```

| 场景 | 窗口 | 上限 |
|---|---|---|
| 评论（IP） | 60s / 1h | 1 / 5 |
| 登录（IP） | 60s | 5（另：连续失败 10 次锁 15 分钟） |
| 上传（IP） | 60s | 20 |
| 搜索（IP） | 60s | 30 |
| 浏览上报（IP+文章） | 60s | 5 |

### 4.7 分布式锁（索引重建）

```
SET blog:lock:search:rebuild <token> NX PX 1800000
```

- 获取失败 → 409（重建进行中）。
- 任务定期 `PEXPIRE` 续期；结束 `DEL` 前校验 token（防误删他人锁）。
- 单实例场景下这更多是「防重复点击/多任务」而非跨节点互斥。

### 4.8 缓存失效路径总表

| 写操作 | 失效组 |
|---|---|
| 文章新建/编辑/发布/撤回/删除/置顶 | home、article、archive、category（计数）、tag（计数）、suggest、comment（若删文） |
| 分类增删改 | category、home、article（改名影响展示）、suggest |
| 标签增删改 | tag、home、article、suggest |
| 评论新增/隐藏/删除 | comment |
| 友链增删改 | friend |
| 设置保存 | setting、home（导航/公告） |
| 关于内容保存 | setting + about 页 |

---

## 5. 搜索架构（Meilisearch）

### 5.1 组件图

```
 写路径                         读路径
 ┌──────────────┐              ┌──────────────┐
 │ 文章保存     │              │ GET /api/    │
 │  (事务提交)  │              │   search     │
 └──────┬───────┘              └──────┬───────┘
        │ ArticleChangedEvent         │
        ▼                             ▼
 ┌──────────────┐              ┌──────────────────┐
 │SearchSync    │  SDK         │ SearchService    │
 │Service(@Async)│──────────▶  │ 1. 健康探测(30s)  │
 └──────┬───────┘              │ 2. Meili 查询     │
        │                      │ 3. 失败→MySQL降级 │
        ▼                      └──────────────────┘
 ┌──────────────┐                     │
 │ Meilisearch  │◀────────────────────┘
 └──────────────┘
```

### 5.2 索引定义

| 项 | 值 |
|---|---|
| Index | `articles` |
| Primary key | `slug` |
| searchableAttributes | title, summary, tags, categoryName, content |
| filterableAttributes | categorySlug, tagSlugs, publishedAt, status |
| sortableAttributes | publishedAt, views |
| rankingRules | words, typo, proximity, attribute, sort, exactness, publishedAt:desc |
| pagination.maxTotalHits | 1000 |
| stopWords | 的/了/是/在/我/有/和/就/不/人/都/一/一个/上/也/很/到/说/要/去/你/会/着/没有/看/好/自己/这 |
| synonyms | 来自 `setting.search_synonyms` |

启动时由 `SearchIndexInitializer` 幂等下发（`PATCH /indexes/articles/settings`）。

### 5.3 文档映射

| MySQL | 索引字段 | 备注 |
|---|---|---|
| `article.slug` | id, slug | 主键 |
| `article.title` | title | |
| `article.summary`（为空取 plain 前 120 字） | summary | |
| `article.content_plain` | content | |
| `category.name/slug` | categoryName/categorySlug | join |
| `tag.name[]/slug[]` | tags/tagSlugs | join |
| `article.published_at`（epoch 秒） | publishedAt | 排序/筛选 |
| `article.views` | views | 排序 |
| `article.cover` | cover | |
| `article.reading_time` | readingTime | |

仅 `status=1 AND deleted=0` 的文档进入索引。

### 5.4 同步机制

| 事件 | 动作 | 通道 |
|---|---|---|
| 发布 / 编辑已发布文章 | `POST /indexes/articles/documents`（单条 upsert，`primaryKey=slug`） | `@Async` |
| 撤回 / 删除 | `POST /indexes/articles/documents/delete-batch` | `@Async` |
| 分类/标签改名 | 查受影响 slug 集合，批量 upsert | `@Async` |
| 全量重建 | 分批 500 条 upsert，先清空索引 | 后台触发，异步任务 |
| 单篇重建 | 单条 upsert | 后台按钮 |

- 异步执行器：核心 1、最大 2、队列 200、拒绝策略 DiscardOldest（丢最旧同步任务，后台可手动补）。
- 事件在事务提交后发布（`@TransactionalEventListener(AFTER_COMMIT)`），保证只同步已落库数据。
- 同步失败记 WARN 日志并计数，后台索引状态页显示「最近同步失败数」。

### 5.5 查询与降级

```
search(q, filters):
  if !enabled: → mysqlFallback(q, filters)
  if !healthy (探测缓存 30s): → mysqlFallback(q, filters)
  try:
    resp = POST /indexes/articles/search
    return normalize(resp, degraded=false)
  catch (timeout | 5xx | connect):
    markUnhealthy(30s)
    return mysqlFallback(q, filters)  // degraded=true
```

- 探测：`GET /health`，1s 超时；失败计数达 3 或单次超时即标记不健康，之后 30s 内不再尝试。
- 降级实现：`MATCH(title, summary, content_plain) AGAINST (? IN NATURAL LANGUAGE MODE)`，多词构造 `+w1 +w2`；排序按相关度 + 发布时间。
- 降级结果结构完全一致（`snippet` 在应用层用同样规则生成），前端无感，仅响应头与 `degraded` 字段提示。

### 5.6 性能预估

| 指标 | 估计 |
|---|---|
| 单次搜索延迟 | 5–20ms（500 篇文档） |
| 单条索引写入 | 10–30ms（异步） |
| 全量重建 500 篇 | <10s |
| 内存占用 | 60–100MB |

---

## 6. 关键链路时序

### 6.1 文章详情页（SSR）

```
Browser → Nginx → Nitro(SSR)
                   ├─ GET /api/articles/{slug}
                   │     weblog: Redis GET blog:article:article:v340:{slug}
                   │       命中 → 返回（X-Cache: HIT）
                   │       未命中 → MySQL → 回填 → 返回（MISS）
                   ├─ GET /api/comments?... （评论第一页，同样缓存）
                   └─ GET /api/settings/public （缓存）
                 → 渲染 HTML → 返回浏览器
Browser → 图片 /media/... → Nginx → MinIO（强缓存）
Browser → POST /api/articles/{id}/view（客户端异步，Redis INCR）
```

### 6.2 发布文章

```
PUT /api/admin/articles/{id}/publish
  → @Transactional: 更新 status/published_at
  → AFTER_COMMIT 事件:
       ├─ INCR blog:version:{home|article|archive|category|tag|suggest}
       └─ @Async SearchSync → Meili upsert 1 文档
  → 返回 200
```

### 6.3 站内搜索

```
GET /api/search?keyword=redis
  → RateLimiter(30/min per IP)
  → ZINCRBY blog:search:hot:{date} 1 redis
  → SearchService:
       健康? → Meili search (filters: category/tag/year, sort)
       否则 → MySQL FULLTEXT 降级
  → 组装 records + snippet + degraded
  → 返回（X-Search-Engine: meili | mysql-degraded）
```

### 6.4 全量重建索引

```
POST /api/admin/search/index/rebuild
  → SETNX lock（1800s）
  → 异步任务:
       status=running(total=N)
       清空索引（delete-all-documents）
       for 500 条/批: 查 MySQL(status=1) → Meili upsert → processed+=n
       重建同义词/停用词设置
       status=done, finishedAt=now
  → DEL lock
```

### 6.5 计数落库（每 60s）

```
@Scheduled(fixedDelay=60000)
  for each key in SCAN blog:view:incr:* :
      n = GETDEL key
      UPDATE article SET views = views + n WHERE id = ?
  pv = GETDEL blog:stat:pv:{today}
  INSERT INTO visit_daily(stat_date,pv) VALUES(today,pv)
      ON DUPLICATE KEY UPDATE pv = pv + VALUES(pv)
  uv = SCARD blog:stat:uv:{today}  → 写入/缓存
```

---

## 7. 一致性与降级矩阵

### 7.1 依赖故障行为

| 故障 | 公开页 | 搜索 | 后台 | 处理 |
|---|---|---|---|---|
| Redis 宕 | 正常（回源 MySQL，变慢） | 正常 | 登录限流失效（放行并告警） | 缓存标记不可用 30s，跳过缓存直连 DB |
| Meilisearch 宕 | 正常（搜索走降级） | 降级 MySQL，`degraded=true` | 索引页显示不健康 | 30s 探测冷却 |
| MinIO 宕 | 已缓存图片正常，新图 404 | — | 上传失败提示 | 上传返回 50001 |
| MySQL 宕 | 502/503 | 50302 | 不可用 | health DOWN，Nginx 返回 502 页 |
| 后端宕 | Nginx 502 兜底页 | — | — | `restart: unless-stopped` |
| 前端(Nitro)宕 | Nginx 502 兜底页 | 直连 /api 仍可用 | — | 同上 |

### 7.2 一致性保证

| 场景 | 保证方式 |
|---|---|
| 缓存 vs DB | Cache-Aside + 提交后组版本号失效 + TTL ≤60m |
| 搜索 vs DB | 提交后异步同步 + 失败可单条/全量重建；搜索不作为权威 |
| 计数 vs DB | Redis 增量 + 60s 批量落库；丢 ≤60s 可接受 |
| 图片 vs DB | 先删对象再删记录；上传先对象后记录 |
| 事务内外部调用 | 禁止；全部改为提交后事件 |

### 7.3 数据丢失窗口

| 数据 | 最大丢失窗口 | 恢复 |
|---|---|---|
| 浏览量/PV/UV | 60s | 不可恢复（可接受，统计性数据） |
| 缓存 | 全部丢失 | 自动重建 |
| 搜索索引 | 全部丢失 | 后台重建 |
| 文章/评论/设置 | 0 | — |

---

## 8. 可观测性

### 8.1 健康检查

- `GET /api/health`：DB、Redis、Meili、MinIO 四组件状态 + `searchDegraded`。
- Actuator：`/actuator/health`（含自定义 Indicator）、`/actuator/info`；不对公网暴露（Nginx 不转发）。

### 8.2 指标（Actuator + Micrometer）

| 指标 | 用途 |
|---|---|
| `cache.gets{result=hit/miss}` | 缓存命中率 |
| `search.requests{engine=meili/mysql}` | 搜索引擎分布 |
| `search.latency` | 搜索耗时 |
| `search.sync.failures` | 同步失败数 |
| `ratelimit.rejections{scene=...}` | 限流拒绝数 |
| `http.server.requests` | 默认 HTTP 指标 |
| JVM / 连接池 | 默认 |

后台概览页直接读取这些指标渲染卡片（无需 Prometheus）。

### 8.3 日志规范

- 统一 `traceId`（Nginx 生成 `X-Request-Id`，后端 MDC 透传）。
- 关键事件 INFO：限流拒绝、搜索降级、索引同步失败、缓存组失效。
- 不记录：密码、token、AI key、评论者邮箱/明文 IP。

### 8.4 运维手段

| 需求 | 手段 |
|---|---|
| 看内存 | `docker stats` |
| 看缓存 | 后台缓存页 / `redis-cli INFO memory` |
| 清缓存 | 后台按组失效 / `redis-cli --scan --pattern 'blog:*' | xargs redis-cli del`（慎用） |
| 重建搜索 | 后台一键 / 管理接口 |
| 看慢查询 | MySQL `slow_query_log`（阈值 1s） |

---

## 9. 安全架构

### 9.1 边界

| 边界 | 控制 |
|---|---|
| 公网 → Nginx | 仅 80/443；TLS；`client_max_body_size 20m` |
| Nginx → 应用 | 内网；`X-Forwarded-*` 透传 |
| 应用 → 数据 | Redis/Meili 仅内网，无密码也可（生产仍设密码/密钥） |
| MinIO 控制台 | 不对外暴露 |
| MySQL | 不对外暴露 |

### 9.2 认证与授权

- 单管理员；登录签发的令牌为不透明随机串，服务端副本存 Redis（`blog:auth:token:{token} → userId`），TTL 7 天、滑动续期。
- 所有 `/api/admin/**` 经令牌过滤器校验（查 Redis）；无角色体系（单用户）；登出/改密码可立即吊销。
- 登录限流 + 失败锁定；密码 BCrypt（cost 10）。

### 9.3 输入与输出

- 参数 Jakarta Validation；slug/URL/长度白名单。
- Markdown → HTML 清洗（OWASP）；前端 `v-html` 只用于已清洗内容。
- 搜索 `snippet` 服务端转义，仅保留 `<mark>`。
- 评论内容转义显示；外链 `rel="nofollow noopener"`。
- 上传：MIME + 扩展名 + 大小三重校验，服务端重命名。

### 9.4 其他

- CSP 头（禁止内联脚本除 Nuxt 必要 nonce）；`X-Content-Type-Options: nosniff`；`Referrer-Policy`。
- 密钥全部环境变量注入，不入库不入日志；`.env` 不入 git。
- 依赖定期升级；Meilisearch master key ≥16 字节。

---

## 10. 部署与环境

### 10.1 环境矩阵

| 环境 | 依赖组件 | 前后端 | 说明 |
|---|---|---|---|
| 本地开发 | dev compose（mysql 3307 / minio 9000+9090 / redis 6379 / meili 7700） | 宿主 `mvn spring-boot:run` + `npm run dev` | devProxy 转发 `/api` |
| 生产 | prod compose（7 容器） | 容器 | 仅 Nginx 对外 |

### 10.2 启动顺序

```
mysql(healthy) ┐
redis(healthy) ├─▶ youcc-weblog(healthy) ─▶ youcc-vue ─▶ nginx
meili(healthy) ┘   minio ─────────────────────────────┘
```

### 10.3 可关闭能力

| 开关 | 默认 | 关闭后行为 |
|---|---|---|
| `blog.search.enabled` | true | 搜索走 MySQL FULLTEXT；不建索引；后台索引页提示已禁用 |
| `blog.ai.enabled` | false | AI 接口 50301 |
| `REDIS_ENABLED`（可选） | true | 关闭后直连 DB（仅用于极端排障） |

---

## 11. 演进路线

| 阶段 | 触发条件 | 演进方向 |
|---|---|---|
| 当前 | 2C2G、单作者 | 单机 7 容器 |
| 流量增长 | 日 PV > 1 万 | 前后端分离部署、Nginx 静态化、CDN 图片 |
| 多实例 | 需要高可用 | Redis 共享缓存（已 Redis）、索引同源、无状态后端可水平扩展 |
| 数据增长 | 文章 > 5 千 | 引入分页游标、归档分表（非必需） |
| 搜索增强 | 需要向量/语义 | Meilisearch 向量搜索或独立向量库（P3 RAG） |

> 架构有意保持「无状态应用 + 可丢弃派生数据」，使水平扩展不需要重构。

---

## 12. 架构决策记录（ADR）

### ADR-001 搜索选 Meilisearch 而非 Elasticsearch

- **背景**：2C2G 服务器；ES JVM 堆 ≥1GB，无法承受。
- **决策**：Meilisearch 1.x，内存 60–100MB，内置中文分词。
- **后果**：搜索能力足够个人博客；无插件生态；SDK 接入简单。
- **备选**：MySQL FULLTEXT（能力弱但零组件）、Meilisearch（选中）、ES（否决）。

### ADR-002 引入 Redis 而非进程内缓存

- **背景**：SSR 每页多次查询，需降 DB 压力，并需要限流/计数。
- **决策**：Redis 7，`maxmemory 128mb + allkeys-lru`，不持久化。
- **后果**：多实例可共享；重启丢缓存/计数（可接受）；无二级缓存，避免脏读。
- **备选**：Caffeine（多实例不同步、重启丢且无共享）、Redis（选中）。

### ADR-003 缓存失效用「版本号 + TTL」而非精确删除

- **背景**：分组缓存含大量细粒度 Key，精确删除需 SCAN 或维护索引。
- **决策**：每组一个版本号 Key，写操作 `INCR` 版本；旧 Key 靠 TTL 过期。
- **后果**：失效 O(1)、无 SCAN；旧 Key 短期占内存（LRU 兜底）。
- **备选**：`SCAN + DEL`（慢且阻塞风险）、版本号（选中）。

### ADR-004 搜索同步走事件 + 异步，而非事务内同步调用

- **背景**：Meili 写有延迟且可能失败，不能拖慢文章保存或回滚事务。
- **决策**：业务发 `ArticleChangedEvent`，`AFTER_COMMIT` 后 `@Async` 同步。
- **后果**：搜索有秒级延迟（可接受）；失败可后台补；事务不被外部依赖绑定。

### ADR-005 使用 Meilisearch 官方 Java SDK，而非裸 REST 调用

- **背景**：Meilisearch 的写入是**异步任务模型**——`addDocuments` 只返回 `taskUid`，索引真正完成要轮询任务状态。裸 REST 需自写轮询、超时、状态机与错误映射。
- **决策**：引入 `com.meilisearch.sdk:meilisearch-java`，用 `client.waitForTask(taskUid)` 封装等待；索引设置与搜索结果均有类型化模型。
- **后果**：少写约 200 行样板代码；代价是跟随 SDK 版本升级（版本号集中在 pom 的 `meilisearch.version` 属性）。
- **备选**：Spring `RestClient` 直连（可行但需自写任务轮询，否决）、官方 SDK（选中）。

### ADR-006 Redis/Meili 不持久化、不做备份

- **背景**：二者数据均可从 MySQL 重建。
- **决策**：Redis `appendonly no`；Meili 不需备份，后台提供重建。
- **后果**：重启后短暂冷启动；运维简化；备份只需覆盖 MySQL + MinIO。

---

## 附：文档维护

- 本文件与 [DEVELOPMENT.md](DEVELOPMENT.md)、[API.md](API.md) 同步演进；结构性变更必须同时更新三份文档。
- 新增外部依赖前，先在本文档补充 ADR 与内存预算，再实现。
