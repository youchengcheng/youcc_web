-- YouCC Blog 数据库初始化脚本
-- 设计基准：docs/DEVELOPMENT.md 第 6 章
-- 注意：Docker MySQL 仅在数据卷首次初始化时执行本脚本
-- 说明：字段备注统一用 COMMENT；索引/约束的用途说明用行尾 -- 注释，不影响 DDL 执行

SET NAMES utf8mb4;

CREATE DATABASE IF NOT EXISTS youcc_web
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE youcc_web;

-- 管理员
CREATE TABLE IF NOT EXISTS `user` (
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
CREATE TABLE IF NOT EXISTS `category` (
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
CREATE TABLE IF NOT EXISTS `tag` (
  `id`         BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY COMMENT '主键 ID',
  `name`       VARCHAR(50)  NOT NULL COMMENT '标签名称',
  `slug`       VARCHAR(100) NOT NULL COMMENT '标签别名，URL 唯一标识',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  UNIQUE KEY `uk_name` (`name`), -- 标签名唯一
  UNIQUE KEY `uk_slug` (`slug`)  -- 别名唯一
) ENGINE=InnoDB COMMENT='标签';

-- 文章
CREATE TABLE IF NOT EXISTS `article` (
  `id`            BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY COMMENT '主键 ID',
  `title`         VARCHAR(200) NOT NULL COMMENT '文章标题',
  `slug`          VARCHAR(200) NOT NULL COMMENT '文章别名，URL 唯一标识',
  `summary`       VARCHAR(500) NULL COMMENT '摘要，为空时前台回退截取正文',
  `content_md`    MEDIUMTEXT NOT NULL COMMENT 'Markdown 源码',
  `content_html`  MEDIUMTEXT NOT NULL COMMENT '后端渲染并清洗后的 HTML',
  `content_plain` MEDIUMTEXT NOT NULL COMMENT '去标记纯文本，供全文检索/片段',
  `cover`         VARCHAR(500) NULL COMMENT '封面，形如 /media/2026/12/xxx.webp',
  `category_id`   BIGINT UNSIGNED NULL COMMENT '所属分类 ID，可空',
  `status`        TINYINT NOT NULL DEFAULT 0 COMMENT '0=草稿 1=已发布',
  `is_top`        TINYINT NOT NULL DEFAULT 0 COMMENT '是否置顶 0=否 1=是',
  `is_featured`   TINYINT NOT NULL DEFAULT 0 COMMENT '首页推荐 0=否 1=是',
  `allow_comment` TINYINT NOT NULL DEFAULT 1 COMMENT '是否允许评论 0=否 1=是',
  `views`         BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '浏览量',
  `reading_time`  SMALLINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '预估阅读分钟数',
  `published_at`  DATETIME NULL COMMENT '发布时间，草稿为空',
  `deleted`       TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除 0=正常 1=已删除',
  `created_at`    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at`    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  UNIQUE KEY `uk_slug` (`slug`), -- 别名唯一
  KEY `idx_status_pub` (`status`, `published_at`), -- 已发布文章按时间倒序列表
  KEY `idx_category` (`category_id`), -- 按分类筛选文章
  FULLTEXT KEY `ft_search` (`title`, `summary`, `content_plain`) WITH PARSER ngram -- 中文全文检索
) ENGINE=InnoDB COMMENT='文章';

-- 文章-标签关联
CREATE TABLE IF NOT EXISTS `article_tag` (
  `article_id` BIGINT UNSIGNED NOT NULL COMMENT '文章 ID',
  `tag_id`     BIGINT UNSIGNED NOT NULL COMMENT '标签 ID',
  PRIMARY KEY (`article_id`, `tag_id`), -- 联合主键，避免重复关联
  KEY `idx_tag` (`tag_id`) -- 按标签反查文章
) ENGINE=InnoDB COMMENT='文章标签关联';

-- 评论
CREATE TABLE IF NOT EXISTS `comment` (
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
CREATE TABLE IF NOT EXISTS `friend_link` (
  `id`          BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY COMMENT '主键 ID',
  `name`        VARCHAR(50)  NOT NULL COMMENT '站点名称',
  `url`         VARCHAR(255) NOT NULL COMMENT '站点地址',
  `avatar`      VARCHAR(500) NULL COMMENT '站点头像/图标',
  `description` VARCHAR(255) NULL COMMENT '站点描述',
  `sort`        INT NOT NULL DEFAULT 0 COMMENT '排序值，越小越靠前',
  `visible`     TINYINT NOT NULL DEFAULT 1 COMMENT '是否展示 0=隐藏 1=显示',
  `created_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'
) ENGINE=InnoDB COMMENT='友链';

-- 图片附件（MinIO 对象）
CREATE TABLE IF NOT EXISTS `attachment` (
  `id`            BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY COMMENT '主键 ID',
  `object_key`    VARCHAR(500) NOT NULL COMMENT 'MinIO 对象键，如 2026/12/uuid.webp',
  `original_name` VARCHAR(255) NOT NULL COMMENT '上传时的原始文件名',
  `size`          BIGINT UNSIGNED NOT NULL COMMENT '文件大小，单位字节',
  `mime_type`     VARCHAR(100) NOT NULL COMMENT 'MIME 类型，如 image/webp',
  `created_at`    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  UNIQUE KEY `uk_object_key` (`object_key`) -- 对象键唯一，防止重复入库
) ENGINE=InnoDB COMMENT='图片附件';

-- 站点设置（key-value）
CREATE TABLE IF NOT EXISTS `setting` (
  `id`           BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY COMMENT '主键 ID',
  `config_key`   VARCHAR(100) NOT NULL COMMENT '配置键名',
  `config_value` TEXT NULL COMMENT '配置值，可存 JSON 字符串',
  `updated_at`   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  UNIQUE KEY `uk_key` (`config_key`) -- 配置键唯一
) ENGINE=InnoDB COMMENT='站点设置';

-- 每日访问汇总（PV）
CREATE TABLE IF NOT EXISTS `visit_daily` (
  `stat_date` DATE NOT NULL PRIMARY KEY COMMENT '统计日期',
  `pv`        BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '当日页面浏览量'
) ENGINE=InnoDB COMMENT='每日 PV';

-- 每日独立访客（IP 哈希去重，UV = COUNT）
CREATE TABLE IF NOT EXISTS `visit_uv` (
  `stat_date`  DATE NOT NULL COMMENT '统计日期',
  `ip_hash`    CHAR(64) NOT NULL COMMENT '访问者 IP 哈希 SHA-256(IP+salt)',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '首次访问时间',
  PRIMARY KEY (`stat_date`, `ip_hash`) -- 日期+IP 哈希联合主键，实现当日去重
) ENGINE=InnoDB COMMENT='每日 UV 去重';

-- AI 调用日志（预留，启用 AI 后写入）
CREATE TABLE IF NOT EXISTS `ai_call_log` (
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
