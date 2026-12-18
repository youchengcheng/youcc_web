package com.youcc.blog.util;

import org.owasp.html.HtmlPolicyBuilder;
import org.owasp.html.PolicyFactory;
import com.vladsch.flexmark.ext.anchorlink.AnchorLinkExtension;
import com.vladsch.flexmark.ext.autolink.AutolinkExtension;
import com.vladsch.flexmark.ext.gfm.strikethrough.StrikethroughExtension;
import com.vladsch.flexmark.ext.gfm.tasklist.TaskListExtension;
import com.vladsch.flexmark.ext.tables.TablesExtension;
import com.vladsch.flexmark.html.HtmlRenderer;
import com.vladsch.flexmark.parser.Parser;
import com.vladsch.flexmark.util.data.MutableDataSet;
import com.vladsch.flexmark.util.misc.Extension;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Markdown 渲染与内容提取工具（对应 DEVELOPMENT.md 8.1 渲染管线）。
 * <ul>
 *   <li>flexmark 解析：Tables、Autolink、TaskList、Strikethrough、AnchorLink；</li>
 *   <li>OWASP Java HTML Sanitizer 清洗：移除 {@code <script>}、事件属性、{@code javascript:}，
 *       图片仅允许 {@code /media/} 或 {@code https://}；</li>
 *   <li>提取纯文本（去标签、合并空白）、计算阅读时长、空摘要回退。</li>
 * </ul>
 * 解析器/渲染器/清洗策略均为线程安全的静态实例，可并发调用。
 */
public final class MarkdownUtils {

    private MarkdownUtils() {
    }

    /** 摘要回退截取长度（字符） */
    private static final int SUMMARY_LENGTH = 120;

    /** 中文阅读速度：字/分钟 */
    private static final double CHINESE_CHARS_PER_MINUTE = 400.0;

    /** 英文阅读速度：词/分钟 */
    private static final double ENGLISH_WORDS_PER_MINUTE = 200.0;

    /** flexmark 扩展：表格、自动链接、任务列表、删除线、标题锚点 */
    private static final List<Extension> EXTENSIONS = List.of(
            TablesExtension.create(),
            AutolinkExtension.create(),
            TaskListExtension.create(),
            StrikethroughExtension.create(),
            AnchorLinkExtension.create()
    );

    /** 解析器与渲染器共享同一份选项（扩展需要在两边都生效） */
    private static final MutableDataSet OPTIONS = new MutableDataSet()
            .set(Parser.EXTENSIONS, EXTENSIONS);

    private static final Parser PARSER = Parser.builder(OPTIONS).build();

    private static final HtmlRenderer RENDERER = HtmlRenderer.builder(OPTIONS).build();

    /** 图片地址白名单：仅允许站内 /media/ 或 https:// 开头 */
    private static final Pattern IMAGE_SRC = Pattern.compile("^(?:/media/|https://).*");

    /** HTML 清洗策略：白名单标签 + class/id/href 等安全属性 */
    private static final PolicyFactory SANITIZER = new HtmlPolicyBuilder()
            // 常用排版标签
            .allowElements(
                    "p", "br", "hr",
                    "h1", "h2", "h3", "h4", "h5", "h6",
                    "strong", "em", "b", "i", "u", "s", "del", "ins", "mark", "sub", "sup", "kbd",
                    "code", "pre", "blockquote", "span", "div",
                    "ul", "ol", "li",
                    "table", "thead", "tbody", "tr", "th", "td",
                    "a", "img", "input")
            // class 全局放行（代码高亮 language-xxx、表格样式等）
            .allowAttributes("class").globally()
            // 标题与锚点的 id 供前端提取 TOC
            .allowAttributes("id").onElements("h1", "h2", "h3", "h4", "h5", "h6", "a")
            // 链接仅允许 http/https/mailto 协议（javascript: 会被移除）
            .allowUrlProtocols("http", "https", "mailto")
            .allowAttributes("href", "title").onElements("a")
            // 图片：alt/title 任意，src 必须命中白名单正则
            .allowAttributes("alt", "title").onElements("img")
            .allowAttributes("src").matching(IMAGE_SRC).onElements("img")
            // 表格对齐属性
            .allowAttributes("align").onElements("th", "td")
            // 任务列表复选框
            .allowAttributes("type", "checked", "disabled").onElements("input")
            .toFactory();

    /** 需整体移除（连同内容）的块级标签 */
    private static final Pattern SCRIPT_STYLE_BLOCK = Pattern.compile("(?is)<(script|style)[^>]*>.*?</\\1>");

    /** 任意 HTML 标签 */
    private static final Pattern TAG_PATTERN = Pattern.compile("(?s)<[^>]*>");

    /** 连续空白（含不间断空格） */
    private static final Pattern WHITESPACE_PATTERN = Pattern.compile("[\\s\\u00A0]+");

    /** 中文字符 */
    private static final Pattern CHINESE_PATTERN = Pattern.compile("[\\u4e00-\\u9fff]");

    /** 英文/数字词 */
    private static final Pattern LATIN_WORD_PATTERN = Pattern.compile("[A-Za-z0-9]+");

    /** 数字实体 &#123; */
    private static final Pattern NUMERIC_ENTITY = Pattern.compile("&#(x?[0-9a-fA-F]+);");

    /**
     * Markdown 转清洗后的 HTML。
     *
     * @param markdown Markdown 源码，null/空白返回空串
     * @return 可直接输出的安全 HTML
     */
    public static String renderHtml(String markdown) {
        if (markdown == null || markdown.isBlank()) {
            return "";
        }
        // 先渲染为 HTML，再经白名单清洗移除脚本/事件属性
        String rawHtml = RENDERER.render(PARSER.parse(markdown));
        return SANITIZER.sanitize(rawHtml);
    }

    /**
     * 从渲染后的 HTML 提取纯文本（去标签、反转义实体、合并空白）。
     *
     * @param html 已渲染的 HTML
     * @return 去标记纯文本，供全文检索与摘要回退使用
     */
    public static String extractPlainText(String html) {
        if (html == null || html.isBlank()) {
            return "";
        }
        // 先移除 script/style 及其内容，再移除其余标签
        String noBlocks = SCRIPT_STYLE_BLOCK.matcher(html).replaceAll(" ");
        String text = TAG_PATTERN.matcher(noBlocks).replaceAll(" ");
        // 反转义 HTML 实体（&amp; 等），保证纯文本可读
        text = unescapeHtml(text);
        // 合并连续空白并去掉首尾空白
        return WHITESPACE_PATTERN.matcher(text).replaceAll(" ").trim();
    }

    /**
     * 计算阅读时长：ceil(中文字数/400 + 英文词数/200)，最小 1 分钟。
     *
     * @param plain 纯文本
     * @return 预估阅读分钟数
     */
    public static int calculateReadingTime(String plain) {
        if (plain == null || plain.isBlank()) {
            return 1;
        }
        long chineseCount = CHINESE_PATTERN.matcher(plain).results().count();
        long wordCount = LATIN_WORD_PATTERN.matcher(plain).results().count();
        int minutes = (int) Math.ceil(chineseCount / CHINESE_CHARS_PER_MINUTE + wordCount / ENGLISH_WORDS_PER_MINUTE);
        // 至少 1 分钟
        return Math.max(1, minutes);
    }

    /**
     * 摘要为空时的回退：取纯文本前 120 字。
     *
     * @param plain 纯文本
     * @return 不超过 120 字的摘要
     */
    public static String fallbackSummary(String plain) {
        if (plain == null) {
            return "";
        }
        return plain.length() <= SUMMARY_LENGTH ? plain : plain.substring(0, SUMMARY_LENGTH);
    }

    /**
     * 一次完成渲染 + 纯文本 + 阅读时长，避免调用方重复遍历。
     *
     * @param markdown Markdown 源码
     * @return 处理结果
     */
    public static Processed process(String markdown) {
        String html = renderHtml(markdown);
        String plain = extractPlainText(html);
        int readingTime = calculateReadingTime(plain);
        return new Processed(html, plain, readingTime);
    }

    /**
     * 渲染管线结果。
     *
     * @param html        清洗后的 HTML（存 content_html）
     * @param plain       去标记纯文本（存 content_plain）
     * @param readingTime 预估阅读分钟数（存 reading_time）
     */
    public record Processed(String html, String plain, int readingTime) {
    }

    /**
     * 反转义 HTML 实体（仅覆盖常见实体与数字实体）。
     */
    private static String unescapeHtml(String text) {
        // 常见命名实体
        text = text.replace("&nbsp;", " ")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&#x27;", "'");
        // 数字实体：&#123; 或 &#x1F600;
        Matcher matcher = NUMERIC_ENTITY.matcher(text);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            String number = matcher.group(1);
            try {
                int codePoint = number.startsWith("x") || number.startsWith("X")
                        ? Integer.parseInt(number.substring(1), 16)
                        : Integer.parseInt(number);
                matcher.appendReplacement(sb, Matcher.quoteReplacement(new String(Character.toChars(codePoint))));
            } catch (IllegalArgumentException e) {
                // 非法码点保留原文
                matcher.appendReplacement(sb, Matcher.quoteReplacement(matcher.group()));
            }
        }
        matcher.appendTail(sb);
        text = sb.toString();
        // &amp; 最后处理，避免把 &amp;lt; 提前还原成 <
        return text.replace("&amp;", "&");
    }
}
