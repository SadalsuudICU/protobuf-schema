package com.sadalsuud.tracking.gateway;

import com.google.protobuf.ByteString;
import com.google.protobuf.CodedInputStream;
import com.google.protobuf.Descriptors;
import com.google.protobuf.DynamicMessage;
import com.sadalsuud.tracking.proto.generated.LogProto;
import com.sadalsuud.tracking.schema.cache.SchemaCache;
import com.sadalsuud.tracking.schema.cache.SchemaHolder;
import com.sadalsuud.tracking.schema.cache.SchemaKey;
import com.sadalsuud.tracking.schema.util.ProtoJsonUtil;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 上传服务 - 高性能版本
 * 优化点:
 * 1. 使用 CodedInputStream 零拷贝解析
 * 2. 复用 SchemaKey 对象
 * 3. 减少 Map 分配
 * 4. 添加性能监控
 */
@Slf4j
@Service
public class UploadService {

    private final SchemaCache schemaCache;
    private final Timer parseTimer;
    private final Timer dynamicParseTimer;
    private final Counter errorCounter;

    // 线程本地缓存，避免重复创建 SchemaKey
    private static final ThreadLocal<SchemaKey> KEY_CACHE = ThreadLocal.withInitial(SchemaKey::new);

    public UploadService(SchemaCache schemaCache, MeterRegistry registry) {
        this.schemaCache = schemaCache;
        this.parseTimer = Timer.builder("upload.parse.time")
                .description("LogEvent parse time")
                .register(registry);
        this.dynamicParseTimer = Timer.builder("upload.dynamic.parse.time")
                .description("DynamicMessage parse time")
                .register(registry);
        this.errorCounter = Counter.builder("upload.error.count")
                .description("Upload error count")
                .register(registry);
    }

    /**
     * 处理单条日志
     * @param bytes protobuf 二进制数据
     * @return 解析后的 Map
     */
    public Map<String, Object> handle(byte[] bytes) throws Exception {
        try {
            return parseTimer.record(() -> {
                try {
                    return handleInternal(bytes);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });
        } catch (Exception e) {
            errorCounter.increment();
            throw e;
        }
    }

    private Map<String, Object> handleInternal(byte[] bytes) throws Exception {
        // 使用 CodedInputStream 零拷贝解析
        CodedInputStream input = CodedInputStream.newInstance(bytes);
        input.setSizeLimit(Integer.MAX_VALUE); // 避免大消息限制

        LogProto.LogEvent event = LogProto.LogEvent.parseFrom(input);
        LogProto.CommonFields c = event.getCommon();

        // 复用 SchemaKey 对象
        SchemaKey key = KEY_CACHE.get();
        key.setEventCode(c.getEventCode());
        key.setDeviceType(c.getDeviceType());
        key.setSchemaVersion(c.getSchemaVersion());

        SchemaHolder schema = schemaCache.get(key);

        // 动态解析 properties
        ByteString propertiesPayload = event.getProperties().getPayload();
        Map<String, Object> propertiesMap;

        if (propertiesPayload.isEmpty()) {
            propertiesMap = new HashMap<>();
        } else {
            DynamicMessage props = dynamicParseTimer.record(() -> {
                try {
                    return DynamicMessage.parseFrom(
                            schema.getPropertiesDescriptor(),
                            propertiesPayload
                    );
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });
            propertiesMap = ProtoJsonUtil.toMap(props);
        }

        // 动态解析 packages
        List<Map<String, Object>> packagesList = new ArrayList<>();
        if (event.getPackagesCount() > 0) {
            for (LogProto.Package pkg : event.getPackagesList()) {
                String packageId = pkg.getPackageId();
                ByteString packagePayload = pkg.getPayload();

                // 从 schema 中获取对应的 package descriptor
                Descriptors.Descriptor packageDescriptor = schema.getPackageDescriptors().get(packageId);

                if (packageDescriptor == null) {
                    log.warn("Package descriptor not found for packageId: {}, skipping", packageId);
                    continue;
                }

                if (packagePayload.isEmpty()) {
                    log.debug("Empty payload for packageId: {}, skipping", packageId);
                    continue;
                }

                try {
                    DynamicMessage packageMsg = DynamicMessage.parseFrom(packageDescriptor, packagePayload);
                    Map<String, Object> packageData = ProtoJsonUtil.toMap(packageMsg);

                    // 将 package 数据包装为对象，包含 package_id 和实际数据
                    Map<String, Object> packageItem = new HashMap<>();
                    packageItem.put("package_id", packageId);
                    packageItem.put("data", packageData);

                    packagesList.add(packageItem);
                } catch (Exception e) {
                    log.error("Failed to parse package: {}", packageId, e);
                }
            }
        }

        // 构建结果
        Map<String, Object> result = new HashMap<>(3);
        result.put("common", c);
        result.put("properties", propertiesMap);
        result.put("packages", packagesList);

        return result;
    }

}

