package com.youcc.blog.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Markdown 管线单元测试（不依赖 Spring 容器与数据库）。
 */
class MarkdownUtilsTest {

    @Test
    void renderHtml_shouldRenderCommonMarkdown() {
        String html = MarkdownUtils.renderHtml("""
                ## 标题

                | A | B |
                |---|---|
                | 1 | 2 |

                - [x] 完成
                - [ ] 未完成

                ~~删除~~ [链接](https://example.com)
                """);
        // 标题、表格、任务列表、删除线、链接都应渲染
        assertTrue(html.contains("<h2"), "标题应渲染");
        assertTrue(html.contains("<table>"), "表格应渲染");
        assertTrue(html.contains("type=\"checkbox\""), "任务列表应渲染");
        assertTrue(html.contains("<del>删除</del>"), "删除线应渲染");
        assertTrue(html.contains("href=\"https://example.com\""), "链接应保留");
    }

    @Test
    void renderHtml_shouldRemoveXssPayloads() {
        String html = MarkdownUtils.renderHtml("""
                <script>alert(1)</script>

                <img src="x" onerror="alert(1)">

                [点我](javascript:alert(1))

                <a href="javascript:alert(1)">a</a>

                <iframe src="https://evil.com"></iframe>
                """);
        assertFalse(html.contains("<script"), "script 标签应被移除");
        assertFalse(html.contains("onerror"), "事件属性应被移除");
        assertFalse(html.contains("javascript:"), "javascript: 协议应被移除");
        assertFalse(html.contains("<iframe"), "iframe 应被移除");
    }

    @Test
    void renderHtml_shouldRestrictImageSrc() {
        String html = MarkdownUtils.renderHtml("""
                ![站内](/media/2026/12/a.png)

                ![外链](https://cdn.example.com/a.png)

                ![斜扣](images/a.png)

                ![http](http://example.com/a.png)
                """);
        assertTrue(html.contains("src=\"/media/2026/12/a.png\""), "站内 /media/ 图片应保留");
        assertTrue(html.contains("src=\"https://cdn.example.com/a.png\""), "https 图片应保留");
        assertFalse(html.contains("src=\"images/a.png\""), "相对路径图片应拒绝");
        assertFalse(html.contains("src=\"http://example.com/a.png\""), "http 图片应拒绝");
    }

    @Test
    void renderHtml_blankInputReturnsEmpty() {
        assertEquals("", MarkdownUtils.renderHtml(null));
        assertEquals("", MarkdownUtils.renderHtml("   "));
    }

    @Test
    void extractPlainText_shouldStripTagsAndCollapseWhitespace() {
        String plain = MarkdownUtils.extractPlainText(
                "<h2 id=\"t\">标题</h2><p>第一段&nbsp;&amp; 内容</p><script>alert(1)</script>");
        assertEquals("标题 第一段 & 内容", plain);
    }

    @Test
    void extractPlainText_blankReturnsEmpty() {
        assertEquals("", MarkdownUtils.extractPlainText(null));
        assertEquals("", MarkdownUtils.extractPlainText("  "));
    }

    @Test
    void calculateReadingTime_followsSpec() {
        // 空文本最小 1 分钟
        assertEquals(1, MarkdownUtils.calculateReadingTime(""));
        // 400 个汉字 → 1 分钟
        assertEquals(1, MarkdownUtils.calculateReadingTime("中".repeat(400)));
        // 401 个汉字 → ceil(1.0025) = 2 分钟
        assertEquals(2, MarkdownUtils.calculateReadingTime("中".repeat(401)));
        // 200 个英文词 → 1 分钟
        assertEquals(1, MarkdownUtils.calculateReadingTime("word ".repeat(200).trim()));
        // 201 个英文词 → 2 分钟
        assertEquals(2, MarkdownUtils.calculateReadingTime("word ".repeat(201).trim()));
        // 混合：200 汉字(0.5) + 100 英文词(0.5) = 1 分钟
        String mixed = "中".repeat(200) + " " + "word ".repeat(100).trim();
        assertEquals(1, MarkdownUtils.calculateReadingTime(mixed));
    }

    @Test
    void fallbackSummary_truncatesTo120Chars() {
        String longText = "a".repeat(200);
        assertEquals(120, MarkdownUtils.fallbackSummary(longText).length());
        assertEquals("短文本", MarkdownUtils.fallbackSummary("短文本"));
        assertEquals("", MarkdownUtils.fallbackSummary(null));
    }

    @Test
    void process_returnsAllOutputs() {
        MarkdownUtils.Processed result = MarkdownUtils.process("# 标题\n\n正文内容");
        assertTrue(result.html().contains("标题"));
        assertEquals("标题 正文内容", result.plain());
        assertEquals(1, result.readingTime());
    }
}
