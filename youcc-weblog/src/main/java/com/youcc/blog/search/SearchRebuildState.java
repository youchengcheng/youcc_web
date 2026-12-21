package com.youcc.blog.search;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 全量重建进度状态（进程内）。重建任务为单例异步执行，用原子变量记录进度供后台查询。
 */
@Slf4j
@Component
public class SearchRebuildState {

    /** 是否进行中 */
    private final AtomicBoolean running = new AtomicBoolean(false);

    /** 已处理数量 */
    private final AtomicInteger processed = new AtomicInteger(0);

    /** 总数量 */
    private final AtomicInteger total = new AtomicInteger(0);

    /** 开始时间（epoch 毫秒） */
    private final AtomicReference<Long> startedAt = new AtomicReference<>();

    /** 完成时间（epoch 毫秒），未完成或失败时为 null */
    private final AtomicReference<Long> finishedAt = new AtomicReference<>();

    /** 错误信息 */
    private final AtomicReference<String> error = new AtomicReference<>();

    /**
     * 尝试开始一次重建：成功返回 true，已有任务进行中返回 false。
     */
    public boolean tryStart() {
        if (!running.compareAndSet(false, true)) {
            return false;
        }
        processed.set(0);
        total.set(0);
        startedAt.set(System.currentTimeMillis());
        finishedAt.set(null);
        error.set(null);
        return true;
    }

    /** 设置总数 */
    public void setTotal(int value) {
        total.set(value);
    }

    /** 设置已处理数量 */
    public void setProcessed(int value) {
        processed.set(value);
    }

    /** 标记成功完成 */
    public void finishSuccess() {
        finishedAt.set(System.currentTimeMillis());
        running.set(false);
    }

    /** 标记失败 */
    public void finishError(String message) {
        error.set(message);
        finishedAt.set(System.currentTimeMillis());
        running.set(false);
    }

    public boolean isRunning() {
        return running.get();
    }

    public int getProcessed() {
        return processed.get();
    }

    public int getTotal() {
        return total.get();
    }

    public Long getStartedAt() {
        return startedAt.get();
    }

    public Long getFinishedAt() {
        return finishedAt.get();
    }

    public String getError() {
        return error.get();
    }
}
