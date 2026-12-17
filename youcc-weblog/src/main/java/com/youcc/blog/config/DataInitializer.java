package com.youcc.blog.config;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.youcc.blog.common.constant.AuthConstants;
import com.youcc.blog.entity.Setting;
import com.youcc.blog.entity.User;
import com.youcc.blog.mapper.SettingMapper;
import com.youcc.blog.mapper.UserMapper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 启动数据初始化。应用每次启动执行一次，幂等：
 * <ul>
 *   <li>管理员账号不存在时创建（密码来自 {@code ADMIN_INIT_PASSWORD}，未配置则随机生成并打印日志）；</li>
 *   <li>默认站点设置缺失时补齐。</li>
 * </ul>
 * 这一步同时验证「应用 → MySQL」链路：数据库不可用或表缺失时启动直接报错，尽早暴露问题。
 */
@Slf4j
@Component
public class DataInitializer implements ApplicationRunner {

    @Resource
    private UserMapper userMapper;

    @Resource
    private SettingMapper settingMapper;

    @Resource
    private BCryptPasswordEncoder passwordEncoder;

    /** 初始管理员密码，未配置时随机生成 */
    @Value("${blog.admin.init-password:}")
    private String initPassword;

    @Override
    public void run(ApplicationArguments args) {
        initAdmin();
        initSettings();
    }

    /**
     * 创建管理员账号（已存在则跳过）。
     */
    private void initAdmin() {
        // 查管理员是否已存在（幂等判断）
        Long count = userMapper.selectCount(
                Wrappers.<User>lambdaQuery().eq(User::getUsername, AuthConstants.ADMIN_USERNAME));
        if (count != null && count > 0) {
            log.info("管理员账号已存在，跳过初始化");
            return;
        }

        // 密码来自配置；未配置则随机生成
        boolean generated = false;
        String password = initPassword;
        if (password == null || password.isBlank()) {
            password = randomPassword();
            generated = true;
        }

        // 密码经 BCrypt 加密后入库，绝不明文存储
        LocalDateTime now = LocalDateTime.now();
        User admin = User.builder()
                .username(AuthConstants.ADMIN_USERNAME)
                .password(passwordEncoder.encode(password))
                .nickname("YouCC")
                .createdAt(now)
                .updatedAt(now)
                .build();
        userMapper.insert(admin);

        if (generated) {
            // 随机密码只在此处打印一次，务必记录
            log.warn("已创建管理员账号 admin，随机初始密码：{}", password);
            log.warn("请登录后立即修改密码（未配置 ADMIN_INIT_PASSWORD 时每次换库都会重新生成）");
        } else {
            log.info("已创建管理员账号 admin，初始密码来自 ADMIN_INIT_PASSWORD");
        }
    }

    /**
     * 补齐默认站点设置（只插入缺失的键，不覆盖已有值）。
     * <p>
     * 一次查出全部已有键后在内存比对，避免 11 个键各查一次数据库。
     */
    private void initSettings() {
        // 默认设置键值（顺序保持稳定，便于阅读与日志）
        Map<String, String> defaults = new LinkedHashMap<>();
        defaults.put("site_title", "YouCC Blog");
        defaults.put("site_subtitle", "记录与分享");
        defaults.put("site_description", "YouCC 的个人博客");
        defaults.put("site_keywords", "Java,Spring Boot,Vue,博客");
        defaults.put("announcement", "");
        defaults.put("about_content", "这里是关于页内容，可在后台「站点设置」中修改。");
        defaults.put("footer_copyright", "© 2026 YouCC");
        defaults.put("icp_number", "");
        defaults.put("social_links", "[]");
        defaults.put("owner", "{\"nickname\":\"YouCC\",\"avatar\":null,\"bio\":\"\"}");
        defaults.put("search_synonyms", "{}");

        // 一次查询：只取 config_key 列，拿到已存在的键集合
        Set<String> existingKeys = settingMapper.selectList(
                        Wrappers.<Setting>lambdaQuery().select(Setting::getConfigKey))
                .stream()
                .map(Setting::getConfigKey)
                .collect(Collectors.toSet());

        int created = 0;
        LocalDateTime now = LocalDateTime.now();
        // 只插入缺失的键，已有值不覆盖
        for (Map.Entry<String, String> entry : defaults.entrySet()) {
            if (existingKeys.contains(entry.getKey())) {
                continue;
            }
            Setting setting = Setting.builder()
                    .configKey(entry.getKey())
                    .configValue(entry.getValue())
                    .updatedAt(now)
                    .build();
            settingMapper.insert(setting);
            created++;
        }
        if (created > 0) {
            log.info("已补齐 {} 项默认站点设置", created);
        } else {
            log.info("站点设置已存在，跳过初始化");
        }
    }

    /**
     * 生成 12 位随机密码（去掉易混淆字符的 Base62 子集）。
     */
    private String randomPassword() {
        final String chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";
        SecureRandom random = new SecureRandom();
        StringBuilder sb = new StringBuilder(12);
        for (int i = 0; i < 12; i++) {
            sb.append(chars.charAt(random.nextInt(chars.length())));
        }
        return sb.toString();
    }
}
