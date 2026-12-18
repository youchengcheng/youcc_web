package com.youcc.blog.util;

import net.sourceforge.pinyin4j.PinyinHelper;
import net.sourceforge.pinyin4j.format.HanyuPinyinCaseType;
import net.sourceforge.pinyin4j.format.HanyuPinyinOutputFormat;
import net.sourceforge.pinyin4j.format.HanyuPinyinToneType;
import net.sourceforge.pinyin4j.format.HanyuPinyinVCharType;
import net.sourceforge.pinyin4j.format.exception.BadHanyuPinyinOutputFormatCombination;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;

/**
 * 文章 slug 生成与校验工具（对应 DEVELOPMENT.md 8.1 slug 规则）。
 * <ul>
 *   <li>手填 slug 须满足 {@code [a-z0-9-]{1,200}}；</li>
 *   <li>不填时由标题转拼音（中文转拼音、空格转 {@code -}）；</li>
 *   <li>纯符号/空结果回退 {@code post-{yyyyMMdd}-{6位随机}}；</li>
 *   <li>冲突时追加 {@code -2}、{@code -3}（{@link #withSuffix}）。</li>
 * </ul>
 * 是否冲突需查询数据库，由服务层调用 {@link #withSuffix} 处理。
 */
public final class SlugUtils {

    private SlugUtils() {
    }

    /** slug 允许格式：小写字母、数字、连字符，长度 1-200 */
    public static final Pattern SLUG_PATTERN = Pattern.compile("^[a-z0-9-]{1,200}$");

    /** slug 最大长度（与 article.slug VARCHAR(200) 对齐） */
    private static final int MAX_LENGTH = 200;

    /** 回退 slug 随机部分长度 */
    private static final int FALLBACK_RANDOM_LENGTH = 6;

    /** 回退 slug 随机字符集（小写字母+数字） */
    private static final String RANDOM_CHARS = "abcdefghijklmnopqrstuvwxyz0123456789";

    /** 回退 slug 日期格式 */
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd");

    /** 连续非 slug 字符（转成单个 -） */
    private static final Pattern NON_SLUG_CHARS = Pattern.compile("[^a-z0-9]+");

    /** 首尾连字符 */
    private static final Pattern LEADING_DASHES = Pattern.compile("^-+");
    private static final Pattern TRAILING_DASHES = Pattern.compile("-+$");

    /**
     * 校验手填 slug 是否符合格式要求。
     */
    public static boolean isValid(String slug) {
        return slug != null && SLUG_PATTERN.matcher(slug).matches();
    }

    /**
     * 由标题生成 slug：中文转拼音（无声调）、ASCII 转小写、其余字符压成单个连字符。
     * 结果为空时回退到 {@link #fallback()}。
     *
     * @param title 文章标题
     * @return 合法 slug
     */
    public static String fromTitle(String title) {
        if (title == null || title.isBlank()) {
            return fallback();
        }
        // pinyin4j 输出格式：小写、无声调、ü 写作 v
        HanyuPinyinOutputFormat format = new HanyuPinyinOutputFormat();
        format.setCaseType(HanyuPinyinCaseType.LOWERCASE);
        format.setToneType(HanyuPinyinToneType.WITHOUT_TONE);
        format.setVCharType(HanyuPinyinVCharType.WITH_V);

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < title.length(); i++) {
            char c = title.charAt(i);
            if (c < 128) {
                // ASCII 原样转小写，后续统一把非字母数字压成 -
                sb.append(Character.toLowerCase(c));
            } else if (Character.UnicodeScript.of(c) == Character.UnicodeScript.HAN) {
                // 汉字逐个转拼音并直接拼接（如 中使用 → zhongshiyong）
                try {
                    String[] pinyin = PinyinHelper.toHanyuPinyinStringArray(c, format);
                    if (pinyin != null && pinyin.length > 0) {
                        sb.append(pinyin[0]);
                    } else {
                        sb.append('-');
                    }
                } catch (BadHanyuPinyinOutputFormatCombination e) {
                    // 输出格式固定，理论上不会触发；兜底按分隔符处理
                    sb.append('-');
                }
            } else {
                // 其它非 ASCII 字符（标点、emoji 等）作为分隔符
                sb.append('-');
            }
        }

        // 非字母数字压成单个 -，并去掉首尾连字符
        String slug = NON_SLUG_CHARS.matcher(sb.toString()).replaceAll("-");
        slug = LEADING_DASHES.matcher(slug).replaceAll("");
        slug = TRAILING_DASHES.matcher(slug).replaceAll("");
        // 超长截断并去掉截断后可能残留的尾部连字符
        if (slug.length() > MAX_LENGTH) {
            slug = TRAILING_DASHES.matcher(slug.substring(0, MAX_LENGTH)).replaceAll("");
        }
        // 纯符号/空标题等导致结果为空时回退随机 slug
        return slug.isEmpty() ? fallback() : slug;
    }

    /**
     * 回退 slug：{@code post-{yyyyMMdd}-{6位随机小写字母数字}}。
     */
    public static String fallback() {
        String date = LocalDate.now().format(DATE_FORMAT);
        ThreadLocalRandom random = ThreadLocalRandom.current();
        StringBuilder suffix = new StringBuilder(FALLBACK_RANDOM_LENGTH);
        for (int i = 0; i < FALLBACK_RANDOM_LENGTH; i++) {
            suffix.append(RANDOM_CHARS.charAt(random.nextInt(RANDOM_CHARS.length())));
        }
        return "post-" + date + "-" + suffix;
    }

    /**
     * 冲突后缀：{@code base-{seq}}，必要时截断 base 以保证总长不超过 200。
     *
     * @param base 基础 slug
     * @param seq  冲突序号（从 2 开始）
     */
    public static String withSuffix(String base, int seq) {
        String suffix = "-" + seq;
        int maxBaseLength = MAX_LENGTH - suffix.length();
        // 超长 base 截断后再去尾部连字符，避免出现 "abc--2"
        String trimmed = base.length() > maxBaseLength ? base.substring(0, maxBaseLength) : base;
        trimmed = TRAILING_DASHES.matcher(trimmed).replaceAll("");
        return trimmed + suffix;
    }
}
