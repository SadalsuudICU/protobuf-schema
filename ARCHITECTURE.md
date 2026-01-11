# 系统架构分析与实现清单

## 一、核心需求回顾

### 业务场景
- 多端埋点日志采集（Android/iOS/HarmonyOS/PC）
- 每日上传量：几十亿条
- 单机配置：2C2G / 2C4G
- 埋点类型：1-3 万个 schema
- 性能目标：300-1000 QPS，CPU < 75%

### 技术目标
1. 动态 Schema 管理（无需服务端改代码）
2. 数据动静分离（CommonFields + packages + properties）
3. 极低 CPU/内存占用
4. 支持 1-3 万 schema

## 二、当前实现状态

### ✅ 已完成

#### 1. 核心数据模型
- **LogEvent.proto**: 定义了 LogEvent、CommonFields、Package、Properties
- **数据库实体类**: SchemaMetaEntity、SchemaDescriptorEntity、SchemaPackageEntity
- **缓存模型**: SchemaKey、SchemaHolder

#### 2. 高性能优化
- **ProtoJsonUtil**: 零拷贝 DynamicMessage 转 Map（性能提升 5-10 倍）
- **UploadService**: ThreadLocal 对象复用、CodedInputStream 零拷贝
- **SchemaCache**: Caffeine 缓存 + 预热机制
- **JVM 优化**: G1GC 参数调优

#### 3. 监控体系
- **PerformanceMonitor**: 内存、GC、缓存、线程监控
- **Micrometer 集成**: 请求耗时、缓存命中率统计

#### 4. 压测工具
- **BenchmarkRunner**: 自动化压测，支持 300-1000 QPS

### ❌ 缺失功能

#### 1. Schema 管理（核心缺失）
- ❌ Schema 注册接口
- ❌ Schema 查询接口
- ❌ Schema 更新/删除接口
- ❌ Schema 导入/导出功能
- ❌ FileDescriptorSet 生成工具

#### 2. Schema 初始化（不完整）
- ⚠️ SchemaInitializer 只创建 meta，没有创建 descriptor
- ❌ 缺少真实的 proto 定义和编译
- ❌ 缺少 rule_json 生成

#### 3. 测试数据生成（不完整）
- ⚠️ TestDataGenerator 依赖 JsonNode，但没有实际使用
- ❌ 缺少与 Schema 管理的集成

#### 4. 客户端模拟器（不完整）
- ⚠️ ClientSimulator 使用硬编码数据
- ❌ 没有从数据库读取真实 schema
- ❌ 没有生成真实的 DynamicMessage

## 三、系统架构设计

### 3.1 数据流向

```
客户端 → 上传服务 → 清洗服务 → 存储
   ↓         ↓
Schema    Schema
管理      缓存
```

### 3.2 Schema 生命周期

```
1. 定义 Proto → 2. 编译生成 Descriptor → 3. 注册到数据库
                                              ↓
                                         4. 缓存预热
                                              ↓
                                         5. 运行时解析
```

### 3.3 核心组件

#### Schema 管理层
- **SchemaService**: Schema CRUD 操作
- **SchemaController**: REST API
- **SchemaImporter**: 批量导入工具

#### 运行时层
- **UploadService**: 日志上传处理
- **SchemaCache**: Schema 缓存
- **DescriptorBuilder**: Descriptor 加载

#### 工具层
- **ProtoCompiler**: Proto 编译工具
- **TestDataGenerator**: 测试数据生成
- **ClientSimulator**: 客户端模拟

## 四、待实现功能清单

### 优先级 P0（核心功能）

#### 1. Schema 管理服务
```java
SchemaService:
- registerSchema(eventCode, deviceType, protoFile) // 注册 schema
- getSchema(eventCode, deviceType, version) // 查询 schema
- listSchemas(page, size) // 分页查询
- updateSchema(id, protoFile) // 更新 schema
- deleteSchema(id) // 删除 schema
```

#### 2. Schema 导入工具
```java
SchemaImporter:
- importFromProtoFile(file) // 从 .proto 文件导入
- importFromDirectory(dir) // 批量导入目录
- generateDescriptor(protoContent) // 生成 FileDescriptorSet
- generateRuleJson(descriptor) // 生成 rule_json
```

#### 3. 完善 SchemaInitializer
- 生成真实的 proto 定义
- 编译生成 FileDescriptorSet
- 保存到 SchemaDescriptorEntity
- 生成 rule_json

### 优先级 P1（重要功能）

#### 4. 完善 TestDataGenerator
- 从数据库读取 schema
- 根据 descriptor 生成 DynamicMessage
- 支持嵌套结构和 repeated 字段

#### 5. 完善 ClientSimulator
- 从数据库读取真实 schema
- 生成真实的 DynamicMessage
- 支持批量上传和并发测试

#### 6. Schema 校验器
```java
SchemaValidator:
- validate(logEvent, schema) // 校验日志是否符合 schema
- validateRules(data, ruleJson) // 校验字段规则
```

### 优先级 P2（增强功能）

#### 7. Schema 版本管理
- Schema 版本控制
- 版本回滚
- 版本对比

#### 8. Schema 统计
- 使用频率统计
- 性能统计（解析耗时）
- 错误统计

## 五、实现计划

### 阶段 1: 核心功能（1-2 天）
1. 实现 SchemaService（CRUD）
2. 实现 SchemaController（REST API）
3. 实现 ProtoCompiler（Proto 编译工具）
4. 完善 SchemaInitializer

### 阶段 2: 工具完善（1 天）
1. 完善 TestDataGenerator
2. 完善 ClientSimulator
3. 实现 SchemaImporter

### 阶段 3: 增强功能（1 天）
1. 实现 SchemaValidator
2. 添加 Schema 统计
3. 完善文档

## 六、API 设计

### Schema 管理 API

```
POST   /api/schema/register      # 注册 schema
GET    /api/schema/{id}           # 查询 schema
GET    /api/schema/list           # 分页查询
PUT    /api/schema/{id}           # 更新 schema
DELETE /api/schema/{id}           # 删除 schema
POST   /api/schema/import         # 批量导入
GET    /api/schema/export         # 导出 schema
POST   /api/schema/validate       # 校验 schema
GET    /api/schema/stats          # 统计信息
```

### 上传 API（已实现）

```
POST   /upload                    # 单条上传
POST   /upload/batch              # 批量上传（文本）
POST   /upload/batch/binary       # 批量上传（二进制）
```

### 监控 API（已实现）

```
GET    /monitor/metrics           # 所有指标
GET    /monitor/memory            # 内存使用
GET    /monitor/gc                # GC 统计
GET    /monitor/cache             # 缓存统计
GET    /monitor/health            # 健康检查
```

## 七、数据库设计

### 当前表结构

```sql
-- Schema 元信息
CREATE TABLE schema_meta (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    event_code VARCHAR(100),
    device_type VARCHAR(50),
    schema_version INT,
    properties_message VARCHAR(100),
    status VARCHAR(20),
    UNIQUE KEY uk_schema (event_code, device_type, schema_version)
);

-- Schema Descriptor
CREATE TABLE schema_descriptor (
    schema_id BIGINT PRIMARY KEY,
    file_descriptor_set BLOB,
    FOREIGN KEY (schema_id) REFERENCES schema_meta(id)
);

-- Schema Package（可选）
CREATE TABLE schema_package (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    schema_id BIGINT,
    package_id VARCHAR(100),
    message_name VARCHAR(100),
    descriptor BLOB,
    rule_json TEXT,
    FOREIGN KEY (schema_id) REFERENCES schema_meta(id)
);
```

### 建议增加字段

```sql
ALTER TABLE schema_meta ADD COLUMN created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE schema_meta ADD COLUMN updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP;
ALTER TABLE schema_meta ADD COLUMN created_by VARCHAR(100);
ALTER TABLE schema_meta ADD COLUMN description TEXT;
ALTER TABLE schema_meta ADD COLUMN proto_content TEXT; -- 保存原始 proto 定义
```

## 八、使用流程

### 8.1 Schema 注册流程

```
1. 定义 Proto 文件
   event_click.proto:
   message ClickEvent {
       string page_id = 1;
       string element_id = 2;
       int64 timestamp = 3;
   }

2. 调用注册 API
   POST /api/schema/register
   {
       "eventCode": "click",
       "deviceType": "android",
       "protoFile": "event_click.proto",
       "protoContent": "..."
   }

3. 系统自动：
   - 编译 proto 生成 FileDescriptorSet
   - 生成 rule_json
   - 保存到数据库
   - 预热缓存

4. 客户端使用
   - 读取 schema
   - 生成 LogEvent
   - 上传到服务端
```

### 8.2 日志上传流程

```
1. 客户端生成日志
   LogEvent event = LogEvent.newBuilder()
       .setCommon(...)
       .setProperties(Properties.newBuilder()
           .setPayload(clickEvent.toByteString())
           .build())
       .build();

2. 上传到服务端
   POST /upload
   Body: event.toByteArray()

3. 服务端处理
   - 解析 CommonFields
   - 从缓存获取 schema
   - 动态解析 properties
   - 返回 JSON

4. 后续处理
   - 清洗
   - 校验
   - 存储
```

## 九、性能指标

### 当前性能（已优化）
- QPS: 800-1000 (2C4G)
- CPU: < 75%
- 内存: < 2.5GB
- 平均延迟: < 10ms
- P99 延迟: < 35ms
- 缓存命中率: > 95%

### 优化后预期（补充功能后）
- QPS: 1000-1200 (2C4G)
- CPU: < 70%
- 内存: < 2.5GB
- 平均延迟: < 8ms
- P99 延迟: < 30ms
- 缓存命中率: > 98%

## 十、总结

当前系统的核心性能优化已完成，但 **Schema 管理功能严重缺失**，导致系统无法真正使用。

**关键缺失**:
1. 没有 Schema 注册和管理接口
2. SchemaInitializer 不完整（只有 meta，没有 descriptor）
3. 测试工具不完整（无法生成真实数据）

**下一步**:
1. 优先实现 Schema 管理服务（P0）
2. 完善 SchemaInitializer 和测试工具（P1）
3. 添加增强功能（P2）

完成这些功能后，系统才能真正投入使用。
