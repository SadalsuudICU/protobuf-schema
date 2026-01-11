package com.sadalsuud.tracking.benchmark;

import com.google.protobuf.ByteString;
import com.google.protobuf.DynamicMessage;
import com.sadalsuud.tracking.proto.generated.LogProto;
import com.sadalsuud.tracking.schema.cache.SchemaHolder;
import com.sadalsuud.tracking.schema.cache.SchemaKey;
import com.sadalsuud.tracking.schema.db.SchemaMetaEntity;
import com.sadalsuud.tracking.schema.db.SchemaMetaRepository;
import com.sadalsuud.tracking.schema.runtime.DescriptorBuilder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.LockSupport;

/**
 * 性能压测工具
 * 模拟高并发场景，测试系统性能
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "benchmark.enabled", havingValue = "true")
public class BenchmarkRunner implements CommandLineRunner {

    private final SchemaMetaRepository metaRepo;
    private final DescriptorBuilder descriptorBuilder;

    private final RestTemplate restTemplate = new RestTemplate();
    private final Random random = new Random();

    @Override
    public void run(String... args) throws Exception {
        log.info("========================================");
        log.info("Starting Performance Benchmark");
        log.info("========================================");

        // 等待服务启动
        Thread.sleep(5000);

        // 准备测试数据
        List<byte[]> testData = prepareTestData(100);

        // 预热
        warmup(testData);

        // 压测场景
        runBenchmark("300 QPS", 300, 60, testData);
        runBenchmark("500 QPS", 500, 60, testData);
        runBenchmark("800 QPS", 800, 60, testData);
        runBenchmark("1000 QPS", 1000, 60, testData);

        log.info("========================================");
        log.info("Benchmark Completed");
        log.info("========================================");
    }

    /**
     * 准备测试数据
     */
    private List<byte[]> prepareTestData(int count) throws Exception {
        log.info("Preparing test data: {} samples", count);

        List<SchemaMetaEntity> schemas = metaRepo.findAll();
        if (schemas.isEmpty()) {
            throw new IllegalStateException("No schemas found in database");
        }

        List<byte[]> testData = new ArrayList<>();

        for (int i = 0; i < count; i++) {
            SchemaMetaEntity meta = schemas.get(i % schemas.size());

            SchemaKey key = new SchemaKey(
                    meta.getEventCode(),
                    meta.getDeviceType(),
                    meta.getSchemaVersion()
            );

            SchemaHolder schema = descriptorBuilder.load(key);

            // 生成随机数据
            DynamicMessage.Builder propsBuilder = DynamicMessage.newBuilder(schema.getPropertiesDescriptor());

            schema.getPropertiesDescriptor().getFields().forEach(field -> {
                switch (field.getType()) {
                    case STRING:
                        propsBuilder.setField(field, "test_value_" + random.nextInt(1000));
                        break;
                    case INT32:
                    case INT64:
                        propsBuilder.setField(field, random.nextInt(10000));
                        break;
                    case DOUBLE:
                    case FLOAT:
                        propsBuilder.setField(field, random.nextDouble() * 100);
                        break;
                    case BOOL:
                        propsBuilder.setField(field, random.nextBoolean());
                        break;
                }
            });

            DynamicMessage props = propsBuilder.build();

            // 构建 LogEvent
            LogProto.LogEvent event = LogProto.LogEvent.newBuilder()
                    .setCommon(LogProto.CommonFields.newBuilder()
                            .setChannel("test")
                            .setEventCode(meta.getEventCode())
                            .setDeviceType(meta.getDeviceType())
                            .setSchemaVersion(meta.getSchemaVersion())
                            .setOs("Android")
                            .setDeviceId("device_" + i)
                            .setUid("user_" + i)
                            .setAppId("app_test")
                            .setAppVersion("1.0.0")
                            .build())
                    .setProperties(LogProto.Properties.newBuilder()
                            .setPayload(ByteString.copyFrom(props.toByteArray()))
                            .build())
                    .build();

            testData.add(event.toByteArray());
        }

        log.info("Test data prepared: {} samples", testData.size());
        return testData;
    }

    /**
     * 预热
     */
    private void warmup(List<byte[]> testData) {
        log.info("Warming up...");

        for (int i = 0; i < 100; i++) {
            try {
                sendRequest(testData.get(i % testData.size()));
            } catch (Exception e) {
                // 忽略预热错误
            }
        }

        log.info("Warmup completed");
    }

    /**
     * 运行压测
     */
    private void runBenchmark(String name, int targetQps, int durationSeconds, List<byte[]> testData) {
        log.info("========================================");
        log.info("Running benchmark: {}", name);
        log.info("Target QPS: {}, Duration: {}s", targetQps, durationSeconds);
        log.info("========================================");

        AtomicLong successCount = new AtomicLong(0);
        AtomicLong errorCount = new AtomicLong(0);
        AtomicLong totalLatency = new AtomicLong(0);
        ConcurrentHashMap<Long, Long> latencyDistribution = new ConcurrentHashMap<>();

        // 计算每秒需要发送的请求数
        int threadCount = Math.min(targetQps / 10, 50);
        long intervalNanos = TimeUnit.SECONDS.toNanos(1) / targetQps;

        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);

        long startTime = System.currentTimeMillis();
        long endTime = startTime + TimeUnit.SECONDS.toMillis(durationSeconds);

        // 定时发送请求
        for (int i = 0; i < threadCount; i++) {
            final int threadId = i;
            executor.submit(() -> {
                long nextSendTime = System.nanoTime();

                while (System.currentTimeMillis() < endTime) {
                    try {
                        // 控制发送速率
                        long now = System.nanoTime();
                        if (now < nextSendTime) {
                            LockSupport.parkNanos(nextSendTime - now);
                        }

                        nextSendTime += intervalNanos * threadCount;

                        // 发送请求
                        byte[] data = testData.get(random.nextInt(testData.size()));
                        long reqStart = System.nanoTime();

                        sendRequest(data);

                        long latency = (System.nanoTime() - reqStart) / 1_000_000; // ms
                        successCount.incrementAndGet();
                        totalLatency.addAndGet(latency);

                        // 记录延迟分布
                        long bucket = (latency / 10) * 10; // 10ms 为一个桶
                        latencyDistribution.merge(bucket, 1L, Long::sum);

                    } catch (Exception e) {
                        errorCount.incrementAndGet();
                    }
                }
            });
        }

        // 定时打印统计
        scheduler.scheduleAtFixedRate(() -> {
            long elapsed = (System.currentTimeMillis() - startTime) / 1000;
            long success = successCount.get();
            long errors = errorCount.get();
            long avgLatency = success > 0 ? totalLatency.get() / success : 0;

            log.info("[{}s] Success: {}, Errors: {}, Avg Latency: {}ms, QPS: {}",
                    elapsed, success, errors, avgLatency, success / Math.max(elapsed, 1));
        }, 5, 5, TimeUnit.SECONDS);

        // 等待完成
        executor.shutdown();
        try {
            executor.awaitTermination(durationSeconds + 10, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        scheduler.shutdown();

        // 打印最终统计
        long totalRequests = successCount.get() + errorCount.get();
        long actualDuration = (System.currentTimeMillis() - startTime) / 1000;
        double actualQps = (double) successCount.get() / actualDuration;
        double errorRate = (double) errorCount.get() / totalRequests * 100;
        long avgLatency = successCount.get() > 0 ? totalLatency.get() / successCount.get() : 0;

        log.info("========================================");
        log.info("Benchmark Results: {}", name);
        log.info("========================================");
        log.info("Total Requests: {}", totalRequests);
        log.info("Success: {}", successCount.get());
        log.info("Errors: {} ({:.2f}%)", errorCount.get(), errorRate);
        log.info("Actual QPS: {:.2f}", actualQps);
        log.info("Avg Latency: {}ms", avgLatency);

        // 打印延迟分布
        log.info("Latency Distribution:");
        latencyDistribution.entrySet().stream()
                .sorted(java.util.Map.Entry.comparingByKey())
                .forEach(entry -> {
                    long bucket = entry.getKey();
                    long count = entry.getValue();
                    double percent = (double) count / successCount.get() * 100;
                    log.info("  {}-{}ms: {} ({:.2f}%)", bucket, bucket + 10, count, percent);
                });

        log.info("========================================\n");
    }

    /**
     * 发送 HTTP 请求
     */
    private void sendRequest(byte[] data) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);

        HttpEntity<byte[]> request = new HttpEntity<>(data, headers);

        restTemplate.postForObject(
                "http://localhost:8080/upload",
                request,
                String.class
        );
    }
}
