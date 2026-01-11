package com.sadalsuud.tracking.schema.util;

import com.fasterxml.jackson.databind.JsonNode;
import com.google.protobuf.DynamicMessage;

import java.util.Random;

public class TestDataGenerator {

    private static final Random RANDOM = new Random();

    public static DynamicMessage generate(DynamicMessage.Builder builder, JsonNode rule) {
        for (JsonNode field : rule.get("fields")) {
            String name = field.get("name").asText();
            boolean required = field.path("required").asBoolean(false);
            String type = field.get("type").asText();

            if (type.equals("string")) {
                builder.setField(builder.getDescriptorForType().findFieldByName(name),
                        "test_" + RANDOM.nextInt(1000));
            } else if (type.equals("float")) {
                builder.setField(builder.getDescriptorForType().findFieldByName(name),
                        RANDOM.nextDouble() * 1000);
            } else if (type.equals("int")) {
                builder.setField(builder.getDescriptorForType().findFieldByName(name),
                        RANDOM.nextInt(1000));
            } else if (type.equals("boolean")) {
                builder.setField(builder.getDescriptorForType().findFieldByName(name),
                        RANDOM.nextBoolean());
            } else if (type.equals("message")) {
                DynamicMessage.Builder nested = builder.newBuilderForField(
                        builder.getDescriptorForType().findFieldByName(name));
                generate(nested, field); // 递归生成嵌套
                builder.setField(builder.getDescriptorForType().findFieldByName(name), nested.build());
            }
        }
        return builder.build();
    }
}

