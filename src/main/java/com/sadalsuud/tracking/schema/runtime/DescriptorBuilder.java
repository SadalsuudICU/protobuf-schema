package com.sadalsuud.tracking.schema.runtime;

import com.google.protobuf.DescriptorProtos;
import com.google.protobuf.Descriptors;
import com.sadalsuud.tracking.schema.cache.SchemaHolder;
import com.sadalsuud.tracking.schema.cache.SchemaKey;
import com.sadalsuud.tracking.schema.db.SchemaDescriptorRepository;
import com.sadalsuud.tracking.schema.db.SchemaMetaEntity;
import com.sadalsuud.tracking.schema.db.SchemaMetaRepository;
import com.sadalsuud.tracking.schema.db.SchemaPackageEntity;
import com.sadalsuud.tracking.schema.db.SchemaPackageRepository;
import com.sadalsuud.tracking.schema.util.ProtoCompiler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class DescriptorBuilder {

    private final SchemaDescriptorRepository descriptorRepo;
    private final SchemaMetaRepository metaRepo;
    private final SchemaPackageRepository packageRepo;

    public SchemaHolder load(SchemaKey key) throws Exception {

        SchemaMetaEntity meta =
                metaRepo.findByEventCodeAndDeviceTypeAndSchemaVersion(
                        key.getEventCode(), key.getDeviceType(), key.getSchemaVersion()
                ).orElseThrow(() -> new RuntimeException("Schema not found: " + key));

        // 加载 Properties Descriptor
        byte[] bytes =
                descriptorRepo.findById(meta.getId()).orElseThrow(() ->
                        new RuntimeException("Descriptor not found for schema id: " + meta.getId()))
                        .getFileDescriptorSet();

        DescriptorProtos.FileDescriptorSet set =
                DescriptorProtos.FileDescriptorSet.parseFrom(bytes);

        Map<String, Descriptors.Descriptor> msgMap = new HashMap<>();

        for (DescriptorProtos.FileDescriptorProto fdp : set.getFileList()) {
            Descriptors.FileDescriptor fd =
                    Descriptors.FileDescriptor.buildFrom(fdp, new Descriptors.FileDescriptor[]{});

            for (Descriptors.Descriptor d : fd.getMessageTypes()) {
                msgMap.put(d.getName(), d);
            }
        }

        Descriptors.Descriptor propertiesDescriptor = msgMap.get(meta.getPropertiesMessage());
        if (propertiesDescriptor == null) {
            throw new RuntimeException("Properties descriptor not found: " + meta.getPropertiesMessage());
        }

        // 加载 Package Descriptors
        Map<String, Descriptors.Descriptor> packageDescriptors = new HashMap<>();
        List<SchemaPackageEntity> packages = packageRepo.findBySchemaId(meta.getId());

        log.debug("Loading {} packages for schema: {}", packages.size(), key);

        for (SchemaPackageEntity pkg : packages) {
            try {
                byte[] pkgDescriptorBytes = pkg.getDescriptor();
                if (pkgDescriptorBytes != null && pkgDescriptorBytes.length > 0) {
                    // 解析 package descriptor
                    Descriptors.Descriptor pkgDescriptor =
                            ProtoCompiler.parseDescriptor(pkgDescriptorBytes, pkg.getMessageName());
                    packageDescriptors.put(pkg.getPackageId(), pkgDescriptor);
                    log.debug("Loaded package descriptor: {} -> {}", pkg.getPackageId(), pkg.getMessageName());
                }
            } catch (Exception e) {
                log.warn("Failed to load package descriptor: {}", pkg.getPackageId(), e);
            }
        }

        // 返回完整的 SchemaHolder (properties, packages, ruleJson)
        return new SchemaHolder(propertiesDescriptor, packageDescriptors, null);
    }
}

