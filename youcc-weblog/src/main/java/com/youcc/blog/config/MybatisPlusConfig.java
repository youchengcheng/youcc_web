package com.youcc.blog.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MyBatis-Plus 配置。
 * <p>
 * 只注册分页插件。时间字段由业务代码手动赋值，不使用自动填充。
 */
@Configuration
@MapperScan("com.youcc.blog.mapper")
public class MybatisPlusConfig {

    /**
     * 分页插件：拦截 SQL 自动追加 LIMIT，并补一次 COUNT 查询回填 total。
     * <p>
     * 没有它时 {@code Page} 参数会被静默忽略，查询退化为全表扫描。
     */
    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        PaginationInnerInterceptor pagination = new PaginationInnerInterceptor(DbType.MYSQL);
        // 单页最多 100 条，防止传入过大的 size 拖垮查询
        pagination.setMaxLimit(100L);
        interceptor.addInnerInterceptor(pagination);
        return interceptor;
    }
}
