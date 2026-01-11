package com.sadalsuud.tracking.schema.model;

import lombok.Data;

import java.util.List;

/**
 * 客户端 Schema 配置
 * 用于客户端构建 LogEvent
 */
@Data
public class SchemaConfig {

    /**
     * 事件代码
     */
    private String eventCode;

    /**
     * 设备类型
     */
    private String deviceType;

    /**
     * Schema 版本
     */
    private int schemaVersion;

    /**
     * 事件描述
     */
    private String description;

    /**
     * Properties 字段定义
     */
    private MessageConfig properties;

    /**
     * Packages 字段定义（可选）
     */
    private List<PackageConfig> packages;

    /**
     * 消息配置
     */
    @Data
    public static class MessageConfig {
        /**
         * 消息名称
         */
        private String messageName;

        /**
         * 字段列表
         */
        private List<FieldConfig> fields;
    }

    /**
     * Package 配置
     */
    @Data
    public static class PackageConfig {
        /**
         * Package ID
         */
        private String packageId;

        /**
         * 消息名称
         */
        private String messageName;

        /**
         * 描述
         */
        private String description;

        /**
         * 字段列表
         */
        private List<FieldConfig> fields;
    }

    /**
     * 字段配置
     */
    @Data
    public static class FieldConfig {
        /**
         * 字段名称
         */
        private String name;

        /**
         * 字段类型
         */
        private String type;

        /**
         * 是否必填
         */
        private boolean required;

        /**
         * 是否重复（数组）
         */
        private boolean repeated;

        /**
         * 字段描述
         */
        private String description;

        /**
         * 字段编号
         */
        private int fieldNumber;

        /**
         * 验证规则（可选）
         */
        private ValidationRule validation;
    }

    /**
     * 验证规则
     */
    @Data
    public static class ValidationRule {
        /**
         * 最小值（数值类型）
         */
        private Long minValue;

        /**
         * 最大值（数值类型）
         */
        private Long maxValue;

        /**
         * 最小长度（字符串类型）
         */
        private Integer minLength;

        /**
         * 最大长度（字符串类型）
         */
        private Integer maxLength;

        /**
         * 正则表达式（字符串类型）
         */
        private String pattern;

        /**
         * 枚举值（枚举类型）
         */
        private List<String> enumValues;
    }
}
