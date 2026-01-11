package com.sadalsuud.tracking.schema;

import com.google.protobuf.DescriptorProtos.*;
import com.google.protobuf.Descriptors.*;
import com.sadalsuud.tracking.schema.cache.SchemaHolder;
import com.sadalsuud.tracking.schema.cache.SchemaKey;
import com.sadalsuud.tracking.schema.db.SchemaMetaEntity;
import com.sadalsuud.tracking.schema.db.SchemaMetaRepository;
import com.sadalsuud.tracking.schema.db.SchemaPackageEntity;
import com.sadalsuud.tracking.schema.db.SchemaPackageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class SchemaLoader {

    private final SchemaMetaRepository metaRepo;
    private final SchemaPackageRepository packageRepo;

    public SchemaHolder load(String eventCode, String deviceType, int schemaVersion) throws Exception {
        SchemaMetaEntity meta = metaRepo.findByEventCodeAndDeviceTypeAndSchemaVersion(
                eventCode, deviceType, schemaVersion).orElseThrow(RuntimeException::new);

        List<SchemaPackageEntity> packages = packageRepo.findBySchemaId(meta.getId());
        Map<String, Descriptor> packageDescriptors = new HashMap<>();

        for (SchemaPackageEntity p : packages) {
            FileDescriptorSet fds = FileDescriptorSet.parseFrom(p.getDescriptor());
            FileDescriptor fd = FileDescriptor.buildFrom(fds.getFile(0), new FileDescriptor[]{});
            packageDescriptors.put(p.getPackageId(), fd.findMessageTypeByName(p.getMessageName()));
        }

        return new SchemaHolder(null, packageDescriptors, null);
    }
}

