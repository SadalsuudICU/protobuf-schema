package com.sadalsuud.tracking.schema.db;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SchemaMetaRepository
        extends JpaRepository<SchemaMetaEntity, Long> {

    Optional<SchemaMetaEntity>
    findByEventCodeAndDeviceTypeAndSchemaVersion(
            String eventCode, String deviceType, Integer version);

    long countByStatus(String active);
    
}
