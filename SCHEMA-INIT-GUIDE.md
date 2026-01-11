# Schema 初始化说明

## 自动初始化配置

系统启动时会自动初始化埋点配置和套餐数据。

### 生成规模

- **埋点配置**: 5000 种事件 × 4 种设备类型 = **20000 个埋点配置**
- **套餐数量**: 6 个通用套餐
- **设备类型**: `android`, `ios`, `harmonyos`, `pc`

### 套餐列表

每个埋点配置会随机关联 2-4 个套餐：

| 套餐 ID | 套餐名称 | 字段 |
|---------|----------|------|
| `user_info` | UserInfo | user_id, user_name, user_level, vip_level, register_time |
| `device_info` | DeviceInfo | device_id, device_model, brand, screen_width, screen_height, os_version |
| `location_info` | LocationInfo | country, province, city, latitude, longitude |
| `network_info` | NetworkInfo | network_type, carrier, ip_address, connection_speed |
| `app_info` | AppInfo | app_version, app_channel, package_name, build_number |
| `system_info` | SystemInfo | cpu_model, memory_size, storage_size, battery_level |

### 初始化流程

1. **检查数据库** - 如果已有数据，跳过初始化
2. **生成埋点配置** - 按照事件编号和设备类型生成
3. **关联套餐** - 每个埋点随机关联 2-4 个套餐
4. **保存到数据库** - 保存到 H2 内存数据库

### 启动日志示例

```
2026-01-11 14:30:00.123  INFO [...] : Starting schema initialization...
2026-01-11 14:30:00.124  INFO [...] : Generating 5000 events × 4 device types = 20000 schemas with 6 packages...
2026-01-11 14:30:05.456  INFO [...] : Progress: 1000/20000 schemas created, 2800 packages created, elapsed: 5332ms
2026-01-11 14:30:10.789  INFO [...] : Progress: 2000/20000 schemas created, 5600 packages created, elapsed: 10665ms
...
2026-01-11 14:31:45.123  INFO [...] : Schema initialization completed: 20000 schemas, 56000 packages created in 104999ms
```

### 配置开关

通过配置文件控制是否启用初始化：

```yaml
# application.yml
schema:
  init:
    enabled: true  # 设置为 false 可禁用初始化
```

### 查看生成的配置

#### 1. 通过 API 查看统计

```bash
# 查看统计信息
curl http://localhost:8080/api/schema/stats
```

响应示例：
```json
{
  "totalCount": 20000,
  "activeCount": 20000,
  "inactiveCount": 0
}
```

#### 2. 查看所有埋点配置

```bash
# 分页查询（前20条）
curl "http://localhost:8080/api/schema/list?page=0&size=20"
```

#### 3. 导出具体配置（含套餐）

```bash
# 导出 event_1 android 的配置（包含 properties 和 packages）
curl "http://localhost:8080/api/schema/config?eventCode=event_1&deviceType=android&schemaVersion=1"
```

响应示例：
```json
{
  "eventCode": "event_1",
  "deviceType": "android",
  "schemaVersion": 1,
  "description": "Event: event_1 for android",
  "properties": {
    "messageName": "Event1Properties",
    "fields": [
      {
        "name": "timestamp",
        "type": "int64",
        "required": true,
        "repeated": false,
        "fieldNumber": 1
      },
      {
        "name": "event_id",
        "type": "string",
        "required": true,
        "repeated": false,
        "fieldNumber": 2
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
      "fields": [...]
    }
  ]
}
```

### 数据库表结构

初始化后的数据保存在以下表中：

1. **schema_meta** - 埋点元信息（20000 条记录）
   - event_code: 事件代码
   - device_type: 设备类型
   - schema_version: 版本号
   - properties_message: Properties 消息名称

2. **schema_descriptor** - Properties Descriptor（20000 条记录）
   - schema_id: 关联 schema_meta
   - file_descriptor_set: Protobuf FileDescriptorSet（二进制）

3. **schema_package** - 套餐信息（约 50000-80000 条记录，因为每个 schema 关联 2-4 个套餐）
   - schema_id: 关联 schema_meta
   - package_id: 套餐 ID
   - message_name: 套餐消息名称
   - descriptor: Protobuf FileDescriptorSet（二进制）

### 性能预估

- **初始化时间**: 约 1.5-2 分钟（取决于机器性能）
- **内存占用**: 约 500-800 MB（H2 内存数据库）
- **磁盘占用**: 如果使用文件数据库，约 200-300 MB

### 禁用初始化

如果不需要自动初始化（例如生产环境），可以在配置文件中禁用：

```yaml
schema:
  init:
    enabled: false
```

或通过启动参数：

```bash
java -jar app.jar --schema.init.enabled=false
```

### 清空数据重新初始化

如果需要重新初始化数据：

1. 停止应用
2. 删除 H2 数据库文件（如果使用文件模式）或重启应用（内存模式自动清空）
3. 重新启动应用，系统会检测到数据库为空并重新初始化

### 自定义初始化

如果需要修改初始化配置（事件数量、套餐定义等），请编辑：

```
src/main/java/com/sadalsuud/tracking/schema/SchemaInitializer.java
```

关键配置项：
- `eventCount = 5000` - 事件数量
- `DEVICE_TYPES` - 设备类型数组
- `PACKAGES` - 套餐定义数组

### 验证初始化结果

启动后执行以下命令验证：

```bash
# 1. 检查 schema 总数
curl http://localhost:8080/api/schema/stats

# 2. 查看第一个配置（含套餐）
curl "http://localhost:8080/api/schema/config?eventCode=event_1&deviceType=android&schemaVersion=1" | jq .

# 3. 检查不同设备类型
for device in android ios harmonyos pc; do
  echo "=== $device ==="
  curl -s "http://localhost:8080/api/schema/config?eventCode=event_1&deviceType=$device&schemaVersion=1" | jq '.deviceType, .packages[].packageId'
done
```

### 故障排查

#### 问题1: 初始化时间过长

**原因**: 生成 20000 个配置需要时间

**解决**:
- 正常情况下需要 1.5-2 分钟
- 如需加快，可以减少 `eventCount`
- 或禁用初始化，使用 API 按需注册

#### 问题2: 内存不足

**原因**: H2 内存数据库占用内存较大

**解决**:
- 增加 JVM 堆内存：`-Xmx4g`
- 或切换到文件数据库模式

#### 问题3: 配置中没有 packages

**原因**:
- 初始化失败
- SchemaPackageRepository 未正确保存

**解决**:
- 检查启动日志中的错误信息
- 查看数据库表 `schema_package` 是否有数据
- 确认 DescriptorBuilder 是否正确加载 packages

## 总结

启动初始化功能可以快速生成大量测试数据，便于开发和测试。生产环境建议：

✅ 禁用自动初始化 (`schema.init.enabled=false`)
✅ 使用 API 按需注册真实的埋点配置
✅ 使用持久化数据库（MySQL）而非内存数据库
