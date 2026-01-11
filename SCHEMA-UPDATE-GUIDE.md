# 埋点配置和套餐更新指南

## 概述

系统支持通过 JSON 配置来管理埋点配置（Properties）和套餐（Packages）。所有配置都存储在数据库中，支持在线查看和更新。

## 数据库存储

### 1. 埋点配置（Properties）

存储位置：`schema_meta` 表

| 字段 | 类型 | 说明 |
|------|------|------|
| id | Long | 主键 |
| event_code | String | 事件代码 |
| device_type | String | 设备类型 |
| schema_version | Integer | Schema 版本 |
| properties_message | String | Properties 消息名称 |
| properties_json | CLOB | **Properties 配置 JSON**（可读可编辑） |
| status | String | 状态 |

### 2. 套餐配置（Packages）

存储位置：`schema_package` 表

| 字段 | 类型 | 说明 |
|------|------|------|
| id | Long | 主键 |
| schema_id | Long | 关联的 Schema ID |
| package_id | String | 套餐 ID |
| message_name | String | 套餐消息名称 |
| descriptor | BLOB | Protobuf 二进制描述符 |
| package_json | CLOB | **套餐配置 JSON**（可读可编辑） |

## API 接口

### 1. 查看 Properties JSON

#### 请求
```bash
GET /api/schema/{id}/properties-json
```

#### 响应示例
```json
{
  "messageName": "Event1Properties",
  "fields": [
    {
      "name": "timestamp",
      "type": "int64",
      "required": true,
      "repeated": false,
      "description": "timestamp field",
      "fieldNumber": 1,
      "validation": {
        "minValue": -9223372036854775808,
        "maxValue": 9223372036854775807
      }
    },
    {
      "name": "event_id",
      "type": "string",
      "required": true,
      "repeated": false,
      "description": "event_id field",
      "fieldNumber": 2,
      "validation": {
        "maxLength": 1000
      }
    }
  ]
}
```

### 2. 更新 Properties JSON

#### 请求
```bash
PUT /api/schema/{id}/properties-json
Content-Type: application/json

{
  "messageName": "Event1Properties",
  "fields": [
    {
      "name": "timestamp",
      "type": "int64",
      "required": true,
      "repeated": false,
      "description": "事件时间戳",
      "fieldNumber": 1
    },
    {
      "name": "event_id",
      "type": "string",
      "required": true,
      "repeated": false,
      "description": "事件ID",
      "fieldNumber": 2
    },
    {
      "name": "user_action",
      "type": "string",
      "required": false,
      "repeated": false,
      "description": "用户操作类型",
      "fieldNumber": 3
    }
  ]
}
```

#### 响应
```json
{
  "success": true,
  "message": "Properties JSON updated successfully"
}
```

### 3. 查看 Schema 的所有 Packages

#### 请求
```bash
GET /api/schema/{id}/packages
```

#### 响应示例
```json
[
  {
    "id": 1001,
    "schemaId": 1,
    "packageId": "user_info",
    "messageName": "UserInfo",
    "packageJson": "{...}"
  },
  {
    "id": 1002,
    "schemaId": 1,
    "packageId": "device_info",
    "messageName": "DeviceInfo",
    "packageJson": "{...}"
  }
]
```

### 4. 查看 Package JSON

#### 请求
```bash
GET /api/schema/package/{packageId}/json
```

**注意**: 这里的 `packageId` 是数据库主键 ID，不是 package_id 字段。

#### 响应示例
```json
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
      "description": "user_id field",
      "fieldNumber": 1,
      "validation": {
        "maxLength": 1000
      }
    },
    {
      "name": "user_name",
      "type": "string",
      "required": true,
      "repeated": false,
      "description": "user_name field",
      "fieldNumber": 2
    }
  ]
}
```

### 5. 更新 Package JSON

#### 请求
```bash
PUT /api/schema/package/{packageId}/json
Content-Type: application/json

{
  "packageId": "user_info",
  "messageName": "UserInfo",
  "description": "用户信息套餐",
  "fields": [
    {
      "name": "user_id",
      "type": "string",
      "required": true,
      "repeated": false,
      "description": "用户ID",
      "fieldNumber": 1
    },
    {
      "name": "user_name",
      "type": "string",
      "required": false,
      "repeated": false,
      "description": "用户名称",
      "fieldNumber": 2
    },
    {
      "name": "user_email",
      "type": "string",
      "required": false,
      "repeated": false,
      "description": "用户邮箱",
      "fieldNumber": 3
    }
  ]
}
```

#### 响应
```json
{
  "success": true,
  "message": "Package JSON updated successfully"
}
```

## 使用场景

### 场景1: 修改 Properties 字段

假设要给 `event_1` 的 Properties 添加一个新字段 `page_url`。

#### 步骤1: 获取 Schema ID

```bash
# 查询 event_1 的 android 版本
curl "http://localhost:8080/api/schema/config?eventCode=event_1&deviceType=android&schemaVersion=1"
```

从响应中获取 Schema ID（假设为 1）。

#### 步骤2: 获取当前 Properties JSON

```bash
curl http://localhost:8080/api/schema/1/properties-json | jq . > properties.json
```

#### 步骤3: 编辑 JSON 文件

编辑 `properties.json`，添加新字段：

```json
{
  "messageName": "Event1Properties",
  "fields": [
    {
      "name": "timestamp",
      "type": "int64",
      "required": true,
      "repeated": false,
      "description": "timestamp field",
      "fieldNumber": 1
    },
    {
      "name": "event_id",
      "type": "string",
      "required": true,
      "repeated": false,
      "description": "event_id field",
      "fieldNumber": 2
    },
    {
      "name": "page_url",
      "type": "string",
      "required": false,
      "repeated": false,
      "description": "页面URL",
      "fieldNumber": 3,
      "validation": {
        "maxLength": 2000
      }
    }
  ]
}
```

#### 步骤4: 更新配置

```bash
curl -X PUT http://localhost:8080/api/schema/1/properties-json \
  -H "Content-Type: application/json" \
  -d @properties.json
```

#### 步骤5: 验证更新

```bash
# 查看完整配置（包含更新后的 properties）
curl "http://localhost:8080/api/schema/config?eventCode=event_1&deviceType=android&schemaVersion=1" | jq .properties
```

### 场景2: 修改 Package 字段

假设要修改 `user_info` 套餐，添加 `user_level` 字段。

#### 步骤1: 获取 Schema 的所有 Packages

```bash
curl http://localhost:8080/api/schema/1/packages | jq .
```

从响应中找到 `user_info` 的数据库 ID（假设为 1001）。

#### 步骤2: 获取当前 Package JSON

```bash
curl http://localhost:8080/api/schema/package/1001/json | jq . > user_info.json
```

#### 步骤3: 编辑 JSON 文件

编辑 `user_info.json`，添加新字段：

```json
{
  "packageId": "user_info",
  "messageName": "UserInfo",
  "description": "用户信息套餐",
  "fields": [
    {
      "name": "user_id",
      "type": "string",
      "required": true,
      "repeated": false,
      "description": "用户ID",
      "fieldNumber": 1
    },
    {
      "name": "user_name",
      "type": "string",
      "required": false,
      "repeated": false,
      "description": "用户名称",
      "fieldNumber": 2
    },
    {
      "name": "user_level",
      "type": "int32",
      "required": false,
      "repeated": false,
      "description": "用户等级",
      "fieldNumber": 3,
      "validation": {
        "minValue": 1,
        "maxValue": 100
      }
    }
  ]
}
```

#### 步骤4: 更新配置

```bash
curl -X PUT http://localhost:8080/api/schema/package/1001/json \
  -H "Content-Type: application/json" \
  -d @user_info.json
```

#### 步骤5: 验证更新

```bash
# 查看完整配置（包含更新后的 package）
curl "http://localhost:8080/api/schema/config?eventCode=event_1&deviceType=android&schemaVersion=1" | jq '.packages[] | select(.packageId=="user_info")'
```

## 更新注意事项

### 1. 字段编号（fieldNumber）

- **不能修改已有字段的编号** - 会破坏向后兼容性
- **新增字段必须使用新的编号** - 递增分配
- **删除字段时保留编号** - 避免编号冲突

### 2. 字段类型

- **不能修改已有字段的类型** - 会导致反序列化失败
- **新增字段时选择合适的类型** - 无法轻易更改

### 3. 必填字段（required）

- **谨慎将字段改为必填** - 可能导致旧数据验证失败
- **建议新字段设为可选** - 保证向后兼容

### 4. 缓存更新

- 更新配置后，系统会**自动清除缓存**
- 下次请求时会重新加载最新配置
- 无需重启服务

### 5. 消息名称（messageName）

- 通常**不建议修改** messageName
- 如果修改，需要同步更新客户端代码

## 批量更新示例

### 批量修改多个 Schema 的 Properties

```bash
#!/bin/bash

# 获取所有 Schema
schemas=$(curl -s "http://localhost:8080/api/schema/all")

# 遍历每个 Schema
echo "$schemas" | jq -c '.[]' | while read schema; do
  id=$(echo $schema | jq -r '.id')
  eventCode=$(echo $schema | jq -r '.eventCode')

  echo "Processing Schema ID: $id, Event: $eventCode"

  # 获取当前配置
  current_json=$(curl -s "http://localhost:8080/api/schema/$id/properties-json")

  # 修改配置（这里添加一个新字段 common_field）
  updated_json=$(echo $current_json | jq '.fields += [{
    "name": "common_field",
    "type": "string",
    "required": false,
    "repeated": false,
    "description": "通用字段",
    "fieldNumber": 99
  }]')

  # 更新配置
  curl -X PUT "http://localhost:8080/api/schema/$id/properties-json" \
    -H "Content-Type: application/json" \
    -d "$updated_json"

  echo "Updated Schema ID: $id"
done
```

## 数据库直接查看

### 查看 Properties JSON

```sql
SELECT
  id,
  event_code,
  device_type,
  schema_version,
  properties_json
FROM schema_meta
WHERE event_code = 'event_1' AND device_type = 'android';
```

### 查看 Package JSON

```sql
SELECT
  sp.id,
  sp.schema_id,
  sp.package_id,
  sp.message_name,
  sp.package_json,
  sm.event_code,
  sm.device_type
FROM schema_package sp
JOIN schema_meta sm ON sp.schema_id = sm.id
WHERE sp.package_id = 'user_info'
LIMIT 10;
```

## 故障排查

### 问题1: 更新后配置未生效

**原因**: 缓存未清除

**解决**:
```bash
# 清空所有缓存（重启服务）
# 或手动清除特定 Schema 的缓存
curl -X DELETE "http://localhost:8080/api/schema/{id}/cache"
```

### 问题2: JSON 格式错误

**原因**: JSON 格式不正确

**解决**:
```bash
# 验证 JSON 格式
cat properties.json | jq .

# 如果有错误，jq 会提示
```

### 问题3: 字段编号冲突

**错误示例**:
```json
{
  "fields": [
    {"name": "field1", "fieldNumber": 1},
    {"name": "field2", "fieldNumber": 1}  // 错误：编号重复
  ]
}
```

**解决**: 确保每个字段的 `fieldNumber` 唯一且递增。

### 问题4: Package ID 未找到

**原因**: 使用了错误的 ID（使用了 package_id 而非数据库主键 id）

**解决**:
```bash
# 先获取 Package 列表，找到数据库主键 ID
curl http://localhost:8080/api/schema/1/packages

# 使用返回的 id 字段（不是 packageId 字段）
curl http://localhost:8080/api/schema/package/{id}/json
```

## 总结

通过将配置存储为 JSON 格式，系统实现了：

✅ **可视化管理** - 直接查看和编辑配置
✅ **版本控制** - 可以将 JSON 配置纳入版本控制
✅ **批量操作** - 支持脚本批量更新配置
✅ **向后兼容** - 遵循 Protobuf 兼容性规则
✅ **实时生效** - 更新后自动清除缓存

建议在生产环境中：
- 在测试环境验证配置更改
- 做好配置备份
- 遵循字段编号规则
- 谨慎修改已有字段
