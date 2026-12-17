package com.youcc.blog.common;

import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.script.DefaultRedisScript;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Redis Lua 脚本加载工具。
 * <p>
 * 脚本文件放在 classpath 的 {@code lua/} 目录下，JVM 启动时一次性读取为
 * {@link DefaultRedisScript}，之后每次调用只做参数传递，不再读文件。
 */
public final class RedisScriptUtils {

    private RedisScriptUtils() {
    }

    /**
     * 从 classpath 加载 Lua 脚本并指定返回值类型。
     *
     * @param location   classpath 下的脚本路径，如 {@code lua/rate_limit_acquire.lua}
     * @param resultType 脚本返回值类型
     * @return 可直接传给 {@code RedisTemplate.execute} 的脚本对象
     */
    public static <T> DefaultRedisScript<T> load(String location, Class<T> resultType) {        
        try {
            // 读取 classpath 下的脚本内容
            String scriptText = new ClassPathResource(location).getContentAsString(StandardCharsets.UTF_8);
            // DefaultRedisScript(String, Class) 构造：脚本内容 + 返回值反序列化类型
            return new DefaultRedisScript<>(scriptText, resultType);
        } catch (IOException e) {
            // 脚本缺失属于部署/打包错误，启动期直接失败，尽早暴露
            throw new IllegalStateException("加载 Redis Lua 脚本失败: " + location, e);
        }
    }
}
