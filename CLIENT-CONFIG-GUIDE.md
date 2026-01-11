# 客户端 Schema 配置使用指南

## 概述

本系统支持通过 JSON 配置文件驱动客户端构建 LogEvent 数据。客户端无需硬编码字段定义，只需加载配置文件即可动态构建符合 Schema 的数据。

## 配置文件格式

### 完整配置示例

```json
{
  "eventCode": "page_view",
  "deviceType": "android",
  "schemaVersion": 1,
  "description": "Event: page_view for android",
  "properties": {
    "messageName": "PageViewProperties",
    "fields": [
      {
        "name": "page_url",
        "type": "string",
        "required": true,
        "repeated": false,
        "description": "page_url field",
        "fieldNumber": 1,
        "validation": {
          "maxLength": 1000
        }
      },
      {
        "name": "page_title",
        "type": "string",
        "required": true,
        "repeated": false,
        "description": "page_title field",
        "fieldNumber": 2
      },
      {
        "name": "duration",
        "type": "int64",
        "required": true,
        "repeated": false,
        "description": "duration field",
        "fieldNumber": 3
      }
    ]
  },
  "packages": [
    {
      "packageId": "user_info",
      "messageName": "UserInfo",
      "description": "Package: user_info",
      "fields": [
        {
          "name": "user_id",
          "type": "string",
          "required": true,
          "repeated": false,
          "fieldNumber": 1
        },
        {
          "name": "user_level",
          "type": "int32",
          "required": true,
          "repeated": false,
          "fieldNumber": 2
        }
      ]
    },
    {
      "packageId": "device_info",
      "messageName": "DeviceInfo",
      "description": "Package: device_info",
      "fields": [
        {
          "name": "device_model",
          "type": "string",
          "required": true,
          "repeated": false,
          "fieldNumber": 1
        },
        {
          "name": "os_version",
          "type": "string",
          "required": true,
          "repeated": false,
          "fieldNumber": 2
        }
      ]
    }
  ]
}
```

### 配置字段说明

#### 顶层字段

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| eventCode | string | 是 | 事件代码，标识事件类型 |
| deviceType | string | 是 | 设备类型 (android/ios) |
| schemaVersion | int | 是 | Schema 版本号 |
| description | string | 否 | 事件描述 |
| properties | MessageConfig | 是 | Properties 字段配置 |
| packages | PackageConfig[] | 否 | Packages 字段配置（可选） |

#### MessageConfig 字段

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| messageName | string | 是 | 消息名称 |
| fields | FieldConfig[] | 是 | 字段列表 |

#### PackageConfig 字段

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| packageId | string | 是 | Package ID，用于标识 package |
| messageName | string | 是 | 消息名称 |
| description | string | 否 | Package 描述 |
| fields | FieldConfig[] | 是 | 字段列表 |

#### FieldConfig 字段

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| name | string | 是 | 字段名称 |
| type | string | 是 | 字段类型 (string/int32/int64/double/float/bool) |
| required | boolean | 是 | 是否必填 |
| repeated | boolean | 是 | 是否重复（数组） |
| description | string | 否 | 字段描述 |
| fieldNumber | int | 是 | 字段编号 |
| validation | ValidationRule | 否 | 验证规则 |

#### ValidationRule 字段

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| minValue | long | 否 | 最小值（数值类型） |
| maxValue | long | 否 | 最大值（数值类型） |
| minLength | int | 否 | 最小长度（字符串类型） |
| maxLength | int | 否 | 最大长度（字符串类型） |
| pattern | string | 否 | 正则表达式（字符串类型） |
| enumValues | string[] | 否 | 枚举值（枚举类型） |

## 获取配置文件

### 方式1: 通过 API 获取

#### 根据 Schema ID 获取

```bash
curl http://localhost:8080/api/schema/{id}/config
```

#### 根据事件信息获取

```bash
curl "http://localhost:8080/api/schema/config?eventCode=page_view&deviceType=android&schemaVersion=1"
```

### 方式2: 导出为本地文件

```bash
# 导出配置并保存为文件
curl "http://localhost:8080/api/schema/config?eventCode=page_view&deviceType=android&schemaVersion=1" \
  -o page_view_android_v1.json
```

## 客户端使用配置

### Java 客户端示例

#### 1. 加载配置

```java
import com.sadalsuud.tracking.client.SchemaConfigLoader;

// 从文件加载
SchemaConfigLoader loader = SchemaConfigLoader.fromFile("page_view_android_v1.json");

// 或从 JSON 字符串加载
String json = "..."; // 从 API 获取的 JSON
SchemaConfigLoader loader = SchemaConfigLoader.fromJson(json);

// 查看配置信息
System.out.println("事件代码: " + loader.getEventCode());
System.out.println("设备类型: " + loader.getDeviceType());
System.out.println("Schema 版本: " + loader.getSchemaVersion());
System.out.println("Packages: " + loader.getPackageIds());
```

#### 2. 构建 Properties

```java
import com.google.protobuf.ByteString;
import java.util.HashMap;
import java.util.Map;

// 准备 Properties 字段数据
Map<String, Object> propertiesData = new HashMap<>();
propertiesData.put("page_url", "https://example.com/page1");
propertiesData.put("page_title", "首页");
propertiesData.put("duration", 5000L);

// 使用配置构建 Properties payload
ByteString propertiesPayload = loader.buildProperties(propertiesData);
```

#### 3. 构建 Packages

```java
// 构建 user_info package
Map<String, Object> userInfoData = new HashMap<>();
userInfoData.put("user_id", "user_12345");
userInfoData.put("user_level", 10);

ByteString userInfoPayload = loader.buildPackage("user_info", userInfoData);

// 构建 device_info package
Map<String, Object> deviceInfoData = new HashMap<>();
deviceInfoData.put("device_model", "Pixel 5");
deviceInfoData.put("os_version", "Android 12.0");

ByteString deviceInfoPayload = loader.buildPackage("device_info", deviceInfoData);
```

#### 4. 构建完整的 LogEvent

```java
import com.sadalsuud.tracking.proto.generated.LogProto;

LogProto.LogEvent event = LogProto.LogEvent.newBuilder()
    .setCommon(LogProto.CommonFields.newBuilder()
        .setEventCode(loader.getEventCode())
        .setDeviceType(loader.getDeviceType())
        .setSchemaVersion(loader.getSchemaVersion())
        .setChannel("app")
        .setUid("user_12345")
        .build())
    .setProperties(LogProto.Properties.newBuilder()
        .setPayload(propertiesPayload)
        .build())
    .addPackages(LogProto.Package.newBuilder()
        .setPackageId("user_info")
        .setPayload(userInfoPayload)
        .build())
    .addPackages(LogProto.Package.newBuilder()
        .setPackageId("device_info")
        .setPayload(deviceInfoPayload)
        .build())
    .build();
```

#### 5. 字段验证

```java
// 验证字段值是否符合配置要求
boolean valid = loader.validateField("page_url", "https://example.com");
if (!valid) {
    System.err.println("字段验证失败");
}

// 验证必填字段
boolean valid2 = loader.validateField("page_url", null);
if (!valid2) {
    System.err.println("必填字段不能为空");
}
```

### 完整示例代码

参考 `ClientSimulator.java` 中的实现：

```java
public class ClientSimulator {
    private SchemaConfigLoader configLoader;

    // 加载配置
    public void loadConfig(String configFilePath) throws Exception {
        this.configLoader = SchemaConfigLoader.fromFile(configFilePath);
    }

    // 使用配置生成日志
    public List<LogProto.LogEvent> generateLogsFromConfig(int count) throws Exception {
        List<LogProto.LogEvent> list = new ArrayList<>();

        for (int i = 0; i < count; i++) {
            // 构建 Properties
            Map<String, Object> propertiesData = new HashMap<>();
            propertiesData.put("page_url", "https://example.com/page" + i);
            propertiesData.put("page_title", "Page " + i);
            propertiesData.put("duration", 1000 + i);

            ByteString propertiesPayload = configLoader.buildProperties(propertiesData);

            // 构建 LogEvent
            LogProto.LogEvent.Builder eventBuilder = LogProto.LogEvent.newBuilder()
                .setCommon(...)
                .setProperties(LogProto.Properties.newBuilder()
                    .setPayload(propertiesPayload)
                    .build());

            // 构建 Packages
            for (String packageId : configLoader.getPackageIds()) {
                Map<String, Object> packageData = generatePackageData(packageId);
                ByteString packagePayload = configLoader.buildPackage(packageId, packageData);

                eventBuilder.addPackages(LogProto.Package.newBuilder()
                    .setPackageId(packageId)
                    .setPayload(packagePayload)
                    .build());
            }

            list.add(eventBuilder.build());
        }

        return list;
    }
}
```

## 服务端处理

### Properties 处理

服务端接收到 LogEvent 后，会根据配置动态反序列化 Properties：

```
LogEvent.properties.payload (bytes)
  -> 根据 PropertiesDescriptor 反序列化
  -> Map<String, Object> (JSON 格式)
```

最终输出：
```json
{
  "common": { ... },
  "properties": {
    "page_url": "https://example.com/page1",
    "page_title": "首页",
    "duration": 5000
  },
  "packages": [ ... ]
}
```

### Packages 处理

服务端会遍历每个 Package，根据对应的 PackageDescriptor 反序列化：

```
LogEvent.packages[i].payload (bytes)
  -> 根据 PackageDescriptor[packageId] 反序列化
  -> Map<String, Object> (JSON 格式)
```

最终输出：
```json
{
  "common": { ... },
  "properties": { ... },
  "packages": [
    {
      "package_id": "user_info",
      "data": {
        "user_id": "user_12345",
        "user_level": 10
      }
    },
    {
      "package_id": "device_info",
      "data": {
        "device_model": "Pixel 5",
        "os_version": "Android 12.0"
      }
    }
  ]
}
```

## 配置编辑指南

### 新增字段

在 `properties.fields` 或 `packages[i].fields` 中添加新字段：

```json
{
  "name": "new_field",
  "type": "string",
  "required": false,
  "repeated": false,
  "fieldNumber": 4,
  "validation": {
    "maxLength": 500
  }
}
```

**注意**:
- `fieldNumber` 必须唯一且递增
- 新字段建议设置为 `required: false`，保证向后兼容

### 新增 Package

在 `packages` 数组中添加新的 package：

```json
{
  "packageId": "payment_info",
  "messageName": "PaymentInfo",
  "description": "Package: payment_info",
  "fields": [
    {
      "name": "amount",
      "type": "double",
      "required": true,
      "repeated": false,
      "fieldNumber": 1
    },
    {
      "name": "currency",
      "type": "string",
      "required": true,
      "repeated": false,
      "fieldNumber": 2
    }
  ]
}
```

### 添加验证规则

根据字段类型添加相应的验证规则：

#### 字符串类型
```json
{
  "name": "email",
  "type": "string",
  "validation": {
    "minLength": 5,
    "maxLength": 100,
    "pattern": "^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$"
  }
}
```

#### 数值类型
```json
{
  "name": "age",
  "type": "int32",
  "validation": {
    "minValue": 0,
    "maxValue": 150
  }
}
```

#### 枚举类型
```json
{
  "name": "status",
  "type": "string",
  "validation": {
    "enumValues": ["pending", "processing", "completed", "failed"]
  }
}
```

## 最佳实践

### 1. 版本管理

- 当 Schema 发生不兼容变更时，递增 `schemaVersion`
- 保持旧版本配置可用，支持多版本共存

### 2. 字段设计

- 新增字段建议设置为可选 (`required: false`)
- 删除字段时保留字段号，避免冲突
- 使用清晰的字段命名，遵循命名规范

### 3. Packages 使用

- 根据业务场景合理划分 packages
- 将相关字段组织在同一个 package 中
- Package ID 建议使用下划线命名法 (如: `user_info`, `device_info`)

### 4. 验证规则

- 为关键字段添加验证规则
- 验证规则要与服务端保持一致
- 使用字段验证避免无效数据上传

### 5. 配置缓存

- 客户端应缓存配置文件，减少网络请求
- 定期检查配置更新（推荐：启动时检查）
- 配置变更时及时更新本地缓存

## 故障排查

### 问题1: 字段验证失败

**原因**: 字段值不符合验证规则

**解决**:
```java
// 使用 validateField 检查字段值
boolean valid = loader.validateField("page_url", value);
if (!valid) {
    // 检查验证规则并调整字段值
}
```

### 问题2: Package descriptor not found

**原因**: 服务端未配置对应的 package

**解决**:
1. 检查服务端是否注册了该 package
2. 确认 packageId 拼写正确
3. 查看服务端日志确认 package 加载状态

### 问题3: 反序列化失败

**原因**:
- 字段类型不匹配
- 必填字段缺失
- 字段编号冲突

**解决**:
1. 检查配置文件的字段定义
2. 确保字段值类型正确
3. 验证必填字段已提供

## 总结

通过 JSON 配置文件驱动的方式，客户端可以：

✅ **动态适配** - 无需修改代码即可支持新字段
✅ **统一管理** - 所有 Schema 定义集中在服务端
✅ **类型安全** - 配置文件提供字段类型和验证规则
✅ **易于维护** - 配置变更不影响客户端代码

这种设计实现了 Schema 的完全动态化，大大提升了系统的灵活性和可维护性。
