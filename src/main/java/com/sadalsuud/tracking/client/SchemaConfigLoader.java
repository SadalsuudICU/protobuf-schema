package com.sadalsuud.tracking.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.protobuf.ByteString;
import com.google.protobuf.Descriptors;
import com.google.protobuf.DynamicMessage;
import com.sadalsuud.tracking.schema.model.SchemaConfig;
import com.sadalsuud.tracking.schema.util.ProtoCompiler;
import lombok.extern.slf4j.Slf4j;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Schema 配置加载器
 * 用于客户端加载和使用 Schema 配置文件
 */
@Slf4j
public class SchemaConfigLoader {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final SchemaConfig config;
    private final Descriptors.Descriptor propertiesDescriptor;
    private final Map<String, Descriptors.Descriptor> packageDescriptors;

    /**
     * 从 JSON 文件加载配置
     */
    public static SchemaConfigLoader fromFile(String filePath) throws Exception {
        String json = new String(Files.readAllBytes(new File(filePath).toPath()));
        return fromJson(json);
    }

    /**
     * 从 JSON 字符串加载配置
     */
    public static SchemaConfigLoader fromJson(String json) throws Exception {
        SchemaConfig config = MAPPER.readValue(json, SchemaConfig.class);
        return new SchemaConfigLoader(config);
    }

    /**
     * 从服务器 API 加载配置
     */
    public static SchemaConfigLoader fromServer(String serverUrl, String eventCode,
                                                  String deviceType, int schemaVersion) throws Exception {
        // TODO: 实现从服务器获取配置的逻辑
        // String url = String.format("%s/api/schema/config?eventCode=%s&deviceType=%s&schemaVersion=%d",
        //     serverUrl, eventCode, deviceType, schemaVersion);
        // String json = HttpClient.get(url);
        // return fromJson(json);
        throw new UnsupportedOperationException("Not implemented yet");
    }

    private SchemaConfigLoader(SchemaConfig config) throws Exception {
        this.config = config;
        this.packageDescriptors = new HashMap<>();

        // 构建 Properties Descriptor
        this.propertiesDescriptor = buildDescriptor(
            config.getProperties().getMessageName(),
            config.getProperties().getFields()
        );

        // 构建 Packages Descriptors
        if (config.getPackages() != null) {
            for (SchemaConfig.PackageConfig pkg : config.getPackages()) {
                Descriptors.Descriptor descriptor = buildDescriptor(
                    pkg.getMessageName(),
                    pkg.getFields()
                );
                packageDescriptors.put(pkg.getPackageId(), descriptor);
            }
        }

        log.info("Schema config loaded: eventCode={}, deviceType={}, version={}",
            config.getEventCode(), config.getDeviceType(), config.getSchemaVersion());
    }

    /**
     * 根据字段列表构建 Descriptor
     */
    private Descriptors.Descriptor buildDescriptor(String messageName,
                                                     List<SchemaConfig.FieldConfig> fields) throws Exception {
        List<ProtoCompiler.FieldDef> fieldDefs = new java.util.ArrayList<>();

        for (SchemaConfig.FieldConfig field : fields) {
            ProtoCompiler.FieldDef fieldDef = new ProtoCompiler.FieldDef(field.getName(), field.getType());
            fieldDefs.add(fieldDef);
        }

        byte[] descriptorBytes = ProtoCompiler.generateSimpleDescriptor(messageName, fieldDefs);
        return ProtoCompiler.parseDescriptor(descriptorBytes, messageName);
    }

    /**
     * 构建 Properties 消息
     *
     * @param fieldValues 字段值 Map (字段名 -> 值)
     * @return Properties 消息的 ByteString
     */
    public ByteString buildProperties(Map<String, Object> fieldValues) throws Exception {
        DynamicMessage message = buildMessage(propertiesDescriptor, fieldValues);
        return message.toByteString();
    }

    /**
     * 构建 Package 消息
     *
     * @param packageId Package ID
     * @param fieldValues 字段值 Map (字段名 -> 值)
     * @return Package 消息的 ByteString
     */
    public ByteString buildPackage(String packageId, Map<String, Object> fieldValues) throws Exception {
        Descriptors.Descriptor descriptor = packageDescriptors.get(packageId);
        if (descriptor == null) {
            throw new IllegalArgumentException("Package not found: " + packageId);
        }

        DynamicMessage message = buildMessage(descriptor, fieldValues);
        return message.toByteString();
    }

    /**
     * 构建 DynamicMessage
     */
    private DynamicMessage buildMessage(Descriptors.Descriptor descriptor,
                                         Map<String, Object> fieldValues) throws Exception {
        DynamicMessage.Builder builder = DynamicMessage.newBuilder(descriptor);

        for (Map.Entry<String, Object> entry : fieldValues.entrySet()) {
            String fieldName = entry.getKey();
            Object value = entry.getValue();

            Descriptors.FieldDescriptor field = descriptor.findFieldByName(fieldName);
            if (field == null) {
                log.warn("Field not found in descriptor: {}", fieldName);
                continue;
            }

            // 设置字段值
            builder.setField(field, convertValue(field, value));
        }

        return builder.build();
    }

    /**
     * 转换字段值为 Protobuf 类型
     */
    private Object convertValue(Descriptors.FieldDescriptor field, Object value) {
        if (value == null) {
            return getDefaultValue(field);
        }

        switch (field.getType()) {
            case STRING:
                return value.toString();
            case INT32:
                return value instanceof Integer ? value : Integer.parseInt(value.toString());
            case INT64:
                return value instanceof Long ? value : Long.parseLong(value.toString());
            case DOUBLE:
                return value instanceof Double ? value : Double.parseDouble(value.toString());
            case FLOAT:
                return value instanceof Float ? value : Float.parseFloat(value.toString());
            case BOOL:
                return value instanceof Boolean ? value : Boolean.parseBoolean(value.toString());
            default:
                return value;
        }
    }

    /**
     * 获取字段默认值
     */
    private Object getDefaultValue(Descriptors.FieldDescriptor field) {
        switch (field.getType()) {
            case STRING:
                return "";
            case INT32:
                return 0;
            case INT64:
                return 0L;
            case DOUBLE:
                return 0.0;
            case FLOAT:
                return 0.0f;
            case BOOL:
                return false;
            default:
                return null;
        }
    }

    /**
     * 获取 Schema 配置信息
     */
    public SchemaConfig getConfig() {
        return config;
    }

    /**
     * 获取事件代码
     */
    public String getEventCode() {
        return config.getEventCode();
    }

    /**
     * 获取设备类型
     */
    public String getDeviceType() {
        return config.getDeviceType();
    }

    /**
     * 获取 Schema 版本
     */
    public int getSchemaVersion() {
        return config.getSchemaVersion();
    }

    /**
     * 获取所有 Package ID
     */
    public java.util.Set<String> getPackageIds() {
        return packageDescriptors.keySet();
    }

    /**
     * 验证字段值是否符合配置要求
     */
    public boolean validateField(String fieldName, Object value) {
        // Properties 字段验证
        for (SchemaConfig.FieldConfig field : config.getProperties().getFields()) {
            if (field.getName().equals(fieldName)) {
                return validateFieldValue(field, value);
            }
        }

        // Packages 字段验证
        if (config.getPackages() != null) {
            for (SchemaConfig.PackageConfig pkg : config.getPackages()) {
                for (SchemaConfig.FieldConfig field : pkg.getFields()) {
                    if (field.getName().equals(fieldName)) {
                        return validateFieldValue(field, value);
                    }
                }
            }
        }

        return false;
    }

    /**
     * 验证字段值
     */
    private boolean validateFieldValue(SchemaConfig.FieldConfig field, Object value) {
        // 必填字段检查
        if (field.isRequired() && value == null) {
            log.warn("Required field is null: {}", field.getName());
            return false;
        }

        if (value == null) {
            return true;
        }

        // 验证规则检查
        SchemaConfig.ValidationRule rule = field.getValidation();
        if (rule == null) {
            return true;
        }

        switch (field.getType()) {
            case "string":
                String strValue = value.toString();
                if (rule.getMaxLength() != null && strValue.length() > rule.getMaxLength()) {
                    log.warn("String length exceeds max: {} > {}", strValue.length(), rule.getMaxLength());
                    return false;
                }
                if (rule.getMinLength() != null && strValue.length() < rule.getMinLength()) {
                    log.warn("String length below min: {} < {}", strValue.length(), rule.getMinLength());
                    return false;
                }
                if (rule.getPattern() != null && !strValue.matches(rule.getPattern())) {
                    log.warn("String doesn't match pattern: {}", rule.getPattern());
                    return false;
                }
                break;

            case "int32":
            case "int64":
                long numValue = value instanceof Long ? (Long) value : Long.parseLong(value.toString());
                if (rule.getMaxValue() != null && numValue > rule.getMaxValue()) {
                    log.warn("Number exceeds max: {} > {}", numValue, rule.getMaxValue());
                    return false;
                }
                if (rule.getMinValue() != null && numValue < rule.getMinValue()) {
                    log.warn("Number below min: {} < {}", numValue, rule.getMinValue());
                    return false;
                }
                break;
        }

        return true;
    }
}
