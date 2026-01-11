package com.sadalsuud.tracking.monitor;

import com.github.benmanes.caffeine.cache.stats.CacheStats;
import com.sadalsuud.tracking.schema.cache.SchemaCache;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.MemoryUsage;
import java.util.HashMap;
import java.util.Map;

/**
 * 性能监控端点
 * 提供实时性能指标查询
 */
@RestController
@RequestMapping("/monitor")
@RequiredArgsConstructor
public class PerformanceMonitor {

    private final SchemaCache schemaCache;

    /**
     * 获取所有性能指标
     */
    @GetMapping("/metrics")
    public Map<String, Object> getMetrics() {
        Map<String, Object> metrics = new HashMap<>();

        // JVM 内存
        metrics.put("memory", getMemoryMetrics());

        // GC 统计
        metrics.put("gc", getGcMetrics());

        // 缓存统计
        metrics.put("cache", getCacheMetrics());

        // 线程统计
        metrics.put("threads", getThreadMetrics());

        return metrics;
    }

    /**
     * 内存指标
     */
    @GetMapping("/memory")
    public Map<String, Object> getMemoryMetrics() {
        MemoryMXBean memoryBean = ManagementFactory.getMemoryMXBean();
        MemoryUsage heapUsage = memoryBean.getHeapMemoryUsage();
        MemoryUsage nonHeapUsage = memoryBean.getNonHeapMemoryUsage();

        Map<String, Object> memory = new HashMap<>();

        Map<String, Object> heap = new HashMap<>();
        heap.put("init", formatBytes(heapUsage.getInit()));
        heap.put("used", formatBytes(heapUsage.getUsed()));
        heap.put("committed", formatBytes(heapUsage.getCommitted()));
        heap.put("max", formatBytes(heapUsage.getMax()));
        heap.put("usagePercent", String.format("%.2f%%",
                (double) heapUsage.getUsed() / heapUsage.getMax() * 100));

        Map<String, Object> nonHeap = new HashMap<>();
        nonHeap.put("init", formatBytes(nonHeapUsage.getInit()));
        nonHeap.put("used", formatBytes(nonHeapUsage.getUsed()));
        nonHeap.put("committed", formatBytes(nonHeapUsage.getCommitted()));
        nonHeap.put("max", formatBytes(nonHeapUsage.getMax()));

        memory.put("heap", heap);
        memory.put("nonHeap", nonHeap);

        return memory;
    }

    /**
     * GC 指标
     */
    @GetMapping("/gc")
    public Map<String, Object> getGcMetrics() {
        Map<String, Object> gc = new HashMap<>();

        for (GarbageCollectorMXBean gcBean : ManagementFactory.getGarbageCollectorMXBeans()) {
            Map<String, Object> gcInfo = new HashMap<>();
            gcInfo.put("count", gcBean.getCollectionCount());
            gcInfo.put("time", gcBean.getCollectionTime() + "ms");

            gc.put(gcBean.getName(), gcInfo);
        }

        return gc;
    }

    /**
     * 缓存指标
     */
    @GetMapping("/cache")
    public Map<String, Object> getCacheMetrics() {
        CacheStats stats = schemaCache.getStats();

        Map<String, Object> cache = new HashMap<>();
        cache.put("hitCount", stats.hitCount());
        cache.put("missCount", stats.missCount());
        cache.put("hitRate", String.format("%.2f%%", stats.hitRate() * 100));
        cache.put("loadSuccessCount", stats.loadSuccessCount());
        cache.put("loadFailureCount", stats.loadFailureCount());
        cache.put("totalLoadTime", stats.totalLoadTime() / 1_000_000 + "ms");
        cache.put("averageLoadPenalty", stats.averageLoadPenalty() / 1_000_000 + "ms");
        cache.put("evictionCount", stats.evictionCount());

        return cache;
    }

    /**
     * 线程指标
     */
    @GetMapping("/threads")
    public Map<String, Object> getThreadMetrics() {
        Map<String, Object> threads = new HashMap<>();
        threads.put("count", Thread.activeCount());
        threads.put("peakCount", ManagementFactory.getThreadMXBean().getPeakThreadCount());
        threads.put("daemonCount", ManagementFactory.getThreadMXBean().getDaemonThreadCount());
        threads.put("totalStarted", ManagementFactory.getThreadMXBean().getTotalStartedThreadCount());

        return threads;
    }

    /**
     * 健康检查
     */
    @GetMapping("/health")
    public Map<String, Object> health() {
        Map<String, Object> health = new HashMap<>();

        MemoryUsage heapUsage = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
        double heapUsagePercent = (double) heapUsage.getUsed() / heapUsage.getMax();

        CacheStats cacheStats = schemaCache.getStats();
        double cacheHitRate = cacheStats.hitRate();

        // 健康状态判断
        boolean healthy = heapUsagePercent < 0.85 && cacheHitRate > 0.8;

        health.put("status", healthy ? "UP" : "DEGRADED");
        health.put("heapUsagePercent", String.format("%.2f%%", heapUsagePercent * 100));
        health.put("cacheHitRate", String.format("%.2f%%", cacheHitRate * 100));

        if (!healthy) {
            health.put("warnings", getWarnings(heapUsagePercent, cacheHitRate));
        }

        return health;
    }

    private String[] getWarnings(double heapUsagePercent, double cacheHitRate) {
        java.util.List<String> warnings = new java.util.ArrayList<>();

        if (heapUsagePercent > 0.85) {
            warnings.add("High heap usage: " + String.format("%.2f%%", heapUsagePercent * 100));
        }

        if (cacheHitRate < 0.8) {
            warnings.add("Low cache hit rate: " + String.format("%.2f%%", cacheHitRate * 100));
        }

        return warnings.toArray(new String[0]);
    }

    private String formatBytes(long bytes) {
        if (bytes < 0) {
            return "N/A";
        }

        if (bytes < 1024) {
            return bytes + "B";
        } else if (bytes < 1024 * 1024) {
            return String.format("%.2fKB", bytes / 1024.0);
        } else if (bytes < 1024 * 1024 * 1024) {
            return String.format("%.2fMB", bytes / (1024.0 * 1024));
        } else {
            return String.format("%.2fGB", bytes / (1024.0 * 1024 * 1024));
        }
    }
}
