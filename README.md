# 一、业务背景与核心问题

## 1. 业务场景

- 多端埋点日志采集：
  - Android / iOS / HarmonyOS / PC
- **每日上传量：几十亿条**
- 单机配置偏低：
  - **2C2G / 2C4G**
- 埋点类型：
  - **事件（event）**
  - 同一事件在不同端：
    - 字段不同
    - 嵌套结构不同
    - 类型不同
- 埋点定义规模：
  - **1–3 万个 schema**
- 上传链路：
  - 客户端 → 接入服务 → 清洗服务 → 后续分析

------

## 2. 当前问题

### 2.1 旧方案（问题方案）

- 客户端 & 服务端 **强绑定 protobuf**
- 所有埋点字段 **塞进固定 proto**
- 清洗服务：
  - 需要根据 event_code 写大量 if / switch
  - 新增 / 修改埋点：
    - 需要服务端改代码
    - 重新上线
- 在高并发场景下：
  - proto 反序列化成本高
  - schema 数量大导致内存压力大

### 2.2 明确的硬约束

| 约束                         | 是否可变 |
| ---------------------------- | -------- |
| 不能使用 JSON 作为上传协议   | ❌        |
| 客户端埋点版本内 schema 不变 | ✅        |
| 服务端不能因埋点变化频繁上线 | ✅        |
| 日志可延迟校验               | ✅        |
| 上传服务只负责反序列化       | ✅        |

------

# 二、设计目标（必须同时满足）

### 1️⃣ 技术目标

- **动态 Schema**
- **数据动静分离**
- **极低 CPU / 内存占用**
- **避免反序列化风暴**
- **支持 1–3 万 schema**

### 2️⃣ 架构目标

- 客户端：
  - schema 固化
  - proto 强类型
- 服务端：
  - 不随客户端 proto 变更
  - 不感知具体字段
- 清洗 / 校验：
  - 完全配置驱动
  - 与上传服务解耦

------

# 三、最终总体方案（核心）

## ✅ 总体思路一句话版

> **协议层仍使用 Protobuf，但 Schema 从代码变成数据，由服务端运行时动态加载并反序列化。**

------

# 四、埋点数据模型设计

## 1. 埋点结构（数据动静结合）

```
LogEvent
├─ CommonFields      （强类型、必传）
├─ packages[]        （套餐字段，可选）
│   ├─ package_id
│   └─ payload(bytes)
└─ properties
    └─ payload(bytes)
```

------

## 2. 字段分层职责

### 2.1 CommonFields（静态）

- 用于：
  - 路由
  - schema 定位
  - 灰度 / 版本控制
- 字段示例：
  - event_code
  - device_type
  - schema_version
  - package_selector

👉 **一次反序列化即可拿到**

------

### 2.2 packages（半动态）

- 一组**固定字段组合**
- 例如：
  - 用户信息包
  - 页面信息包
  - AB 实验包
- 使用：
  - `package_id → descriptor`

👉 **按需反序列化**

------

### 2.3 properties（全动态）

- 每个 event 的核心字段
- 字段数量 / 嵌套结构变化最大
- 使用动态 proto 定义

👉 **完全配置驱动**

------

# 五、Schema 管理方案

## 1. Schema 数据库存储模型（H2 / MySQL）

### SchemaMeta（Schema 入口）

| 字段           | 说明     |
| -------------- | -------- |
| event_code     | 事件     |
| device_type    | 端       |
| schema_version | 版本     |
| status         | 是否启用 |

------

### SchemaPackage（核心）

| 字段         | 说明                        |
| ------------ | --------------------------- |
| schema_id    | 关联 meta                   |
| package_id   | 套餐标识                    |
| message_name | proto message               |
| descriptor   | FileDescriptorSet（二进制） |
| rule_json    | 字段规则                    |

------

## 2. rule_json（校验 & 生成）

```
{
  "fields": [
    {
      "name": "uid",
      "type": "string",
      "required": true,
      "maxLength": 64
    },
    {
      "name": "score",
      "type": "int",
      "min": 0,
      "max": 100
    }
  ]
}
```

用途：

- 校验
- 测试数据生成
- 后续清洗

------

# 六、服务端处理流程

## 1️⃣ 上传服务（高性能、无状态）

1. **反序列化 LogEvent**
2. 解析 CommonFields
3. 定位 schema
4. **按 package_selector 动态反序列化**
5. 输出统一 JSON（仅结构，不校验）

> ❗ 上传服务 **不做字段校验**

------

## 2️⃣ 动态反序列化核心技术

- 使用：
  - `FileDescriptorSet`
  - `DynamicMessage`
- Descriptor：
  - LRU 缓存
  - 按 schema_version 维度

------

## 3️⃣ 批量上传支持

- 客户端：
  - 多条日志 Base64
  - 逗号分隔
- 服务端：
  - 从 request stream 拼接
  - 逐条解析
- 避免：
  - 一次性加载巨大 payload

------

# 七、客户端测试 & 压测方案

## 1. 测试数据生成

- 从 H2 读取：
  - descriptor
  - rule_json
- 使用 `DynamicMessage.Builder`
- 自动生成：
  - 1–3 万 schema
  - 随机字段值

------

## 2. 并发发送

- 线程池控制：
  - QPS
  - 批量大小
- 支持：
  - 长时间压测
  - 峰值压测

------

# 八、性能与资源控制设计

## 1. CPU 优化

- 避免 JSON parse
- 避免反射
- 仅反序列化必要字段
- descriptor 只解析一次

------

## 2. 内存优化

- descriptor 以 bytes 存储
- LRU Cache
- DynamicMessage 即用即丢

------

## 3. 可观测性

- 每个 schema：
  - 反序列化耗时
  - 内存占用
- JVM：
  - GC 次数
  - Young / Old 占用
