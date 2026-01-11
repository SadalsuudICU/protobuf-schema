package com.sadalsuud.tracking.schema.cache;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.stats.CacheStats;
import com.sadalsuud.tracking.schema.db.SchemaMetaEntity;
import com.sadalsuud.tracking.schema.db.SchemaMetaRepository;
import com.sadalsuud.tracking.schema.runtime.DescriptorBuilder;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.cache.CaffeineCacheMetrics;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Schema 缓存 - 高性能版本
 * 优化点:
 * 1. 可配置的缓存大小和过期时间
 * 2. 启动时预热热点 schema
 * 3. 集成 Micrometer 监控
 * 4. 记录缓存统计信息
 */
@Slf4j
@Component
public class SchemaCache {

    private final DescriptorBuilder loader;
    private final SchemaMetaRepository metaRepo;
    private final MeterRegistry meterRegistry;

    @Value("${schema.cache.max-size:5000}")
    private int maxSize;

    @Value("${schema.cache.expire-minutes:60}")
    private int expireMinutes;

    @Value("${schema.cache.warmup:true}")
    private boolean enableWarmup;

    private Cache<SchemaKey, SchemaHolder> cache;

    public SchemaCache(DescriptorBuilder loader,
                       SchemaMetaRepository metaRepo,
                       MeterRegistry meterRegistry) {
        this.loader = loader;
        this.metaRepo = metaRepo;
        this.meterRegistry = meterRegistry;
    }

    @PostConstruct
    public void init() {
        // 构建缓存
        cache = Caffeine.newBuilder()
                .maximumSize(maxSize)
                .expireAfterAccess(expireMinutes, TimeUnit.MINUTES)
                .recordStats() // 启用统计
                .build();

        // 注册 Micrometer 监控
        CaffeineCacheMetrics.monitor(meterRegistry, cache, "schema-cache");

        log.info("SchemaCache initialized: maxSize={}, expireMinutes=, warmup={}",
                maxSize, expireMinutes, enableWarmup);

        // 预热
        if (enableWarmup) {
            warmup();
        }
    }

    /**
     * 获取 Schema，自动加载
     */
    public SchemaHolder get(SchemaKey key) {
        return cache.get(key, k -> {
            try {
                log.debug("Loading schema: {}", k);
                return loader.load(k);
            } catch (Exception e) {
                log.error("Failed to load schema: {}", k, e);
                throw new RuntimeException("Failed to load schema: " + k, e);
            }
        });
    }

    /**
     * 预热缓存 - 加载最近使用的 schema
     */
    private void warmup() {
        try {
            log.info("Starting schema cache warmup...");
            long start = System.currentTimeMillis();

            // 查询所有启用的 schema
            List<SchemaMetaEntity> schemas = metaRepo.findAll();

            int loaded = 0;
            int failed = 0;

            for (SchemaMetaEntity meta : schemas) {
                try {
                    SchemaKey key = new SchemaKey(
                            meta.getEventCode(),
                            meta.getDeviceType(),
                            meta.getSchemaVersion()
                    );

                    // 预加载到缓存
                    get(key);
                    loaded++;

                    // 限制预热数量，避免启动过慢
                    if (loaded >= 100) {
                        log.info("Warmup limit reached, stopping at {} schemas", loaded);
                        break;
                    }

                } catch (Exception e) {
                    failed++;
                    log.warn("Failed to warmup schema: {}/{}/{}",
                            meta.getEventCode(), meta.getDeviceType(), meta.getSchemaVersion(), e);
                }
            }

            long elapsed = System.currentTimeMillis() - start;
            log.info("Schema cache warmup completed: loaded={}, failed={}, elapsed={}ms",
                    loaded, failed, elapsed);

        } catch (Exception e) {
            log.error("Schema cache warmup failed", e);
        }
    }

    /**
     * 获取缓存统计信息
     */
    public CacheStats getStats() {
        return cache.stats();
    }

    /**
     * 清空缓存
     */
    public void clear() {
        cache.invalidateAll();
        log.info("Schema cache cleared");
    }

    /**
     * 移除指定 schema
     */
    public void invalidate(SchemaKey key) {
        cache.invalidate(key);
        log.info("Schema invalidated: {}", key);
    }
}

