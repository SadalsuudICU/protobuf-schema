package com.sadalsuud.tracking.client;

import com.google.protobuf.ByteString;
import com.sadalsuud.tracking.proto.generated.LogProto;

import java.io.IOException;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Collectors;

public class ClientSimulator {

    private final String serverUrl = "http://localhost:8080/upload/batch";

    private final Random random = new Random();

    private SchemaConfigLoader configLoader;

    // 模拟读取 H2 配置
    public List<LogProto.LogEvent> generateLogs(int count) {
        List<LogProto.LogEvent> list = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            LogProto.LogEvent event = LogProto.LogEvent.newBuilder()
                    .setCommon(LogProto.CommonFields.newBuilder()
                            .setEventCode("event_" + random.nextInt(100))
                            .setDeviceType(random.nextBoolean() ? "android" : "ios")
                            .setSchemaVersion(1)
                            .setChannel("channel_" + random.nextInt(5))
                            .setUid(UUID.randomUUID().toString())
                            .addPackageSelector("pkg1")
                            .build())
                    .setProperties(LogProto.Properties.newBuilder()
                            .setPayload(ByteString.copyFromUtf8("{\"price\": 123.45}"))
                            .build())
                    .build();
            list.add(event);
        }
        return list;
    }

    public void sendBatch(List<LogProto.LogEvent> logs) throws IOException {
        String body = logs.stream()
                .map(log -> Base64.getEncoder().encodeToString(log.toByteArray()))
                .collect(Collectors.joining(","));

        HttpURLConnection conn = (HttpURLConnection) new URL(serverUrl).openConnection();
        conn.setRequestMethod("POST");
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "text/plain");

        try (OutputStream os = conn.getOutputStream()) {
            os.write(body.getBytes(StandardCharsets.UTF_8));
        }

        int code = conn.getResponseCode();
        System.out.println("上传结果: " + code);
    }

    /**
     * 从配置文件加载 Schema 配置
     */
    public void loadConfig(String configFilePath) throws Exception {
        this.configLoader = SchemaConfigLoader.fromFile(configFilePath);
        System.out.println("Schema 配置已加载:");
        System.out.println("  事件代码: " + configLoader.getEventCode());
        System.out.println("  设备类型: " + configLoader.getDeviceType());
        System.out.println("  Schema 版本: " + configLoader.getSchemaVersion());
        if (!configLoader.getPackageIds().isEmpty()) {
            System.out.println("  Packages: " + configLoader.getPackageIds());
        }
    }

    /**
     * 使用配置文件生成日志
     * 演示如何根据 Schema 配置构建 Properties 和 Packages
     */
    public List<LogProto.LogEvent> generateLogsFromConfig(int count) throws Exception {
        if (configLoader == null) {
            throw new IllegalStateException("请先调用 loadConfig() 加载配置文件");
        }

        List<LogProto.LogEvent> list = new ArrayList<>();

        for (int i = 0; i < count; i++) {
            // 构建 Properties 字段值
            Map<String, Object> propertiesData = new HashMap<>();
            propertiesData.put("page_url", "https://example.com/page" + random.nextInt(100));
            propertiesData.put("page_title", "Page Title " + random.nextInt(100));
            propertiesData.put("duration", random.nextInt(10000));

            ByteString propertiesPayload = configLoader.buildProperties(propertiesData);

            // 构建 LogEvent
            LogProto.LogEvent.Builder eventBuilder = LogProto.LogEvent.newBuilder()
                    .setCommon(LogProto.CommonFields.newBuilder()
                            .setEventCode(configLoader.getEventCode())
                            .setDeviceType(configLoader.getDeviceType())
                            .setSchemaVersion(configLoader.getSchemaVersion())
                            .setChannel("channel_" + random.nextInt(5))
                            .setUid(UUID.randomUUID().toString())
                            .build())
                    .setProperties(LogProto.Properties.newBuilder()
                            .setPayload(propertiesPayload)
                            .build());

            // 构建 Packages（如果配置中有定义）
            for (String packageId : configLoader.getPackageIds()) {
                Map<String, Object> packageData = generatePackageData(packageId);
                ByteString packagePayload = configLoader.buildPackage(packageId, packageData);

                eventBuilder.addPackages(LogProto.Package.newBuilder()
                        .setPackageId(packageId)
                        .setPayload(packagePayload)
                        .build());
            }

            list.add(eventBuilder.build());
        }

        return list;
    }

    /**
     * 根据 Package ID 生成测试数据
     */
    private Map<String, Object> generatePackageData(String packageId) {
        Map<String, Object> data = new HashMap<>();

        switch (packageId) {
            case "user_info":
                data.put("user_id", "user_" + random.nextInt(10000));
                data.put("user_level", random.nextInt(100));
                break;

            case "device_info":
                data.put("device_model", "Model-" + random.nextInt(50));
                data.put("os_version", "Android " + (8 + random.nextInt(6)) + ".0");
                break;

            default:
                // 默认生成一些通用字段
                data.put("field1", "value_" + random.nextInt(100));
                data.put("field2", random.nextInt(1000));
                break;
        }

        return data;
    }

    /**
     * 示例：基于配置验证字段值
     */
    public void validateFieldExample() {
        if (configLoader == null) {
            System.out.println("请先加载配置文件");
            return;
        }

        System.out.println("\n字段验证示例:");

        // 验证 properties 字段
        boolean valid1 = configLoader.validateField("page_url", "https://example.com");
        System.out.println("page_url 验证结果: " + (valid1 ? "通过" : "失败"));

        boolean valid2 = configLoader.validateField("duration", 5000L);
        System.out.println("duration 验证结果: " + (valid2 ? "通过" : "失败"));

        // 验证必填字段
        boolean valid3 = configLoader.validateField("page_url", null);
        System.out.println("page_url=null 验证结果: " + (valid3 ? "通过" : "失败"));
    }

    public static void main(String[] args) throws Exception {
        ClientSimulator client = new ClientSimulator();

        // 方式1: 传统方式（硬编码）
        System.out.println("=== 方式1: 传统方式 ===");
        List<LogProto.LogEvent> logs1 = client.generateLogs(10);
        System.out.println("生成了 " + logs1.size() + " 条日志（传统方式）");

        // 方式2: 使用配置文件（推荐）
        System.out.println("\n=== 方式2: 使用配置文件 ===");
        try {
            // 加载配置文件
            client.loadConfig("schema-config-example.json");

            // 验证字段示例
            client.validateFieldExample();

            // 生成日志
            List<LogProto.LogEvent> logs2 = client.generateLogsFromConfig(10);
            System.out.println("\n生成了 " + logs2.size() + " 条日志（配置文件方式）");

            // 可选：上传到服务器
            // client.sendBatch(logs2);
        } catch (Exception e) {
            System.err.println("配置文件方式失败: " + e.getMessage());
            System.err.println("请确保 schema-config-example.json 文件存在于项目根目录");
        }
    }
}
