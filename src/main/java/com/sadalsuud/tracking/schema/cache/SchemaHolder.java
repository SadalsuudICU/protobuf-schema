package com.sadalsuud.tracking.schema.cache;

import com.google.protobuf.Descriptors.*;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Map;

@Getter
@AllArgsConstructor
public class SchemaHolder {

    private Descriptor propertiesDescriptor;
    private Map<String, Descriptor> packageDescriptors;
    private String ruleJson;

}

