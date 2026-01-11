package com.sadalsuud.tracking.schema.db;

import lombok.Data;

import javax.persistence.*;

@Entity
@Table(name = "schema_package")
@Data
public class SchemaPackageEntity {

    @Id
    @GeneratedValue
    private Long id;

    private Long schemaId;      // 对应 SchemaMetaEntity 的 id
    private String packageId;   // 对应 package_selector
    private String messageName; // 对应 proto message 名称

    @Lob
    private byte[] descriptor;  // FileDescriptorSet bytes

    /**
     * Package 配置的 JSON 表示
     * 方便查看和编辑
     */
    @Lob
    @Column(columnDefinition = "CLOB")
    private String packageJson;
}

