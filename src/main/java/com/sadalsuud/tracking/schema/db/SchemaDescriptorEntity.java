package com.sadalsuud.tracking.schema.db;

import lombok.Data;

import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Lob;
import javax.persistence.Table;

@Entity
@Table(name = "schema_descriptor")
@Data
public class SchemaDescriptorEntity {

    @Id
    private Long schemaId;

    @Lob
    private byte[] fileDescriptorSet;
}

