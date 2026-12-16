package com.youcc.blog.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.serializer.StringRedisSerializer;

/**
 * Redis 配置。
 * <p>
 * 连接工厂（Lettuce）与连接池由 Spring Boot 自动配置，参数见 application.yml
 * 的 {@code spring.data.redis.*}。这里显式声明 {@link StringRedisTemplate}，
 * 键值统一为字符串，便于用 redis-cli 直接查看内容。
 * <p>
 * 需要缓存对象时，由业务代码通过 {@code JsonUtils} 转换后存取。
 */
@Configuration
public class RedisConfig {

    /**
     * 键值均为字符串的模板。
     */
    @Bean
    public StringRedisTemplate stringRedisTemplate(RedisConnectionFactory connectionFactory) {
        StringRedisTemplate template = new StringRedisTemplate(connectionFactory);
        StringRedisSerializer serializer = new StringRedisSerializer();
        template.setKeySerializer(serializer);
        template.setValueSerializer(serializer);
        template.setHashKeySerializer(serializer);
        template.setHashValueSerializer(serializer);
        template.afterPropertiesSet();
        return template;
    }
}
