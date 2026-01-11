package com.sadalsuud.tracking.schema.util;

import com.google.protobuf.DescriptorProtos;
import com.google.protobuf.Descriptors;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * Proto 编译工具
 * 将 .proto 文件编译为 FileDescriptorSet
 */
@Slf4j
public class ProtoCompiler {

    /**
     * 从 proto 内容生成 FileDescriptorSet
     *
     * @param protoContent proto 文件内容
     * @param messageName 主消息名称
     * @return FileDescriptorSet 字节数组
     */
    public static byte[] compileProto(String protoContent, String messageName) throws Exception {
        // 创建临时文件
        Path tempDir = Files.createTempDirectory("proto_compile");
        Path protoFile = tempDir.resolve(messageName + ".proto");
        Path descriptorFile = tempDir.resolve(messageName + ".desc");

        try {
            // 写入 proto 内容
            Files.write(protoFile, protoContent.getBytes());

            // 调用 protoc 编译
            ProcessBuilder pb = new ProcessBuilder(
                    "protoc",
                    "--descriptor_set_out=" + descriptorFile.toAbsolutePath(),
                    "--include_imports",
                    protoFile.toAbsolutePath().toString()
            );

            pb.redirectErrorStream(true);
            Process process = pb.start();

            // 读取输出
            BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
            String line;
            StringBuilder output = new StringBuilder();
            while ((line = reader.readLine()) != null) {
                output.append(line).append("\n");
            }

            int exitCode = process.waitFor();
            if (exitCode != 0) {
                throw new RuntimeException("protoc compilation failed: " + output.toString());
            }

            // 读取生成的 descriptor
            return Files.readAllBytes(descriptorFile);

        } finally {
            // 清理临时文件
            Files.deleteIfExists(protoFile);
            Files.deleteIfExists(descriptorFile);
            Files.deleteIfExists(tempDir);
        }
    }

    /**
     * 从 proto 内容直接构建 Descriptor（不依赖 protoc）
     * 适用于简单的 proto 定义
     */
    public static Descriptors.Descriptor buildDescriptorFromProto(String protoContent) throws Exception {
        // 这里使用简化的方式，实际生产环境建议使用 protoc
        // 或者使用 protobuf-java 的动态构建 API

        // 示例：构建一个简单的 descriptor
        DescriptorProtos.DescriptorProto.Builder messageBuilder =
                DescriptorProtos.DescriptorProto.newBuilder()
                .setName("DynamicMessage");

        // 解析 proto 内容并添加字段
        // 这里简化处理，实际需要完整的 proto 解析器

        DescriptorProtos.FileDescriptorProto.Builder fileBuilder =
                DescriptorProtos.FileDescriptorProto.newBuilder()
                .setName("dynamic.proto")
                .addMessageType(messageBuilder.build());

        Descriptors.FileDescriptor fileDescriptor =
                Descriptors.FileDescriptor.buildFrom(
                        fileBuilder.build(),
                        new Descriptors.FileDescriptor[]{}
                );

        return fileDescriptor.getMessageTypes().get(0);
    }

    /**
     * 生成测试用的 proto 定义
     */
    public static String generateTestProto(String messageName, List<FieldDef> fields) {
        StringBuilder sb = new StringBuilder();
        sb.append("syntax = \"proto3\";\n\n");
        sb.append("message ").append(messageName).append(" {\n");

        int fieldNumber = 1;
        for (FieldDef field : fields) {
            sb.append("  ").append(field.type).append(" ")
              .append(field.name).append(" = ")
              .append(fieldNumber++).append(";\n");
        }

        sb.append("}\n");
        return sb.toString();
    }

    /**
     * 字段定义
     */
    @Data
    public static class FieldDef {
        public String name;
        public String type;

        public FieldDef(String name, String type) {
            this.name = name;
            this.type = type;
        }
    }

    /**
     * 从 FileDescriptorSet 字节数组解析 Descriptor
     */
    public static Descriptors.Descriptor parseDescriptor(byte[] descriptorBytes, String messageName) throws Exception {
        DescriptorProtos.FileDescriptorSet set =
                DescriptorProtos.FileDescriptorSet.parseFrom(descriptorBytes);

        for (DescriptorProtos.FileDescriptorProto fdp : set.getFileList()) {
            Descriptors.FileDescriptor fd =
                    Descriptors.FileDescriptor.buildFrom(fdp, new Descriptors.FileDescriptor[]{});

            for (Descriptors.Descriptor d : fd.getMessageTypes()) {
                if (d.getName().equals(messageName)) {
                    return d;
                }
            }
        }

        throw new IllegalArgumentException("Message not found: " + messageName);
    }

    /**
     * 生成简单的 FileDescriptorSet（用于测试）
     */
    public static byte[] generateSimpleDescriptor(String messageName, List<FieldDef> fields) throws Exception {
        DescriptorProtos.DescriptorProto.Builder messageBuilder =
                DescriptorProtos.DescriptorProto.newBuilder()
                .setName(messageName);

        int fieldNumber = 1;
        for (FieldDef field : fields) {
            DescriptorProtos.FieldDescriptorProto.Builder fieldBuilder =
                    DescriptorProtos.FieldDescriptorProto.newBuilder()
                    .setName(field.name)
                    .setNumber(fieldNumber++)
                    .setLabel(DescriptorProtos.FieldDescriptorProto.Label.LABEL_OPTIONAL);

            // 设置类型
            switch (field.type.toLowerCase()) {
                case "string":
                    fieldBuilder.setType(DescriptorProtos.FieldDescriptorProto.Type.TYPE_STRING);
                    break;
                case "int32":
                case "int":
                    fieldBuilder.setType(DescriptorProtos.FieldDescriptorProto.Type.TYPE_INT32);
                    break;
                case "int64":
                case "long":
                    fieldBuilder.setType(DescriptorProtos.FieldDescriptorProto.Type.TYPE_INT64);
                    break;
                case "double":
                    fieldBuilder.setType(DescriptorProtos.FieldDescriptorProto.Type.TYPE_DOUBLE);
                    break;
                case "float":
                    fieldBuilder.setType(DescriptorProtos.FieldDescriptorProto.Type.TYPE_FLOAT);
                    break;
                case "bool":
                case "boolean":
                    fieldBuilder.setType(DescriptorProtos.FieldDescriptorProto.Type.TYPE_BOOL);
                    break;
                default:
                    fieldBuilder.setType(DescriptorProtos.FieldDescriptorProto.Type.TYPE_STRING);
            }

            messageBuilder.addField(fieldBuilder.build());
        }

        DescriptorProtos.FileDescriptorProto.Builder fileBuilder =
                DescriptorProtos.FileDescriptorProto.newBuilder()
                .setName(messageName.toLowerCase() + ".proto")
                .setSyntax("proto3")
                .addMessageType(messageBuilder.build());

        DescriptorProtos.FileDescriptorSet.Builder setBuilder =
                DescriptorProtos.FileDescriptorSet.newBuilder()
                .addFile(fileBuilder.build());

        return setBuilder.build().toByteArray();
    }
}
