package com.sadalsuud.tracking.schema;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.protobuf.Descriptors;
import com.sadalsuud.tracking.schema.cache.SchemaCache;
import com.sadalsuud.tracking.schema.cache.SchemaKey;
import com.sadalsuud.tracking.schema.db.*;
import com.sadalsuud.tracking.schema.model.SchemaConfig;
import com.sadalsuud.tracking.schema.util.ProtoCompiler;
import com.sadalsuud.tracking.schema.util.RuleJsonGenerator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Schema 管理服务
 * 提供 Schema 的 CRUD 操作
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SchemaService {

    private final SchemaMetaRepository metaRepo;
    private final SchemaDescriptorRepository descriptorRepo;
    private final SchemaPackageRepository packageRepo;
    private final SchemaCache schemaCache;

    private static final ObjectMapper MAPPER = new ObjectMapper();

    /**
     * 注册新的 Schema
     *
     * @param eventCode 事件代码
     * @param deviceType 设备类型
     * @param schemaVersion Schema 版本
     * @param messageName 消息名称
     * @param fields 字段定义列表
     * @return Schema ID
     */
    @Transactional
    public Long registerSchema(String eventCode, String deviceType, int schemaVersion,
                                String messageName, List<ProtoCompiler.FieldDef> fields) throws Exception {
        log.info("Registering schema: eventCode={}, deviceType={}, version={}",
                eventCode, deviceType, schemaVersion);

        // 检查是否已存在
        Optional<SchemaMetaEntity> existing =
                metaRepo.findByEventCodeAndDeviceTypeAndSchemaVersion(eventCode, deviceType, schemaVersion);
        if (existing.isPresent()) {
            throw new IllegalArgumentException("Schema already exists: " + eventCode + "/" + deviceType + "/" + schemaVersion);
        }

        // 生成 FileDescriptorSet
        byte[] descriptorBytes = ProtoCompiler.generateSimpleDescriptor(messageName, fields);

        // 解析 Descriptor 生成 rule_json
        Descriptors.Descriptor descriptor = ProtoCompiler.parseDescriptor(descriptorBytes, messageName);
        String ruleJson = RuleJsonGenerator.generateRuleJson(descriptor);

        // 保存 Meta
        SchemaMetaEntity meta = new SchemaMetaEntity();
        meta.setEventCode(eventCode);
        meta.setDeviceType(deviceType);
        meta.setSchemaVersion(schemaVersion);
        meta.setPropertiesMessage(messageName);
        meta.setStatus("ACTIVE");
        meta = metaRepo.save(meta);

        // 保存 Descriptor
        SchemaDescriptorEntity descriptorEntity = new SchemaDescriptorEntity();
        descriptorEntity.setSchemaId(meta.getId());
        descriptorEntity.setFileDescriptorSet(descriptorBytes);
        descriptorRepo.save(descriptorEntity);

        log.info("Schema registered successfully: id={}", meta.getId());
        return meta.getId();
    }

    /**
     * 查询 Schema
     */
    public Optional<SchemaMetaEntity> getSchema(Long id) {
        return metaRepo.findById(id);
    }

    /**
     * 根据事件代码和设备类型查询 Schema
     */
    public Optional<SchemaMetaEntity> getSchema(String eventCode, String deviceType, int schemaVersion) {
        return metaRepo.findByEventCodeAndDeviceTypeAndSchemaVersion(eventCode, deviceType, schemaVersion);
    }

    /**
     * 分页查询 Schema 列表
     */
    public Page<SchemaMetaEntity> listSchemas(Pageable pageable) {
        return metaRepo.findAll(pageable);
    }

    /**
     * 查询所有 Schema
     */
    public List<SchemaMetaEntity> listAllSchemas() {
        return metaRepo.findAll();
    }

    /**
     * 更新 Schema
     */
    @Transactional
    public void updateSchema(Long id, List<ProtoCompiler.FieldDef> fields) throws Exception {
        SchemaMetaEntity meta = metaRepo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Schema not found: " + id));

        // 生成新的 FileDescriptorSet
        byte[] descriptorBytes = ProtoCompiler.generateSimpleDescriptor(meta.getPropertiesMessage(), fields);

        // 更新 Descriptor
        SchemaDescriptorEntity descriptorEntity = descriptorRepo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Descriptor not found: " + id));
        descriptorEntity.setFileDescriptorSet(descriptorBytes);
        descriptorRepo.save(descriptorEntity);

        // 清除缓存
        SchemaKey key = new SchemaKey(meta.getEventCode(), meta.getDeviceType(), meta.getSchemaVersion());
        schemaCache.invalidate(key);

        log.info("Schema updated: id={}", id);
    }

    /**
     * 删除 Schema
     */
    @Transactional
    public void deleteSchema(Long id) {
        SchemaMetaEntity meta = metaRepo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Schema not found: " + id));

        // 删除 Descriptor
        descriptorRepo.deleteById(id);

        // 删除 Meta
        metaRepo.deleteById(id);

        // 清除缓存
        SchemaKey key = new SchemaKey(meta.getEventCode(), meta.getDeviceType(), meta.getSchemaVersion());
        schemaCache.invalidate(key);

        log.info("Schema deleted: id={}", id);
    }

    /**
     * 获取 Schema 统计信息
     */
    public SchemaStats getStats() {
        long totalCount = metaRepo.count();
        long activeCount = metaRepo.countByStatus("ACTIVE");

        SchemaStats stats = new SchemaStats();
        stats.setTotalCount(totalCount);
        stats.setActiveCount(activeCount);
        stats.setInactiveCount(totalCount - activeCount);

        return stats;
    }

    /**
     * 导出 Schema 配置（JSON 格式）
     */
    public String exportConfig(Long id) throws Exception {
        SchemaMetaEntity meta = metaRepo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Schema not found: " + id));

        // 获取 descriptor
        SchemaDescriptorEntity descriptorEntity = descriptorRepo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Descriptor not found: " + id));

        Descriptors.Descriptor propertiesDescriptor =
            ProtoCompiler.parseDescriptor(descriptorEntity.getFileDescriptorSet(), meta.getPropertiesMessage());

        // 获取 packages（如果有）
        List<SchemaPackageEntity> packages = packageRepo.findBySchemaId(id);

        return com.sadalsuud.tracking.schema.util.SchemaConfigExporter.exportToJson(
            meta, propertiesDescriptor, packages);
    }

    /**
     * 根据事件代码和设备类型导出配置
     */
    public String exportConfig(String eventCode, String deviceType, int schemaVersion) throws Exception {
        SchemaMetaEntity meta = metaRepo.findByEventCodeAndDeviceTypeAndSchemaVersion(
                eventCode, deviceType, schemaVersion)
                .orElseThrow(() -> new IllegalArgumentException(
                    "Schema not found: " + eventCode + "/" + deviceType + "/" + schemaVersion));

        return exportConfig(meta.getId());
    }

    /**
     * 生成客户端示例代码
     */
    public String generateExample(Long id) throws Exception {
        String configJson = exportConfig(id);
        com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
        com.sadalsuud.tracking.schema.model.SchemaConfig config =
            mapper.readValue(configJson, com.sadalsuud.tracking.schema.model.SchemaConfig.class);

        return com.sadalsuud.tracking.schema.util.SchemaConfigExporter.generateJavaExample(config);
    }

    /**
     * Schema 统计信息
     */
    public static class SchemaStats {
        private long totalCount;
        private long activeCount;
        private long inactiveCount;

        public long getTotalCount() {
            return totalCount;
        }

        public void setTotalCount(long totalCount) {
            this.totalCount = totalCount;
        }

        public long getActiveCount() {
            return activeCount;
        }

        public void setActiveCount(long activeCount) {
            this.activeCount = activeCount;
        }

        public long getInactiveCount() {
            return inactiveCount;
        }

        public void setInactiveCount(long inactiveCount) {
            this.inactiveCount = inactiveCount;
        }
    }

    /**
     * 更新 Properties 配置（通过 JSON）
     *
     * @param id Schema ID
     * @param propertiesJson Properties 配置 JSON
     */
    @Transactional
    public void updatePropertiesJson(Long id, String propertiesJson) throws Exception {
        SchemaMetaEntity meta = metaRepo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Schema not found: " + id));

        // 解析 JSON 为 MessageConfig
        SchemaConfig.MessageConfig messageConfig = MAPPER.readValue(
                propertiesJson, SchemaConfig.MessageConfig.class);

        // 转换为 FieldDef 列表
        List<ProtoCompiler.FieldDef> fields = new java.util.ArrayList<>();
        for (SchemaConfig.FieldConfig field : messageConfig.getFields()) {
            fields.add(new ProtoCompiler.FieldDef(field.getName(), field.getType()));
        }

        // 生成新的 FileDescriptorSet
        byte[] descriptorBytes = ProtoCompiler.generateSimpleDescriptor(
                messageConfig.getMessageName(), fields);

        // 更新 Meta
        meta.setPropertiesMessage(messageConfig.getMessageName());
        meta.setPropertiesJson(propertiesJson);
        metaRepo.save(meta);

        // 更新 Descriptor
        SchemaDescriptorEntity descriptorEntity = descriptorRepo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Descriptor not found: " + id));
        descriptorEntity.setFileDescriptorSet(descriptorBytes);
        descriptorRepo.save(descriptorEntity);

        // 清除缓存
        SchemaKey key = new SchemaKey(meta.getEventCode(), meta.getDeviceType(), meta.getSchemaVersion());
        schemaCache.invalidate(key);

        log.info("Properties JSON updated for schema: id={}", id);
    }

    /**
     * 更新 Package 配置（通过 JSON）
     *
     * @param packageId Package 实体 ID（主键）
     * @param packageJson Package 配置 JSON
     */
    @Transactional
    public void updatePackageJson(Long packageId, String packageJson) throws Exception {
        SchemaPackageEntity packageEntity = packageRepo.findById(packageId)
                .orElseThrow(() -> new IllegalArgumentException("Package not found: " + packageId));

        // 解析 JSON 为 PackageConfig
        SchemaConfig.PackageConfig packageConfig = MAPPER.readValue(
                packageJson, SchemaConfig.PackageConfig.class);

        // 转换为 FieldDef 列表
        List<ProtoCompiler.FieldDef> fields = new java.util.ArrayList<>();
        for (SchemaConfig.FieldConfig field : packageConfig.getFields()) {
            fields.add(new ProtoCompiler.FieldDef(field.getName(), field.getType()));
        }

        // 生成新的 FileDescriptorSet
        byte[] descriptorBytes = ProtoCompiler.generateSimpleDescriptor(
                packageConfig.getMessageName(), fields);

        // 更新 Package
        packageEntity.setMessageName(packageConfig.getMessageName());
        packageEntity.setPackageId(packageConfig.getPackageId());
        packageEntity.setPackageJson(packageJson);
        packageEntity.setDescriptor(descriptorBytes);
        packageRepo.save(packageEntity);

        // 清除对应 Schema 的缓存
        SchemaMetaEntity meta = metaRepo.findById(packageEntity.getSchemaId())
                .orElseThrow(() -> new IllegalArgumentException("Schema not found: " + packageEntity.getSchemaId()));
        SchemaKey key = new SchemaKey(meta.getEventCode(), meta.getDeviceType(), meta.getSchemaVersion());
        schemaCache.invalidate(key);

        log.info("Package JSON updated: id={}, packageId={}", packageId, packageEntity.getPackageId());
    }

    /**
     * 获取 Properties JSON 配置
     *
     * @param id Schema ID
     * @return Properties JSON
     */
    public String getPropertiesJson(Long id) {
        SchemaMetaEntity meta = metaRepo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Schema not found: " + id));
        return meta.getPropertiesJson();
    }

    /**
     * 获取 Package JSON 配置
     *
     * @param packageId Package 实体 ID（主键）
     * @return Package JSON
     */
    public String getPackageJson(Long packageId) {
        SchemaPackageEntity packageEntity = packageRepo.findById(packageId)
                .orElseThrow(() -> new IllegalArgumentException("Package not found: " + packageId));
        return packageEntity.getPackageJson();
    }

    /**
     * 根据 Schema ID 获取所有 Packages
     *
     * @param schemaId Schema ID
     * @return Packages 列表
     */
    public List<SchemaPackageEntity> getPackagesBySchemaId(Long schemaId) {
        return packageRepo.findBySchemaId(schemaId);
    }
}

