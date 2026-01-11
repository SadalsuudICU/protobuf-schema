package com.sadalsuud.tracking.schema.db;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SchemaPackageRepository extends JpaRepository<SchemaPackageEntity, Long> {

    List<SchemaPackageEntity> findBySchemaId(Long schemaId);

}
