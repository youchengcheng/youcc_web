package com.youcc.blog.common;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * JSON 转换工具。
 * <p>
 * 用于 Java 对象与 JSON 字符串互转，典型场景是把对象存入 Redis（Redis 只能存字符串）：
 * <pre>
 * String json = jsonUtils.toJson(article);
 * Article article = jsonUtils.fromJson(json, Article.class);
 * </pre>
 * 注入 Spring 容器内的 {@link ObjectMapper}，时间格式与接口响应保持一致。
 */
@Slf4j
@Component
public class JsonUtils {

    @Resource
    private ObjectMapper objectMapper;

    /**
     * Java 对象转 JSON 字符串，null 返回 null。
     */
    public String toJson(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            // 序列化失败属于编程错误，记日志并抛出运行时异常
            log.error("JSON 序列化失败: {}", value.getClass().getName(), e);
            throw new IllegalArgumentException("JSON 序列化失败", e);
        }
    }

    /**
     * JSON 字符串转 Java 对象，null 或空串返回 null。
     *
     * @param json JSON 文本
     * @param type 目标类型
     */
    public <T> T fromJson(String json, Class<T> type) {
        if (json == null || json.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.readValue(json, type);
        } catch (JsonProcessingException e) {
            // 反序列化失败通常是缓存脏数据或字段变更，记日志并抛出
            log.error("JSON 反序列化失败: {}", type.getName(), e);
            throw new IllegalArgumentException("JSON 反序列化失败", e);
        }
    }

    /**
     * JSON 字符串转泛型对象（如 {@code List<Article>}），null 或空串返回 null。
     *
     * @param json JSON 文本
     * @param type 泛型目标类型，如 {@code new TypeReference<List<Article>>() {}}
     */
    public <T> T fromJson(String json, TypeReference<T> type) {
        if (json == null || json.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.readValue(json, type);
        } catch (JsonProcessingException e) {
            log.error("JSON 反序列化失败", e);
            throw new IllegalArgumentException("JSON 反序列化失败", e);
        }
    }
}
