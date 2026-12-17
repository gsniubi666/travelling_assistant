package com.gaoshang.travelling_assistant.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 自定义线程池配置（核心对话流与后台摘要压缩隔离）
 */
@Configuration
public class ThreadPoolConfig {
    /**
     * 核心 AI 流式对话线程池（IO 密集型）
     * 拒绝策略使用 AbortPolicy：满载时抛出 RejectedExecutionException，由业务层返回友好提示，
     * 绝不使用 CallerRunsPolicy，避免阻塞 Tomcat HTTP 请求线程。
     */
    @Bean(name = "chatExecutor", destroyMethod = "shutdown")
    public ThreadPoolExecutor chatExecutor() {
        int cpuCores = Runtime.getRuntime().availableProcessors();
        int corePoolSize = Math.max(8, cpuCores * 2);
        int maxPoolSize = Math.max(20, cpuCores * 4);

        return new ThreadPoolExecutor(
                corePoolSize,
                maxPoolSize,
                60L,
                TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(50),
                namedThreadFactory("chat-sse-"),
                new ThreadPoolExecutor.AbortPolicy()
        );
    }

    /**
     * 后台增量摘要压缩线程池（非核心链路）
     * 拒绝策略使用 DiscardPolicy：高负载时直接静默丢弃本次压缩，优先保障主对话稳定。主次业务线程池隔离”
     */
    @Bean(name = "summaryExecutor", destroyMethod = "shutdown")
    public ThreadPoolExecutor summaryExecutor() {
        return new ThreadPoolExecutor(
                2,
                5,
                60L,
                TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(100),
                namedThreadFactory("summary-compress-"),
                new ThreadPoolExecutor.DiscardPolicy()
        );
    }

    /**
     * 自定义线程工厂：给线程起业务名字，方便排查日志和堆栈
     */
    private ThreadFactory namedThreadFactory(String prefix) {
        AtomicInteger counter = new AtomicInteger(1);
        return runnable -> {
            Thread thread = new Thread(runnable);
            thread.setName(prefix + counter.getAndIncrement());
            thread.setDaemon(false);
            return thread;
        };
    }
}
