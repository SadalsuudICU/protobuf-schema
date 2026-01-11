package com.sadalsuud.tracking.schema.db;

import com.google.protobuf.Descriptors.*;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.Map;

@Data
@AllArgsConstructor
public class SchemaHolder {
    private Descriptor propertiesDescriptor;
    private Map<String, Descriptor> packageDescriptors;
}
