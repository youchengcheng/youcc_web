package com.youcc.blog.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * slug 工具单元测试。
 */
class SlugUtilsTest {

    @Test
    void isValid_checksFormat() {
        assertTrue(SlugUtils.isValid("my-post-01"));
        assertTrue(SlugUtils.isValid("a"));
        assertFalse(SlugUtils.isValid("My-Post"), "大写不合法");
        assertFalse(SlugUtils.isValid("my post"), "空格不合法");
        assertFalse(SlugUtils.isValid("中文"), "中文不合法");
        assertFalse(SlugUtils.isValid(""), "空串不合法");
        assertFalse(SlugUtils.isValid(null), "null 不合法");
        assertFalse(SlugUtils.isValid("a".repeat(201)), "超过 200 不合法");
        assertTrue(SlugUtils.isValid("a".repeat(200)), "200 合法");
    }

    @Test
    void fromTitle_convertsChineseAndAscii() {
        // 中文按拼音拼接，空格转为单连字符，英文小写保留
        assertEquals("spring-boot-zhongshiyong-redis-zuohuancun",
                SlugUtils.fromTitle("Spring Boot 中使用 Redis 做缓存"));
        // 连续标点压缩为单个连字符并去掉首尾连字符
        assertEquals("hello-world", SlugUtils.fromTitle("  Hello!! World???  "));
        // 纯中文标题：拼音直接拼接，无分隔
        assertEquals("nihao", SlugUtils.fromTitle("你好"));
    }

    @Test
    void fromTitle_pureSymbolsFallbackToRandomSlug() {
        String slug = SlugUtils.fromTitle("！！！？？？");
        assertTrue(slug.matches("post-\\d{8}-[a-z0-9]{6}"), "纯符号应回退为 post-日期-6位随机，实际: " + slug);
        assertTrue(SlugUtils.isValid(slug));
    }

    @Test
    void fromTitle_blankFallsBack() {
        assertTrue(SlugUtils.fromTitle("").matches("post-\\d{8}-[a-z0-9]{6}"));
        assertTrue(SlugUtils.fromTitle(null).matches("post-\\d{8}-[a-z0-9]{6}"));
    }

    @Test
    void fromTitle_truncatesTo200Chars() {
        String slug = SlugUtils.fromTitle("a".repeat(250));
        assertEquals(200, slug.length());
        assertTrue(SlugUtils.isValid(slug));
    }

    @Test
    void withSuffix_appendsSequence() {
        assertEquals("hello-2", SlugUtils.withSuffix("hello", 2));
        assertEquals("hello-3", SlugUtils.withSuffix("hello", 3));
    }

    @Test
    void withSuffix_truncatesLongBaseToStayWithinLimit() {
        String base = "a".repeat(199);
        String slug = SlugUtils.withSuffix(base, 2);
        assertEquals(200, slug.length());
        assertTrue(slug.endsWith("-2"));
        assertTrue(SlugUtils.isValid(slug));
    }

    @Test
    void withSuffix_doesNotCreateDoubleDash() {
        // base 截断后尾部是连字符时需去掉，避免出现 "--2"
        String base = "a".repeat(197) + "--";
        String slug = SlugUtils.withSuffix(base, 2);
        assertFalse(slug.contains("--2"), "不应出现连续连字符: " + slug);
        assertTrue(SlugUtils.isValid(slug));
    }
}
