package com.sadalsuud.tracking.schema;

import com.sadalsuud.tracking.schema.db.SchemaMetaEntity;
import com.sadalsuud.tracking.schema.db.SchemaPackageEntity;
import com.sadalsuud.tracking.schema.util.ProtoCompiler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Schema 管理 API
 */
@Slf4j
@RestController
@RequestMapping("/api/schema")
@RequiredArgsConstructor
public class SchemaController {

    private final SchemaService schemaService;

    /**
     * 注册 Schema
     */
    @PostMapping("/register")
    public ResponseEntity<Map<String, Object>> registerSchema(@RequestBody RegisterRequest request) {
        try {
            Long id = schemaService.registerSchema(
                    request.getEventCode(),
                    request.getDeviceType(),
                    request.getSchemaVersion(),
                    request.getMessageName(),
                    request.getFields()
            );

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("schemaId", id);
            response.put("message", "Schema registered successfully");

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Failed to register schema", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 查询 Schema
     */
    @GetMapping("/{id}")
    public ResponseEntity<SchemaMetaEntity> getSchema(@PathVariable Long id) {
        return schemaService.getSchema(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * 分页查询 Schema 列表
     */
    @GetMapping("/list")
    public ResponseEntity<Page<SchemaMetaEntity>> listSchemas(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Page<SchemaMetaEntity> schemas = schemaService.listSchemas(PageRequest.of(page, size));
        return ResponseEntity.ok(schemas);
    }

    /**
     * 查询所有 Schema
     */
    @GetMapping("/all")
    public ResponseEntity<List<SchemaMetaEntity>> listAllSchemas() {
        List<SchemaMetaEntity> schemas = schemaService.listAllSchemas();
        return ResponseEntity.ok(schemas);
    }

    /**
     * 更新 Schema
     */
    @PutMapping("/{id}")
    public ResponseEntity<Map<String, Object>> updateSchema(
            @PathVariable Long id,
            @RequestBody UpdateRequest request) {
        try {
            schemaService.updateSchema(id, request.getFields());

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "Schema updated successfully");

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Failed to update schema", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 删除 Schema
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Object>> deleteSchema(@PathVariable Long id) {
        try {
            schemaService.deleteSchema(id);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "Schema deleted successfully");

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Failed to delete schema", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 获取统计信息
     */
    @GetMapping("/stats")
    public ResponseEntity<SchemaService.SchemaStats> getStats() {
        SchemaService.SchemaStats stats = schemaService.getStats();
        return ResponseEntity.ok(stats);
    }

    /**
     * 导出 Schema 配置（JSON 格式，供客户端使用）
     */
    @GetMapping("/{id}/config")
    public ResponseEntity<String> exportConfig(@PathVariable Long id) {
        try {
            String config = schemaService.exportConfig(id);
            return ResponseEntity.ok()
                    .header("Content-Type", "application/json")
                    .body(config);
        } catch (Exception e) {
            log.error("Failed to export config", e);
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * 导出 Schema 配置（根据事件代码和设备类型）
     */
    @GetMapping("/config")
    public ResponseEntity<String> exportConfigByEvent(
            @RequestParam String eventCode,
            @RequestParam String deviceType,
            @RequestParam(defaultValue = "1") int schemaVersion) {
        try {
            String config = schemaService.exportConfig(eventCode, deviceType, schemaVersion);
            return ResponseEntity.ok()
                    .header("Content-Type", "application/json")
                    .body(config);
        } catch (Exception e) {
            log.error("Failed to export config", e);
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * 生成客户端示例代码
     */
    @GetMapping("/{id}/example")
    public ResponseEntity<String> generateExample(@PathVariable Long id) {
        try {
            String example = schemaService.generateExample(id);
            return ResponseEntity.ok()
                    .header("Content-Type", "text/plain")
                    .body(example);
        } catch (Exception e) {
            log.error("Failed to generate example", e);
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * 获取 Properties JSON 配置
     */
    @GetMapping("/{id}/properties-json")
    public ResponseEntity<String> getPropertiesJson(@PathVariable Long id) {
        try {
            String json = schemaService.getPropertiesJson(id);
            return ResponseEntity.ok()
                    .header("Content-Type", "application/json")
                    .body(json);
        } catch (Exception e) {
            log.error("Failed to get properties JSON", e);
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * 更新 Properties JSON 配置
     */
    @PutMapping("/{id}/properties-json")
    public ResponseEntity<Map<String, Object>> updatePropertiesJson(
            @PathVariable Long id,
            @RequestBody String propertiesJson) {
        try {
            schemaService.updatePropertiesJson(id, propertiesJson);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "Properties JSON updated successfully");

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Failed to update properties JSON", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 获取 Schema 的所有 Packages
     */
    @GetMapping("/{id}/packages")
    public ResponseEntity<List<SchemaPackageEntity>> getPackages(@PathVariable Long id) {
        try {
            List<SchemaPackageEntity> packages = schemaService.getPackagesBySchemaId(id);
            return ResponseEntity.ok(packages);
        } catch (Exception e) {
            log.error("Failed to get packages", e);
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * 获取 Package JSON 配置
     */
    @GetMapping("/package/{packageId}/json")
    public ResponseEntity<String> getPackageJson(@PathVariable Long packageId) {
        try {
            String json = schemaService.getPackageJson(packageId);
            return ResponseEntity.ok()
                    .header("Content-Type", "application/json")
                    .body(json);
        } catch (Exception e) {
            log.error("Failed to get package JSON", e);
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * 更新 Package JSON 配置
     */
    @PutMapping("/package/{packageId}/json")
    public ResponseEntity<Map<String, Object>> updatePackageJson(
            @PathVariable Long packageId,
            @RequestBody String packageJson) {
        try {
            schemaService.updatePackageJson(packageId, packageJson);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "Package JSON updated successfully");

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Failed to update package JSON", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 注册请求
     */
    public static class RegisterRequest {
        private String eventCode;
        private String deviceType;
        private int schemaVersion;
        private String messageName;
        private List<ProtoCompiler.FieldDef> fields;

        public String getEventCode() {
            return eventCode;
        }

        public void setEventCode(String eventCode) {
            this.eventCode = eventCode;
        }

        public String getDeviceType() {
            return deviceType;
        }

        public void setDeviceType(String deviceType) {
            this.deviceType = deviceType;
        }

        public int getSchemaVersion() {
            return schemaVersion;
        }

        public void setSchemaVersion(int schemaVersion) {
            this.schemaVersion = schemaVersion;
        }

        public String getMessageName() {
            return messageName;
        }

        public void setMessageName(String messageName) {
            this.messageName = messageName;
        }

        public List<ProtoCompiler.FieldDef> getFields() {
            return fields;
        }

        public void setFields(List<ProtoCompiler.FieldDef> fields) {
            this.fields = fields;
        }
    }

    /**
     * 更新请求
     */
    public static class UpdateRequest {
        private List<ProtoCompiler.FieldDef> fields;

        public List<ProtoCompiler.FieldDef> getFields() {
            return fields;
        }

        public void setFields(List<ProtoCompiler.FieldDef> fields) {
            this.fields = fields;
        }
    }
}

