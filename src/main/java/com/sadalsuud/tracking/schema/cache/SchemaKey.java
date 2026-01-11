package com.sadalsuud.tracking.schema.cache;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Schema 缓存键
 * 支持无参构造用于对象复用
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SchemaKey {

    private String eventCode;

    private String deviceType;

    private int schemaVersion;

}
