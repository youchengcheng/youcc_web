-- YouCC Blog 数据库初始化脚本
-- 设计基准：docs/DEVELOPMENT.md 第 6 章
-- 注意：Docker MySQL 仅在数据卷首次初始化时执行本脚本

SET NAMES utf8mb4;

CREATE DATABASE IF NOT EXISTS youcc_blog
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE youcc_blog;

-- 管理员
CREATE TABLE IF NOT EXISTS `user` (
  `id`            BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  `username`      VARCHAR(50)  NOT NULL,
  `password`      VARCHAR(100) NOT NULL COMMENT 'BCrypt',
  `nickname`      VARCHAR(50)  NOT NULL,
  `avatar`        VARCHAR(500) NULL,
  `email`         VARCHAR(100) NULL,
  `last_login_at` DATETIME NULL,
  `created_at`    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY `uk_username` (`username`)
) ENGINE=InnoDB COMMENT='管理员';

-- 分类
CREATE TABLE IF NOT EXISTS `category` (
  `id`          BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  `name`        VARCHAR(50)  NOT NULL,
  `slug`        VARCHAR(100) NOT NULL,
  `description` VARCHAR(255) NULL,
  `sort`        INT NOT NULL DEFAULT 0,
  `created_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY `uk_slug` (`slug`)
) ENGINE=InnoDB COMMENT='分类';

-- 标签
CREATE TABLE IF NOT EXISTS `tag` (
  `id`         BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  `name`       VARCHAR(50)  NOT NULL,
  `slug`       VARCHAR(100) NOT NULL,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY `uk_name` (`name`),
  UNIQUE KEY `uk_slug` (`slug`)
) ENGINE=InnoDB COMMENT='标签';

-- 文章
CREATE TABLE IF NOT EXISTS `article` (
  `id`            BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  `title`         VARCHAR(200) NOT NULL,
  `slug`          VARCHAR(200) NOT NULL,
  `summary`       VARCHAR(500) NULL COMMENT '摘要，为空时前台回退截取正文',
  `content_md`    MEDIUMTEXT NOT NULL COMMENT 'Markdown 源码',
  `content_html`  MEDIUMTEXT NOT NULL COMMENT '后端渲染并清洗后的 HTML',
  `content_plain` MEDIUMTEXT NOT NULL COMMENT '去标记纯文本，供全文检索/片段',
  `cover`         VARCHAR(500) NULL COMMENT '封面，形如 /media/2026/12/xxx.webp',
  `category_id`   BIGINT UNSIGNED NULL,
  `status`        TINYINT NOT NULL DEFAULT 0 COMMENT '0=草稿 1=已发布',
  `is_top`        TINYINT NOT NULL DEFAULT 0,
  `is_featured`   TINYINT NOT NULL DEFAULT 0 COMMENT '首页推荐',
  `allow_comment` TINYINT NOT NULL DEFAULT 1,
  `views`         BIGINT UNSIGNED NOT NULL DEFAULT 0,
  `reading_time`  SMALLINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '预估阅读分钟数',
  `published_at`  DATETIME NULL,
  `deleted`       TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  `created_at`    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY `uk_slug` (`slug`),
  KEY `idx_status_pub` (`status`, `published_at`),
  KEY `idx_category` (`category_id`),
  FULLTEXT KEY `ft_search` (`title`, `summary`, `content_plain`) WITH PARSER ngram
) ENGINE=InnoDB COMMENT='文章';

-- 文章-标签关联
CREATE TABLE IF NOT EXISTS `article_tag` (
  `article_id` BIGINT UNSIGNED NOT NULL,
  `tag_id`     BIGINT UNSIGNED NOT NULL,
  PRIMARY KEY (`article_id`, `tag_id`),
  KEY `idx_tag` (`tag_id`)
) ENGINE=InnoDB COMMENT='文章标签关联';

-- 评论
CREATE TABLE IF NOT EXISTS `comment` (
  `id`         BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  `article_id` BIGINT UNSIGNED NOT NULL,
  `parent_id`  BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '0=顶级评论',
  `nickname`   VARCHAR(50)  NOT NULL,
  `email`      VARCHAR(100) NOT NULL COMMENT '不对外展示',
  `website`    VARCHAR(200) NULL,
  `content`    VARCHAR(2000) NOT NULL,
  `status`     TINYINT NOT NULL DEFAULT 1 COMMENT '0=已隐藏 1=正常',
  `ip`         VARCHAR(64) NULL,
  `user_agent` VARCHAR(255) NULL,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY `idx_article` (`article_id`, `status`, `created_at`),
  KEY `idx_parent` (`parent_id`)
) ENGINE=InnoDB COMMENT='评论';

-- 友链
CREATE TABLE IF NOT EXISTS `friend_link` (
  `id`          BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  `name`        VARCHAR(50)  NOT NULL,
  `url`         VARCHAR(255) NOT NULL,
  `avatar`      VARCHAR(500) NULL,
  `description` VARCHAR(255) NULL,
  `sort`        INT NOT NULL DEFAULT 0,
  `visible`     TINYINT NOT NULL DEFAULT 1,
  `created_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB COMMENT='友链';

-- 图片附件（MinIO 对象）
CREATE TABLE IF NOT EXISTS `attachment` (
  `id`            BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  `object_key`    VARCHAR(500) NOT NULL COMMENT 'MinIO 对象键，如 2026/12/uuid.webp',
  `original_name` VARCHAR(255) NOT NULL,
  `size`          BIGINT UNSIGNED NOT NULL,
  `mime_type`     VARCHAR(100) NOT NULL,
  `created_at`    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY `uk_object_key` (`object_key`)
) ENGINE=InnoDB COMMENT='图片附件';

-- 站点设置（key-value）
CREATE TABLE IF NOT EXISTS `setting` (
  `id`           BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  `config_key`   VARCHAR(100) NOT NULL,
  `config_value` TEXT NULL,
  `updated_at`   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY `uk_key` (`config_key`)
) ENGINE=InnoDB COMMENT='站点设置';

-- 每日访问汇总（PV）
CREATE TABLE IF NOT EXISTS `visit_daily` (
  `stat_date` DATE NOT NULL PRIMARY KEY,
  `pv`        BIGINT UNSIGNED NOT NULL DEFAULT 0
) ENGINE=InnoDB COMMENT='每日 PV';

-- 每日独立访客（IP 哈希去重，UV = COUNT）
CREATE TABLE IF NOT EXISTS `visit_uv` (
  `stat_date` DATE NOT NULL,
  `ip_hash`   CHAR(64) NOT NULL COMMENT 'SHA-256(IP+salt)',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`stat_date`, `ip_hash`)
) ENGINE=InnoDB COMMENT='每日 UV 去重';

-- AI 调用日志（预留，启用 AI 后写入）
CREATE TABLE IF NOT EXISTS `ai_call_log` (
  `id`                BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  `scene`             VARCHAR(50)  NOT NULL COMMENT 'summarize/suggestTags/...',
  `provider`          VARCHAR(50)  NULL,
  `model`             VARCHAR(100) NULL,
  `prompt_tokens`     INT NULL,
  `completion_tokens` INT NULL,
  `latency_ms`        INT NULL,
  `status`            TINYINT NOT NULL DEFAULT 1 COMMENT '1=成功 0=失败',
  `error_msg`         VARCHAR(500) NULL,
  `created_at`        DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY `idx_created` (`created_at`)
) ENGINE=InnoDB COMMENT='AI 调用日志';
