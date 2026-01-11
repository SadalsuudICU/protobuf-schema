
package com.sadalsuud.tracking.schema;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.sadalsuud.tracking.schema.db.SchemaDescriptorEntity;
import com.sadalsuud.tracking.schema.db.SchemaDescriptorRepository;
import com.sadalsuud.tracking.schema.db.SchemaMetaEntity;
import com.sadalsuud.tracking.schema.db.SchemaMetaRepository;
import com.sadalsuud.tracking.schema.db.SchemaPackageEntity;
import com.sadalsuud.tracking.schema.db.SchemaPackageRepository;
import com.sadalsuud.tracking.schema.model.SchemaConfig;
import com.sadalsuud.tracking.schema.util.ProtoCompiler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Schema 初始化器
 * 启动时自动生成测试 Schema 和套餐
 *
 * 生成规模：
 * - 5000 种事件 × 4 种设备类型 = 20000 个埋点配置
 * - 6 个通用套餐（user_info, device_info, location_info, network_info, app_info, system_info）
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "schema.init.enabled", havingValue = "true", matchIfMissing = true)
public class SchemaInitializer implements ApplicationRunner {

    private final SchemaMetaRepository metaRepo;
    private final SchemaDescriptorRepository descriptorRepo;
    private final SchemaPackageRepository packageRepo;

    private final Random random = new Random();

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .enable(SerializationFeature.INDENT_OUTPUT);

    // 4种设备类型
    private static final String[] DEVICE_TYPES = {"android", "ios", "harmonyos", "pc"};

    // 6个套餐定义
    private static final PackageDef[] PACKAGES = {
        new PackageDef("user_info", "UserInfo",
            new String[]{"user_id", "user_name", "user_level", "vip_level", "register_time"},
            new String[]{"string", "string", "int32", "int32", "int64"}),

        new PackageDef("device_info", "DeviceInfo",
            new String[]{"device_id", "device_model", "brand", "screen_width", "screen_height", "os_version"},
            new String[]{"string", "string", "string", "int32", "int32", "string"}),

        new PackageDef("location_info", "LocationInfo",
            new String[]{"country", "province", "city", "latitude", "longitude"},
            new String[]{"string", "string", "string", "double", "double"}),

        new PackageDef("network_info", "NetworkInfo",
            new String[]{"network_type", "carrier", "ip_address", "connection_speed"},
            new String[]{"string", "string", "string", "int32"}),

        new PackageDef("app_info", "AppInfo",
            new String[]{"app_version", "app_channel", "package_name", "build_number"},
            new String[]{"string", "string", "string", "int32"}),

        new PackageDef("system_info", "SystemInfo",
            new String[]{"cpu_model", "memory_size", "storage_size", "battery_level"},
            new String[]{"string", "int64", "int64", "int32"})
    };

    @Override
    public void run(ApplicationArguments args) throws Exception {
        log.info("Starting schema initialization...");
        long startTime = System.currentTimeMillis();

        // 检查是否已初始化
        long existingCount = metaRepo.count();
        if (existingCount > 0) {
            log.info("Schemas already initialized (count={}), skipping...", existingCount);
            return;
        }

        int eventCount = 5000; // 5000 种事件
        int totalSchemas = 0;
        int totalPackages = 0;

        log.info("Generating {} events × {} device types = {} schemas with {} packages...",
            eventCount, DEVICE_TYPES.length, eventCount * DEVICE_TYPES.length, PACKAGES.length);

        // 为每个事件生成多个设备类型的 Schema
        for (int i = 1; i <= eventCount; i++) {
            String eventCode = "event_" + i;

            for (String deviceType : DEVICE_TYPES) {
                try {
                    Long schemaId = createSchema(eventCode, deviceType, 1, i);

                    // 为该 Schema 随机关联 2-4 个套餐
                    int packageCount = 2 + random.nextInt(3); // 2-4个套餐
                    List<PackageDef> selectedPackages = selectRandomPackages(packageCount);

                    for (PackageDef pkg : selectedPackages) {
                        createPackage(schemaId, pkg);
                        totalPackages++;
                    }

                    totalSchemas++;

                    // 每1000个输出进度
                    if (totalSchemas % 1000 == 0) {
                        long elapsed = System.currentTimeMillis() - startTime;
                        log.info("Progress: {}/{} schemas created, {} packages created, elapsed: {}ms",
                            totalSchemas, eventCount * DEVICE_TYPES.length, totalPackages, elapsed);
                    }
                } catch (Exception e) {
                    log.error("Failed to create schema: {}/{}", eventCode, deviceType, e);
                }
            }
        }

        long elapsed = System.currentTimeMillis() - startTime;
        log.info("Schema initialization completed: {} schemas, {} packages created in {}ms",
            totalSchemas, totalPackages, elapsed);
    }

    /**
     * 创建单个 Schema
     */
    private Long createSchema(String eventCode, String deviceType, int schemaVersion, int eventIndex) throws Exception {
        String messageName = "Event" + eventIndex + "Properties";

        // 生成字段定义
        List<ProtoCompiler.FieldDef> fields = generateFields(eventIndex);

        // 生成 FileDescriptorSet
        byte[] descriptorBytes = ProtoCompiler.generateSimpleDescriptor(messageName, fields);

        // 生成 Properties JSON
        String propertiesJson = generatePropertiesJson(messageName, fields);

        // 保存 Meta
        SchemaMetaEntity meta = new SchemaMetaEntity();
        meta.setEventCode(eventCode);
        meta.setDeviceType(deviceType);
        meta.setSchemaVersion(schemaVersion);
        meta.setPropertiesMessage(messageName);
        meta.setStatus("ACTIVE");
        meta.setPropertiesJson(propertiesJson);
        meta = metaRepo.save(meta);

        // 保存 Descriptor
        SchemaDescriptorEntity descriptor = new SchemaDescriptorEntity();
        descriptor.setSchemaId(meta.getId());
        descriptor.setFileDescriptorSet(descriptorBytes);
        descriptorRepo.save(descriptor);

        log.debug("Created schema: {}/{}/{} (id={})", eventCode, deviceType, schemaVersion, meta.getId());

        return meta.getId();
    }

    /**
     * 创建套餐
     */
    private void createPackage(Long schemaId, PackageDef pkgDef) throws Exception {
        // 生成套餐字段定义
        List<ProtoCompiler.FieldDef> fields = new ArrayList<>();
        for (int i = 0; i < pkgDef.fieldNames.length; i++) {
            fields.add(new ProtoCompiler.FieldDef(pkgDef.fieldNames[i], pkgDef.fieldTypes[i]));
        }

        // 生成 FileDescriptorSet
        byte[] descriptorBytes = ProtoCompiler.generateSimpleDescriptor(pkgDef.messageName, fields);

        // 生成 Package JSON
        String packageJson = generatePackageJson(pkgDef, fields);

        // 保存 Package
        SchemaPackageEntity packageEntity = new SchemaPackageEntity();
        packageEntity.setSchemaId(schemaId);
        packageEntity.setPackageId(pkgDef.packageId);
        packageEntity.setMessageName(pkgDef.messageName);
        packageEntity.setDescriptor(descriptorBytes);
        packageEntity.setPackageJson(packageJson);
        packageRepo.save(packageEntity);

        log.debug("Created package: {} for schema id={}", pkgDef.packageId, schemaId);
    }

    /**
     * 生成 Properties JSON 配置
     */
    private String generatePropertiesJson(String messageName, List<ProtoCompiler.FieldDef> fields) throws Exception {
        SchemaConfig.MessageConfig messageConfig = new SchemaConfig.MessageConfig();
        messageConfig.setMessageName(messageName);

        List<SchemaConfig.FieldConfig> fieldConfigs = new ArrayList<>();
        for (int i = 0; i < fields.size(); i++) {
            ProtoCompiler.FieldDef field = fields.get(i);
            SchemaConfig.FieldConfig fieldConfig = new SchemaConfig.FieldConfig();
            fieldConfig.setName(field.getName());
            fieldConfig.setType(field.getType());
            fieldConfig.setRequired(true);
            fieldConfig.setRepeated(false);
            fieldConfig.setDescription(field.getName() + " field");
            fieldConfig.setFieldNumber(i + 1);

            // 添加验证规则
            SchemaConfig.ValidationRule validation = createValidationRule(field.getType());
            if (validation != null) {
                fieldConfig.setValidation(validation);
            }

            fieldConfigs.add(fieldConfig);
        }

        messageConfig.setFields(fieldConfigs);
        return MAPPER.writeValueAsString(messageConfig);
    }

    /**
     * 生成 Package JSON 配置
     */
    private String generatePackageJson(PackageDef pkgDef, List<ProtoCompiler.FieldDef> fields) throws Exception {
        SchemaConfig.PackageConfig packageConfig = new SchemaConfig.PackageConfig();
        packageConfig.setPackageId(pkgDef.packageId);
        packageConfig.setMessageName(pkgDef.messageName);
        packageConfig.setDescription("Package: " + pkgDef.packageId);

        List<SchemaConfig.FieldConfig> fieldConfigs = new ArrayList<>();
        for (int i = 0; i < fields.size(); i++) {
            ProtoCompiler.FieldDef field = fields.get(i);
            SchemaConfig.FieldConfig fieldConfig = new SchemaConfig.FieldConfig();
            fieldConfig.setName(field.getName());
            fieldConfig.setType(field.getType());
            fieldConfig.setRequired(true);
            fieldConfig.setRepeated(false);
            fieldConfig.setDescription(field.getName() + " field");
            fieldConfig.setFieldNumber(i + 1);

            // 添加验证规则
            SchemaConfig.ValidationRule validation = createValidationRule(field.getType());
            if (validation != null) {
                fieldConfig.setValidation(validation);
            }

            fieldConfigs.add(fieldConfig);
        }

        packageConfig.setFields(fieldConfigs);
        return MAPPER.writeValueAsString(packageConfig);
    }

    /**
     * 创建验证规则
     */
    private SchemaConfig.ValidationRule createValidationRule(String type) {
        SchemaConfig.ValidationRule rule = new SchemaConfig.ValidationRule();

        switch (type) {
            case "string":
                rule.setMaxLength(1000);
                return rule;
            case "int32":
            case "int64":
                rule.setMinValue(Long.MIN_VALUE);
                rule.setMaxValue(Long.MAX_VALUE);
                return rule;
            default:
                return null;
        }
    }

    /**
     * 随机选择套餐
     */
    private List<PackageDef> selectRandomPackages(int count) {
        List<PackageDef> selected = new ArrayList<>();
        List<Integer> indices = new ArrayList<>();

        // 生成不重复的随机索引
        while (indices.size() < count) {
            int index = random.nextInt(PACKAGES.length);
            if (!indices.contains(index)) {
                indices.add(index);
                selected.add(PACKAGES[index]);
            }
        }

        return selected;
    }

    /**
     * 生成字段定义（模拟不同事件的不同字段）
     */
    private List<ProtoCompiler.FieldDef> generateFields(int eventIndex) {
        List<ProtoCompiler.FieldDef> fields = new ArrayList<>();

        // 基础字段（所有事件都有）
        fields.add(new ProtoCompiler.FieldDef("timestamp", "int64"));
        fields.add(new ProtoCompiler.FieldDef("event_id", "string"));

        // 根据事件类型添加不同字段
        int fieldCount = 3 + (eventIndex % 5); // 3-7 个字段

        for (int i = 0; i < fieldCount; i++) {
            String fieldName = "field_" + i;
            String fieldType = getFieldType(i);
            fields.add(new ProtoCompiler.FieldDef(fieldName, fieldType));
        }

        return fields;
    }

    /**
     * 获取字段类型（循环使用不同类型）
     */
    private String getFieldType(int index) {
        String[] types = {"string", "int32", "int64", "double", "float", "bool"};
        return types[index % types.length];
    }

    /**
     * 套餐定义
     */
    private static class PackageDef {
        final String packageId;
        final String messageName;
        final String[] fieldNames;
        final String[] fieldTypes;

        PackageDef(String packageId, String messageName, String[] fieldNames, String[] fieldTypes) {
            this.packageId = packageId;
            this.messageName = messageName;
            this.fieldNames = fieldNames;
            this.fieldTypes = fieldTypes;
        }
    }
}
