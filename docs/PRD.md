# BUPT 智能充电桩调度计费系统 — 产品需求文档 (PRD)

> 版本：v2.0 | 日期：2026-05-07 | 作者：吕芳（资深PM） | 审阅：万寿帝君

---

## 1. 产品概述

### 1.1 产品愿景

在有限充电桩资源（5 桩）下，实现车主 **提交请求 → 排队等待 → 自动分配 → 充电计费 → 支付离场** 的全链路智能调度，同时为管理员提供中控监控、故障处置、账单管理能力。

### 1.2 核心痛点

| 痛点 | 描述 |
|------|------|
| 资源争抢 | 5 个桩，多车主竞争，需要公平排队而非先到先占 |
| 排队焦虑 | 车主不知道等多久、排第几 |
| 计费复杂 | 快充/慢充不同速率 + 超时停车费，人工算易出错 |
| 故障响应慢 | 桩坏了没人知道，影响排队调度 |
| 信息不透明 | 车主和管理员信息不对称，需要实时推送 |

### 1.3 用户画像

| 角色 | 代号 | 场景 | 核心诉求 |
|------|------|------|----------|
| 车主 | OWNER | 驾驶电动车到充电站，提交充电请求，等待分配，充电完成后支付离场 | 快速充电、知道排队位置、透明计费 |
| 管理员 | ADMIN | 监控充电站全局状态，处理故障，管理队列，查看报表 | 全局可视、故障快速响应、调度效率最大化 |

### 1.4 产品名称

**BUPT Charging Station**（北邮智能充电桩调度计费系统）

---

## 2. 核心业务流程

### 2.1 主流程（车主视角）

```
车主登录 → 选择车辆 → 提交充电请求（快充/慢充） → 进入队列等待
→ 系统自动分配空闲桩 → 开始充电会话 → 充电中（可主动结束）
→ 结束充电 → 生成账单（充电费 + 超时停车费） → 支付 → 记录离场
```

### 2.2 主流程（管理员视角）

```
管理员登录 → 中控面板（5 桩状态一览）
→ 查看双队列（快充队列、慢充队列）
→ 查看活跃会话 / 故障记录 / 未付账单 / 超时记录
→ 处理故障（报告故障 → 标记 FAULT → 解决后恢复 AVAILABLE）
→ 查看桩详情与历史故障
```

### 2.3 故障处理子流程

```
管理员发现异常 → 报告故障（填写描述） → 桩状态 → FAULT
→ 该桩活跃会话自动中断 → 故障记录入库
→ 管理员点击「解决」 → 桩状态 → AVAILABLE → 可重新接受调度
```

---

## 3. 角色定义

### 3.1 车主 (OWNER)

| 属性 | 说明 |
|------|------|
| 数据 | 用户名、加密密码、角色、名下车辆列表 |
| 操作 | 提交充电请求、查看排队状态、结束充电、支付账单、记录离场 |
| 权限 | 仅能操作自己的车辆、自己的会话、自己的账单 |

### 3.2 管理员 (ADMIN)

| 属性 | 说明 |
|------|------|
| 数据 | 用户名、加密密码、角色 |
| 操作 | 监控全部桩状态、查看所有队列、查看所有会话/账单/故障、报告/解决故障 |
| 权限 | 全局只读 + 故障写操作；不可代替车主提交请求 |

---

## 4. 功能模块表（MVP 版本）

| 模块 ID | 模块名 | 归属端 | 功能简述 | 优先级 | 状态 |
|---------|--------|--------|----------|--------|------|
| M01 | 身份认证 | 通用 | 登录/登出，双角色（OWNER/ADMIN），Spring Security + BCrypt | P0 | ✅ 已实现 |
| M02 | 车辆管理 | 车主 | 车主名下车辆列表，选择车辆提交请求 | P0 | ✅ 已实现 |
| M03 | 充电请求提交 | 车主 | 选择车辆+充电类型（FAST/SLOW），提交请求入队 | P0 | ✅ 已实现 |
| M04 | 排队队列 | 通用 | 快充/慢充双队列，FIFO 排队，容量上限 15 | P0 | ✅ 已实现 |
| M05 | 自动调度 | 系统 | 定时轮询空闲桩，从同类型队列队首取请求分配 | P0 | ✅ 已实现 |
| M06 | 充电会话 | 通用 | 会话生命周期（CHARGING→COMPLETED），记录电量/时长/费用 | P0 | ✅ 已实现 |
| M07 | 计费与账单 | 车主 | 结束充电自动生成账单（充电费+超时费），支付/查看明细 | P0 | ✅ 已实现 |
| M08 | 超时停车管理 | 系统 | 充电结束后检测停车超时（30min 免费），按时长计费 | P0 | ✅ 已实现 |
| M09 | 故障处理 | 管理员 | 报告故障（桩→FAULT）、中断会话、记录、解决恢复 | P1 | ✅ 已实现 |
| M10 | 中控面板 | 管理员 | 5 桩状态、双队列、活跃会话、故障列表、未付账单一览 | P0 | ✅ 已实现 |
| M11 | WebSocket 推送 | 系统 | 实时推送队列/会话/故障变更到两端，500ms 防抖 | P1 | ✅ 已实现 |
| M12 | 数据初始化 | 系统 | 启动时自动创建演示账号、桩、车辆数据 | P1 | ✅ 已实现 |

---

## 5. 业务规则

### 5.1 排队与调度规则

| 规则 ID | 描述 |
|---------|------|
| BR-01 | 队列分快充（FAST）和慢充（SLOW）两个独立队列，各自 FIFO |
| BR-02 | 快充类型请求只能分配到快充桩（P01/P02），慢充只能分配到慢充桩（P03/P04/P05） |
| BR-03 | 队列总容量 15（双队合计），超限拒绝新请求 |
| BR-04 | 同一用户/同一车辆不可同时有两个活跃请求 |
| BR-05 | 调度周期为固定间隔（由 SchedulingService 定时触发） |

### 5.2 充电与计费规则

| 规则 ID | 描述 |
|---------|------|
| BR-06 | 快充速率 1.0 kWh/min，慢充速率 0.33 kWh/min |
| BR-07 | 电价 0.8 元/kWh |
| BR-08 | 结束充电时自动计算电量 = 充电时长(min) × 速率，生成账单 |
| BR-09 | 充电结束后 30 分钟免费停车，超时按 0.5 元/分钟计费 |
| BR-10 | 账单状态：UNPAID → PAID（支付后） |

### 5.3 故障处理规则

| 规则 ID | 描述 |
|---------|------|
| BR-11 | 管理员可对任意桩报告故障，填写描述 |
| BR-12 | 报告故障时，若该桩有活跃充电会话，自动中断该会话 |
| BR-13 | 故障桩不可被调度分配新请求 |
| BR-14 | 管理员点击「解决」后，桩恢复 AVAILABLE |

### 5.4 安全规则

| 规则 ID | 描述 |
|---------|------|
| BR-15 | 所有页面需登录后访问 |
| BR-16 | /admin/** 仅 ADMIN 角色可访问 |
| BR-17 | /owner/** 仅 OWNER 角色可访问 |
| BR-18 | 密码 BCrypt 加密存储 |
| BR-19 | CSRF 保护（H2 控制台除外） |

---

## 6. 业务状态流转图

### 6.1 充电请求生命周期

```mermaid
stateDiagram-v2
    [*] --> QUEUED: 车主提交请求
    QUEUED --> ASSIGNED: 调度器分配空闲桩
    ASSIGNED --> CHARGING: 会话开始
    CHARGING --> COMPLETED: 主动结束充电
    CHARGING --> INTERRUPTED: 桩故障中断
    COMPLETED --> [*]
    INTERRUPTED --> [*]
    QUEUED --> CANCELLED: （预留）取消排队
    CANCELLED --> [*]
```

### 6.2 充电桩状态流转

```mermaid
stateDiagram-v2
    [*] --> AVAILABLE: 初始化
    AVAILABLE --> OCCUPIED: 分配会话
    OCCUPIED --> AVAILABLE: 会话结束
    AVAILABLE --> FAULT: 管理员报告故障
    OCCUPIED --> FAULT: 管理员报告故障（中断会话）
    FAULT --> AVAILABLE: 管理员解决故障
```

### 6.3 账单状态流转

```mermaid
stateDiagram-v2
    [*] --> UNPAID: 会话结束生成账单
    UNPAID --> PAID: 车主支付
    PAID --> [*]
```

### 6.4 超时停车记录流转

```mermaid
stateDiagram-v2
    [*] --> PARKING: 充电结束开始停车计时
    PARKING --> OVERTIME: 超过30分钟免费期
    OVERTIME --> PAID: 支付超时费
    PAID --> [*]
```

---

## 7. 实体关系一览

| 实体 | 核心属性 | 关联 |
|------|----------|------|
| User | username, password(BCrypt), role(OWNER/ADMIN) | 1:N Vehicle, 1:N ChargingRequest |
| Vehicle | plateNumber, type, batteryCapacity | N:1 User |
| ChargingPile | pileNumber, type(FAST/SLOW), status | 1:N ChargingSession, 1:N FaultRecord |
| ChargingRequest | status, submitTime | N:1 User, N:1 Vehicle, 1:1 ChargingSession |
| ChargingSession | startTime, endTime, energyConsumed, chargingCost | N:1 Pile, 1:1 Request, 1:1 Bill |
| Bill | billNumber, totalAmount, status | 1:1 Session, 1:N BillItem, 1:1 OvertimeRecord |
| BillItem | itemType, description, amount | N:1 Bill |
| FaultRecord | description, reportedAt, resolvedAt | N:1 Pile, N:1 User |
| QueueEntry | position, requestTime | 1:1 ChargingRequest |
| ParkingOvertimeRecord | overtimeMinutes, overtimeFee, status | 1:1 Session |

---

## 8. 已知缺口（待补）

| 缺口 | 优先级 | 说明 |
|------|--------|------|
| 取消排队功能 | P2 | 车主可主动取消排队请求 |
| RESTful API 层 | P1 | 目前纯 MVC + Thymeleaf，缺少 JSON API |
| 单元测试 | P1 | 无 JUnit 测试覆盖 |
| 全局异常处理 | P1 | 无统一 Result<T> 包装类、GlobalExceptionHandler |
| Swagger/OpenAPI 文档 | P2 | 无接口文档 |
| 数据库持久化 | P2 | H2 内存库，重启即丢失 |
| 日志与监控 | P2 | 无结构化日志 |
| 项目管理目录 | P2 | 缺标准项目目录结构图 |
