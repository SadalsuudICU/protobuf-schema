package com.sadalsuud.tracking.schema.util;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.google.protobuf.Descriptors;
import com.sadalsuud.tracking.schema.db.SchemaMetaEntity;
import com.sadalsuud.tracking.schema.db.SchemaPackageEntity;
import com.sadalsuud.tracking.schema.model.SchemaConfig;

import java.util.ArrayList;
import java.util.List;

/**
 * Schema 配置导出工具
 * 将数据库中的 Schema 导出为客户端可用的 JSON 配置
 */
public class SchemaConfigExporter {

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .enable(SerializationFeature.INDENT_OUTPUT);

    /**
     * 导出 Schema 配置为 JSON
     */
    public static String exportToJson(SchemaMetaEntity meta,
                                       Descriptors.Descriptor propertiesDescriptor,
                                       List<SchemaPackageEntity> packages) throws Exception {
        SchemaConfig config = new SchemaConfig();

        // 基本信息
        config.setEventCode(meta.getEventCode());
        config.setDeviceType(meta.getDeviceType());
        config.setSchemaVersion(meta.getSchemaVersion());
        config.setDescription("Event: " + meta.getEventCode() + " for " + meta.getDeviceType());

        // Properties 配置
        SchemaConfig.MessageConfig propertiesConfig = new SchemaConfig.MessageConfig();
        propertiesConfig.setMessageName(meta.getPropertiesMessage());
        propertiesConfig.setFields(convertFields(propertiesDescriptor));
        config.setProperties(propertiesConfig);

        // Packages 配置
        if (packages != null && !packages.isEmpty()) {
            List<SchemaConfig.PackageConfig> packageConfigs = new ArrayList<>();
            for (SchemaPackageEntity pkg : packages) {
                SchemaConfig.PackageConfig pkgConfig = new SchemaConfig.PackageConfig();
                pkgConfig.setPackageId(pkg.getPackageId());
                pkgConfig.setMessageName(pkg.getMessageName());
                pkgConfig.setDescription("Package: " + pkg.getPackageId());

                // 解析 package descriptor
                byte[] descriptorBytes = pkg.getDescriptor();
                if (descriptorBytes != null && descriptorBytes.length > 0) {
                    Descriptors.Descriptor pkgDescriptor =
                        ProtoCompiler.parseDescriptor(descriptorBytes, pkg.getMessageName());
                    pkgConfig.setFields(convertFields(pkgDescriptor));
                }

                packageConfigs.add(pkgConfig);
            }
            config.setPackages(packageConfigs);
        }

        return MAPPER.writeValueAsString(config);
    }

    /**
     * 转换字段定义
     */
    private static List<SchemaConfig.FieldConfig> convertFields(Descriptors.Descriptor descriptor) {
        List<SchemaConfig.FieldConfig> fields = new ArrayList<>();

        int fieldNumber = 1;
        for (Descriptors.FieldDescriptor field : descriptor.getFields()) {
            SchemaConfig.FieldConfig fieldConfig = new SchemaConfig.FieldConfig();
            fieldConfig.setName(field.getName());
            fieldConfig.setType(getFieldType(field));
            fieldConfig.setRequired(!field.isOptional());
            fieldConfig.setRepeated(field.isRepeated());
            fieldConfig.setDescription(field.getName() + " field");
            fieldConfig.setFieldNumber(fieldNumber++);

            // 添加验证规则
            SchemaConfig.ValidationRule validation = createValidationRule(field);
            if (validation != null) {
                fieldConfig.setValidation(validation);
            }

            fields.add(fieldConfig);
        }

        return fields;
    }

    /**
     * 获取字段类型
     */
    private static String getFieldType(Descriptors.FieldDescriptor field) {
        switch (field.getType()) {
            case STRING:
                return "string";
            case INT32:
                return "int32";
            case INT64:
                return "int64";
            case DOUBLE:
                return "double";
            case FLOAT:
                return "float";
            case BOOL:
                return "bool";
            case BYTES:
                return "bytes";
            case MESSAGE:
                return "message";
            case ENUM:
                return "enum";
            default:
                return "unknown";
        }
    }

    /**
     * 创建验证规则
     */
    private static SchemaConfig.ValidationRule createValidationRule(Descriptors.FieldDescriptor field) {
        SchemaConfig.ValidationRule rule = new SchemaConfig.ValidationRule();
        boolean hasRule = false;

        switch (field.getType()) {
            case STRING:
                rule.setMaxLength(1000);
                hasRule = true;
                break;
            case INT32:
            case INT64:
                rule.setMinValue(Long.MIN_VALUE);
                rule.setMaxValue(Long.MAX_VALUE);
                hasRule = true;
                break;
            case ENUM:
                List<String> enumValues = new ArrayList<>();
                for (Descriptors.EnumValueDescriptor enumValue : field.getEnumType().getValues()) {
                    enumValues.add(enumValue.getName());
                }
                rule.setEnumValues(enumValues);
                hasRule = true;
                break;
        }

        return hasRule ? rule : null;
    }

    /**
     * 生成客户端示例代码（Java）
     */
    public static String generateJavaExample(SchemaConfig config) {
        StringBuilder sb = new StringBuilder();
        sb.append("// 构建 LogEvent 示例\n");
        sb.append("LogEvent event = LogEvent.newBuilder()\n");
        sb.append("    .setCommon(CommonFields.newBuilder()\n");
        sb.append("        .setEventCode(\"").append(config.getEventCode()).append("\")\n");
        sb.append("        .setDeviceType(\"").append(config.getDeviceType()).append("\")\n");
        sb.append("        .setSchemaVersion(").append(config.getSchemaVersion()).append(")\n");
        sb.append("        .setChannel(\"your_channel\")\n");
        sb.append("        .setUid(\"user_id\")\n");
        sb.append("        .build())\n");

        // Properties
        sb.append("    .setProperties(Properties.newBuilder()\n");
        sb.append("        .setPayload(").append(config.getProperties().getMessageName()).append(".newBuilder()\n");
        for (SchemaConfig.FieldConfig field : config.getProperties().getFields()) {
            sb.append("            .set").append(capitalize(field.getName())).append("(");
            sb.append(getDefaultValue(field.getType())).append(")\n");
        }
        sb.append("            .build().toByteString())\n");
        sb.append("        .build())\n");

        // Packages
        if (config.getPackages() != null && !config.getPackages().isEmpty()) {
            for (SchemaConfig.PackageConfig pkg : config.getPackages()) {
                sb.append("    .addPackages(Package.newBuilder()\n");
                sb.append("        .setPackageId(\"").append(pkg.getPackageId()).append("\")\n");
                sb.append("        .setPayload(").append(pkg.getMessageName()).append(".newBuilder()\n");
                for (SchemaConfig.FieldConfig field : pkg.getFields()) {
                    sb.append("            .set").append(capitalize(field.getName())).append("(");
                    sb.append(getDefaultValue(field.getType())).append(")\n");
                }
                sb.append("            .build().toByteString())\n");
                sb.append("        .build())\n");
            }
        }

        sb.append("    .build();\n");

        return sb.toString();
    }

    private static String capitalize(String str) {
        if (str == null || str.isEmpty()) {
            return str;
        }
        return Character.toUpperCase(str.charAt(0)) + str.substring(1);
    }

    private static String getDefaultValue(String type) {
        switch (type) {
            case "string":
                return "\"example\"";
            case "int32":
            case "int64":
                return "0";
            case "double":
            case "float":
                return "0.0";
            case "bool":
                return "false";
            default:
                return "null";
        }
    }
}
