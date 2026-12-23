package com.youcc.blog.search;

import com.fasterxml.jackson.core.type.TypeReference;
import com.meilisearch.sdk.Client;
import com.meilisearch.sdk.Index;
import com.meilisearch.sdk.model.Settings;
import com.meilisearch.sdk.model.TaskInfo;
import com.youcc.blog.common.JsonUtils;
import com.youcc.blog.config.SearchProperties;
import com.youcc.blog.entity.Setting;
import com.youcc.blog.mapper.SettingMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 启动时幂等下发 Meilisearch 索引设置（DEVELOPMENT.md 8.3.2）。
 * <p>
 * 索引不存在则创建（主键 id）；设置每次启动覆盖下发，保持与文档一致。
 * Meilisearch 不可用或搜索关闭时只记 WARN，不影响应用启动。
 */
@Slf4j
@Component
public class SearchIndexInitializer implements ApplicationRunner {

    /** 中文常见虚词停用词 */
    private static final String[] STOP_WORDS = {
            "的", "了", "和", "是", "在", "我", "有", "不", "这", "中", "大", "为", "上", "个", "到", "说",
            "们", "与", "及", "等", "对", "而", "被", "把", "从", "以", "于", "之", "其", "或", "但", "也",
            "就", "都", "很", "还", "又", "再", "更", "最", "让", "使", "给", "向", "用", "将", "已", "曾",
            "要", "会", "能", "可", "想", "应", "该", "需", "须", "得", "着", "过", "啊", "呢", "吗", "吧"
    };

    /** 搜索配置（开关、索引名） */
    @Resource
    private SearchProperties searchProperties;

    /** Meilisearch 客户端 */
    @Resource
    private Client meiliClient;

    /** 站点设置 Mapper（读取搜索同义词配置） */
    @Resource
    private SettingMapper settingMapper;

    /** JSON 工具（解析同义词配置） */
    @Resource
    private JsonUtils jsonUtils;

    @Override
    public void run(ApplicationArguments args) {
        // 搜索关闭时不初始化索引
        if (!searchProperties.isEnabled()) {
            log.info("搜索已关闭（blog.search.enabled=false），跳过 Meilisearch 索引初始化");
            return;
        }
        try {
            String indexName = searchProperties.getIndexName();
            Index index = meiliClient.index(indexName);
            // 尝试读取索引统计，确认索引是否存在；不存在则创建
            try {
                index.getStats();
            } catch (Exception ex) {
                log.info("Meilisearch 索引 {} 不存在，开始创建", indexName);
                TaskInfo createTask = meiliClient.createIndex(indexName, "id");
                // 等待创建任务完成，之后才能下发设置
                meiliClient.waitForTask(createTask.getTaskUid());
            }

            // 每次启动覆盖下发索引设置，保证与文档约定一致
            Settings settings = new Settings();
            // 可检索字段：标题、摘要、标签、分类名、纯文本正文
            settings.setSearchableAttributes(new String[]{"title", "summary", "tags", "categoryName", "content"});
            // 可筛选字段：分类/标签别名、发布时间、状态、文章 ID
            settings.setFilterableAttributes(new String[]{
                    "categorySlug", "categoryId", "tagSlugs", "publishedAt", "status", "id"
            });
            // 可排序字段：发布时间、浏览量
            settings.setSortableAttributes(new String[]{"publishedAt", "views"});
            // 排序规则：标准相关度规则之后，以发布时间倒序兜底（同分新文章优先）
            settings.setRankingRules(new String[]{
                    "words", "typo", "proximity", "attribute", "sort", "exactness", "publishedAt:desc"
            });
            settings.setStopWords(STOP_WORDS);
            // 同义词来自站点设置 setting.search_synonyms（JSON 对象）
            Map<String, List<String>> synonyms = loadSynonyms();
            if (!synonyms.isEmpty()) {
                // SDK 的 setSynonyms 接受 HashMap<String, String[]>
                HashMap<String, String[]> synonymArray = new HashMap<>();
                for (Map.Entry<String, List<String>> entry : synonyms.entrySet()) {
                    synonymArray.put(entry.getKey(), entry.getValue().toArray(new String[0]));
                }
                settings.setSynonyms(synonymArray);
            }
            TaskInfo settingsTask = index.updateSettings(settings);
            meiliClient.waitForTask(settingsTask.getTaskUid());
            log.info("Meilisearch 索引 {} 设置已下发", indexName);
        } catch (Exception e) {
            // Meilisearch 未启动不影响应用启动，搜索请求会自动降级
            log.warn("Meilisearch 索引初始化失败（将在搜索时自动降级）: {}", e.toString());
        }
    }

    /**
     * 读取站点设置中的搜索同义词。
     */
    private Map<String, List<String>> loadSynonyms() {
        try {
            Setting setting = settingMapper.selectOne(
                    Wrappers.<Setting>lambdaQuery().eq(Setting::getConfigKey, "search_synonyms"));
            if (setting == null || setting.getConfigValue() == null || setting.getConfigValue().isBlank()) {
                return Map.of();
            }
            Map<String, List<String>> synonyms = jsonUtils.fromJson(
                    setting.getConfigValue(), new TypeReference<Map<String, List<String>>>() {
                    });
            return synonyms == null ? Map.of() : synonyms;
        } catch (Exception e) {
            log.warn("解析搜索同义词设置失败: {}", e.toString());
            return Map.of();
        }
    }
}
