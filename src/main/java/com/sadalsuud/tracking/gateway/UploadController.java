package com.sadalsuud.tracking.gateway;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.io.BufferedReader;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;

/**
 * 上传控制器 - 高性能版本
 * 优化点:
 * 1. 批量接口使用流式处理
 * 2. 减少字符串拼接和分割
 * 3. 复用 Base64 Decoder
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/upload")
public class UploadController {

    private final UploadService uploadService;
    private static final Base64.Decoder BASE64_DECODER = Base64.getDecoder();

    /**
     * 单条上传
     */
    @PostMapping(consumes = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    public Map<String, Object> upload(@RequestBody byte[] body) throws Exception {
        return uploadService.handle(body);
    }

    /**
     * 批量上传 - 流式处理版本
     * 格式: Base64编码的消息，用换行符或逗号分隔
     */
    @PostMapping(value = "/batch", consumes = MediaType.TEXT_PLAIN_VALUE)
    public List<Map<String, Object>> uploadBatch(@RequestBody String body) throws Exception {
        List<Map<String, Object>> results = new ArrayList<>();

        // 使用 BufferedReader 流式读取，避免一次性 split
        try (BufferedReader reader = new BufferedReader(new StringReader(body))) {
            String line;
            StringBuilder buffer = new StringBuilder();

            while ((line = reader.readLine()) != null) {
                // 处理逗号分隔的情况
                if (line.contains(",")) {
                    String[] parts = line.split(",");
                    for (String part : parts) {
                        processMessage(part.trim(), results);
                    }
                } else {
                    processMessage(line.trim(), results);
                }
            }
        }

        return results;
    }

    /**
     * 批量上传 - 二进制版本（更高效）
     * 格式: 4字节长度 + protobuf数据 (重复)
     */
    @PostMapping(value = "/batch/binary", consumes = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    public List<Map<String, Object>> uploadBatchBinary(@RequestBody byte[] body) throws Exception {
        List<Map<String, Object>> results = new ArrayList<>();

        int offset = 0;
        while (offset < body.length) {
            // 读取消息长度 (4字节 big-endian)
            if (offset + 4 > body.length) {
                break;
            }

            int length = ((body[offset] & 0xFF) << 24) |
                         ((body[offset + 1] & 0xFF) << 16) |
                         ((body[offset + 2] & 0xFF) << 8) |
                         (body[offset + 3] & 0xFF);

            offset += 4;

            if (offset + length > body.length) {
                log.warn("Invalid message length: {}, remaining: {}", length, body.length - offset);
                break;
            }

            // 提取消息数据
            byte[] messageBytes = new byte[length];
            System.arraycopy(body, offset, messageBytes, 0, length);
            offset += length;

            // 处理消息
            try {
                results.add(uploadService.handle(messageBytes));
            } catch (Exception e) {
                log.error("Failed to parse message at offset {}", offset - length, e);
                // 继续处理下一条
            }
        }

        return results;
    }

    private void processMessage(String base64, List<Map<String, Object>> results) {
        if (base64.isEmpty()) {
            return;
        }

        try {
            byte[] bytes = BASE64_DECODER.decode(base64);
            results.add(uploadService.handle(bytes));
        } catch (Exception e) {
            log.error("Failed to process message: {}", base64.substring(0, Math.min(50, base64.length())), e);
            // 继续处理下一条
        }
    }
}

