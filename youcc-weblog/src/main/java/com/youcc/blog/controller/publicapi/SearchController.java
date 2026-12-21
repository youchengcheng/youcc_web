package com.youcc.blog.controller.publicapi;

import com.youcc.blog.common.Result;
import com.youcc.blog.common.constant.RedisKeyConstants;
import com.youcc.blog.dto.response.HotKeywordDto;
import com.youcc.blog.dto.response.SearchEngine;
import com.youcc.blog.dto.response.SearchResultDto;
import com.youcc.blog.dto.response.SearchSuggestDto;
import com.youcc.blog.security.ClientIpUtils;
import com.youcc.blog.security.RateLimiter;
import com.youcc.blog.service.SearchService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.List;

/**
 * 公开搜索接口（API.md 第 6 章）。匿名可访问。
 */
@Slf4j
@RestController
@RequestMapping("/api/search")
public class SearchController {

    /** 搜索限流：30 次/分钟（含联想） */
    private static final int RATE_LIMIT_PER_MINUTE = 30;

    @Resource
    private SearchService searchService;

    @Resource
    private RateLimiter rateLimiter;

    /**
     * 搜索文章。
     */
    @GetMapping
    public ResponseEntity<Result<SearchResultDto>> search(
            @RequestParam String keyword,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String tag,
            @RequestParam(required = false) Integer year,
            @RequestParam(defaultValue = "relevance") String sort,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            HttpServletRequest httpServletRequest) {
        // 按 IP 限流：30 次/分钟（失败抛 42901）
        rateLimit(httpServletRequest);
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 50);
        SearchResultDto result = searchService.search(keyword, category, tag, year, sort, safePage, safeSize);
        String engine = Boolean.TRUE.equals(result.getDegraded()) ? SearchEngine.MYSQL_DEGRADED : SearchEngine.MEILI;
        return ResponseEntity.ok()
                .header("X-Search-Engine", engine)
                .body(Result.ok(result));
    }

    /**
     * 搜索联想。
     */
    @GetMapping("/suggest")
    public ResponseEntity<Result<SearchSuggestDto>> suggest(@RequestParam String q,
                                                            HttpServletRequest httpServletRequest) {
        rateLimit(httpServletRequest);
        return ResponseEntity.ok()
                .header("X-Search-Engine", SearchEngine.MEILI)
                .body(Result.ok(searchService.suggest(q)));
    }

    /**
     * 热门搜索词。
     */
    @GetMapping("/hot")
    public Result<List<HotKeywordDto>> hot(@RequestParam(defaultValue = "7") int days,
                                           @RequestParam(defaultValue = "10") int limit) {
        return Result.ok(searchService.hotKeywords(days, limit));
    }

    /**
     * 按客户端 IP 限流（30 次/分钟）。
     */
    private void rateLimit(HttpServletRequest httpServletRequest) {
        String clientIp = ClientIpUtils.getClientIp(httpServletRequest);
        rateLimiter.acquire(RedisKeyConstants.buildKey(RedisKeyConstants.SEARCH_RATE_PREFIX, clientIp),
                RATE_LIMIT_PER_MINUTE, Duration.ofMinutes(1));
    }
}
