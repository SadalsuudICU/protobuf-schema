package com.sadalsuud.tracking.schema.util;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.google.protobuf.Descriptors;

/**
 * Rule JSON 生成器
 * 从 Descriptor 生成字段规则 JSON
 */
public class RuleJsonGenerator {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    /**
     * 从 Descriptor 生成 rule_json
     */
    public static String generateRuleJson(Descriptors.Descriptor descriptor) {
        ObjectNode root = MAPPER.createObjectNode();
        ArrayNode fields = MAPPER.createArrayNode();

        for (Descriptors.FieldDescriptor field : descriptor.getFields()) {
            ObjectNode fieldNode = MAPPER.createObjectNode();
            fieldNode.put("name", field.getName());
            fieldNode.put("type", getFieldType(field));
            fieldNode.put("required", !field.isOptional());
            fieldNode.put("repeated", field.isRepeated());

            // 添加类型特定的规则
            switch (field.getType()) {
                case STRING:
                    fieldNode.put("maxLength", 1000);
                    break;
                case INT32:
                case INT64:
                    fieldNode.put("min", Integer.MIN_VALUE);
                    fieldNode.put("max", Integer.MAX_VALUE);
                    break;
                case DOUBLE:
                case FLOAT:
                    fieldNode.put("min", Double.MIN_VALUE);
                    fieldNode.put("max", Double.MAX_VALUE);
                    break;
            }

            fields.add(fieldNode);
        }

        root.set("fields", fields);

        try {
            return MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(root);
        } catch (Exception e) {
            throw new RuntimeException("Failed to generate rule JSON", e);
        }
    }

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
            case MESSAGE:
                return "message";
            case ENUM:
                return "enum";
            case BYTES:
                return "bytes";
            default:
                return "unknown";
        }
    }
}
