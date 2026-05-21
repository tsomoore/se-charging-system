# BUPT 智能充电桩调度计费系统 — RESTful API 接口契约

> 版本：v1.0 | 日期：2026-05-07 | 设计：吕芳（后端架构师）
> 基础路径：`http://localhost:8080`

---

## 1. 规范约定

### 1.1 通用响应格式

所有 API 返回统一 JSON 结构：

```json
{
  "code": 200,
  "message": "success",
  "data": { },
  "timestamp": "2026-05-07T21:30:00"
}
```

### 1.2 错误码规范

| 状态码 | code | 含义 |
|--------|------|------|
| 200 | 200 | 成功 |
| 201 | 201 | 创建成功 |
| 400 | 400 | 请求参数错误 |
| 401 | 401 | 未认证 |
| 403 | 403 | 无权限 |
| 404 | 404 | 资源不存在 |
| 409 | 409 | 业务冲突（如重复提交、队列满） |
| 500 | 500 | 服务器内部错误 |

### 1.3 命名规范

- 路径：小写 + 连字符 (`/charging-requests`)
- 字段：camelCase (`plateNumber`, `totalAmount`)
- 时间：ISO 8601 (`2026-05-07T21:30:00`)
- 枚举：大写字符串 (`FAST`, `SLOW`, `CHARGING`, `UNPAID`)

### 1.4 分页规范

```json
{
  "code": 200,
  "message": "success",
  "data": {
    "content": [ ],
    "page": 0,
    "size": 20,
    "totalElements": 50,
    "totalPages": 3
  }
}
```

---

## 2. 认证接口

### 2.1 登录

```
POST /api/auth/login
Content-Type: application/x-www-form-urlencoded

参数：
  username  (必填)  用户名
  password  (必填)  密码

Response 200:
{
  "code": 200,
  "message": "登录成功",
  "data": {
    "username": "owner",
    "role": "OWNER",
    "displayName": "张三"
  }
}

Response 401:
{
  "code": 401,
  "message": "用户名或密码错误"
}
```

### 2.2 登出

```
POST /api/auth/logout

Response 200:
{
  "code": 200,
  "message": "已登出"
}
```

### 2.3 获取当前用户

```
GET /api/user/me

Response 200:
{
  "code": 200,
  "data": {
    "id": 1,
    "username": "owner",
    "role": "OWNER",
    "displayName": "张三"
  }
}
```

---

## 3. 车辆接口（OWNER）

### 3.1 获取我的车辆列表

```
GET /api/vehicles

Response 200:
{
  "code": 200,
  "data": [
    {
      "id": 1,
      "plateNumber": "京A12345",
      "type": "FAST",
      "batteryCapacity": 60.0,
      "createdAt": "2026-05-07T20:00:00"
    }
  ]
}
```

### 3.2 添加车辆

```
POST /api/vehicles
Content-Type: application/json

{
  "plateNumber": "京C99999",
  "type": "FAST",
  "batteryCapacity": 75.0
}

Response 201:
{
  "code": 201,
  "message": "车辆添加成功",
  "data": { "id": 3, "plateNumber": "京C99999", ... }
}

Response 409:
{
  "code": 409,
  "message": "车牌号重复"
}
```

### 3.3 删除车辆

```
DELETE /api/vehicles/{vehicleId}

Response 200:
{
  "code": 200,
  "message": "车辆已删除"
}
```

---

## 4. 充电请求接口（OWNER）

### 4.1 提交充电请求

```
POST /api/charging-requests
Content-Type: application/json

{
  "vehicleId": 1,
  "chargeType": "FAST"
}

Response 201:
{
  "code": 201,
  "message": "请求已提交，排队中",
  "data": {
    "requestId": 42,
    "status": "QUEUED",
    "queuePosition": 3,
    "estimatedWaitMinutes": 15
  }
}

Response 409（冲突）:
{
  "code": 409,
  "message": "该车辆已有活跃请求"
}
// 或
{
  "code": 409,
  "message": "队列已满，请稍后再试"
}
```

### 4.2 取消充电请求

```
DELETE /api/charging-requests/{requestId}

Response 200:
{
  "code": 200,
  "message": "请求已取消"
}

Response 409:
{
  "code": 409,
  "message": "请求已分配，无法取消"
}
```

### 4.3 查询我的活跃请求

```
GET /api/charging-requests/active

Response 200:
{
  "code": 200,
  "data": {
    "requestId": 42,
    "vehiclePlate": "京A12345",
    "chargeType": "FAST",
    "status": "QUEUED",
    "queuePosition": 2,
    "createdAt": "2026-05-07T21:15:00"
  }
}
// 无活跃请求时 data 为 null
```

---

## 5. 充电会话接口

### 5.1 获取我的活跃会话（OWNER）

```
GET /api/sessions/active

Response 200:
{
  "code": 200,
  "data": {
    "sessionId": 10,
    "pileNumber": "P01",
    "pileType": "FAST",
    "vehiclePlate": "京A12345",
    "status": "CHARGING",
    "startTime": "2026-05-07T21:20:00",
    "durationMinutes": 12,
    "energyConsumed": 12.0,
    "estimatedCost": 9.60
  }
}
// 无活跃会话时 data 为 null
```

### 5.2 结束充电（OWNER）

```
POST /api/sessions/{sessionId}/end

Response 200:
{
  "code": 200,
  "message": "充电已结束，账单已生成",
  "data": {
    "sessionId": 10,
    "billId": 8,
    "billNumber": "BIL-20260507-008",
    "totalAmount": 9.60,
    "chargingCost": 9.60,
    "overtimeFee": 0,
    "energyConsumed": 12.0,
    "chargedMinutes": 12
  }
}
```

### 5.3 记录离场（OWNER）

```
POST /api/sessions/{sessionId}/leave

Response 200:
{
  "code": 200,
  "message": "离场已记录"
}

Response 409:
{
  "code": 409,
  "message": "请先支付账单"
}
```

---

## 6. 账单接口（OWNER）

### 6.1 获取我的账单列表

```
GET /api/bills?page=0&size=10

Response 200:
{
  "code": 200,
  "data": {
    "content": [
      {
        "id": 8,
        "billNumber": "BIL-20260507-008",
        "totalAmount": 9.60,
        "paidAmount": 0,
        "status": "UNPAID",
        "sessionId": 10,
        "pileNumber": "P01",
        "createdAt": "2026-05-07T21:32:00"
      }
    ],
    "page": 0,
    "size": 10,
    "totalElements": 3,
    "totalPages": 1
  }
}
```

### 6.2 获取账单明细

```
GET /api/bills/{billId}

Response 200:
{
  "code": 200,
  "data": {
    "id": 8,
    "billNumber": "BIL-20260507-008",
    "totalAmount": 12.10,
    "paidAmount": 0,
    "status": "UNPAID",
    "session": {
      "id": 10,
      "pileNumber": "P01",
      "pileType": "FAST",
      "startTime": "2026-05-07T21:20:00",
      "endTime": "2026-05-07T21:32:00",
      "energyConsumed": 12.0,
      "chargingCost": 9.60
    },
    "items": [
      {
        "type": "CHARGING_FEE",
        "description": "充电费用：12.00 kWh × 0.80 元/kWh",
        "amount": 9.60
      },
      {
        "type": "OVERTIME_FEE",
        "description": "超时停车费：5 分钟 × 0.50 元/分钟",
        "amount": 2.50
      }
    ],
    "paidAt": null,
    "createdAt": "2026-05-07T21:32:00"
  }
}
```

### 6.3 支付账单

```
POST /api/bills/{billId}/pay

Response 200:
{
  "code": 200,
  "message": "支付成功",
  "data": {
    "billNumber": "BIL-20260507-008",
    "paidAmount": 12.10,
    "paidAt": "2026-05-07T21:35:00"
  }
}

Response 409:
{
  "code": 409,
  "message": "该账单已支付"
}
```

---

## 7. 队列接口

### 7.1 查询排队状态（OWNER 看自己位置）

```
GET /api/queue/mine

Response 200:
{
  "code": 200,
  "data": {
    "chargeType": "FAST",
    "queuePosition": 2,
    "totalInQueue": 4,
    "estimatedWaitMinutes": 10
  }
}
// 不在队列时 data 为 null
```

### 7.2 查询队列状态（ADMIN 看全局）

```
GET /api/admin/queue

Response 200:
{
  "code": 200,
  "data": {
    "fast": {
      "total": 3,
      "entries": [
        { "position": 1, "vehiclePlate": "京A12345", "ownerName": "张三", "waitMinutes": 12 },
        { "position": 2, "vehiclePlate": "京B67890", "ownerName": "李四", "waitMinutes": 5 }
      ]
    },
    "slow": {
      "total": 1,
      "entries": [
        { "position": 1, "vehiclePlate": "京C11111", "ownerName": "王五", "waitMinutes": 3 }
      ]
    },
    "totalCapacity": 15,
    "remainingCapacity": 11
  }
}
```

---

## 8. 管理员接口

### 8.1 中控面板概览

```
GET /api/admin/dashboard

Response 200:
{
  "code": 200,
  "data": {
    "piles": [
      {
        "id": 1,
        "pileNumber": "P01",
        "type": "FAST",
        "status": "OCCUPIED",
        "currentSession": {
          "id": 10,
          "vehiclePlate": "京A12345",
          "startTime": "2026-05-07T21:20:00"
        }
      }
    ],
    "stats": {
      "totalPiles": 5,
      "availableFast": 1,
      "availableSlow": 2,
      "faultCount": 0,
      "activeSessions": 2,
      "queuedRequests": 4,
      "unpaidBills": 3
    },
    "activeSessions": [ ... ],
    "unpaidBills": [ ... ],
    "unresolvedFaults": [ ... ]
  }
}
```

### 8.2 桩详情

```
GET /api/admin/piles/{pileId}

Response 200:
{
  "code": 200,
  "data": {
    "id": 1,
    "pileNumber": "P01",
    "type": "FAST",
    "status": "OCCUPIED",
    "currentSession": { ... },
    "faultHistory": [ ... ]
  }
}
```

### 8.3 报告故障

```
POST /api/admin/faults
Content-Type: application/json

{
  "pileId": 1,
  "description": "充电枪接触不良，无法启动"
}

Response 201:
{
  "code": 201,
  "message": "故障已报告",
  "data": {
    "faultId": 5,
    "pileNumber": "P01",
    "pileStatus": "FAULT",
    "interruptedSessionId": 10,
    "reportedAt": "2026-05-07T21:40:00"
  }
}
```

### 8.4 解决故障

```
POST /api/admin/faults/{faultId}/resolve

Response 200:
{
  "code": 200,
  "message": "故障已解决，P01 恢复可用",
  "data": {
    "faultId": 5,
    "pileNumber": "P01",
    "pileStatus": "AVAILABLE",
    "resolvedAt": "2026-05-07T21:50:00"
  }
}
```

### 8.5 强制终止会话

```
POST /api/admin/sessions/{sessionId}/force-stop

Response 200:
{
  "code": 200,
  "message": "会话已强制终止",
  "data": {
    "sessionId": 10,
    "pileNumber": "P01",
    "pileStatus": "AVAILABLE",
    "billNumber": "BIL-20260507-008-FORCE"
  }
}
```

### 8.6 所有会话列表

```
GET /api/admin/sessions?page=0&size=20&status=CHARGING

Response 200:
{
  "code": 200,
  "data": {
    "content": [ ... ],
    "page": 0,
    "size": 20,
    "totalElements": 15,
    "totalPages": 1
  }
}
```

### 8.7 所有账单列表

```
GET /api/admin/bills?page=0&size=20&status=UNPAID

Response 200:
{
  "code": 200,
  "data": {
    "content": [ ... ],
    "page": 0,
    "size": 20,
    "totalElements": 8,
    "totalPages": 1
  }
}
```

### 8.8 超时停车记录

```
GET /api/admin/overtime?page=0&size=20&status=UNPAID

Response 200:
{
  "code": 200,
  "data": {
    "content": [
      {
        "id": 3,
        "sessionId": 8,
        "vehiclePlate": "京A12345",
        "overtimeMinutes": 45,
        "overtimeFee": 22.50,
        "status": "UNPAID",
        "startedAt": "2026-05-07T20:00:00"
      }
    ],
    ...
  }
}
```

---

## 9. WebSocket 端点

| 端点 | 目标 | 推送内容 |
|------|------|----------|
| `/topic/piles` | 全体 | 桩状态变更事件 |
| `/topic/queue` | 全体 | 队列长度/位置变更事件 |
| `/topic/sessions` | 全体 | 会话生命周期事件（开始/结束/中断） |
| `/topic/bills` | 全体 | 账单生成事件 |
| `/topic/faults` | 全体 | 故障报告/解决事件 |
| `/topic/overtime` | 全体 | 超时停车记录更新事件 |
| `/user/queue/personal` | 指定用户 | 个人排队位置变更（仅推送该用户） |

**推送消息格式：**

```json
{
  "type": "SESSION_ENDED",
  "payload": {
    "sessionId": 10,
    "pileNumber": "P01",
    "pileStatus": "AVAILABLE"
  },
  "timestamp": "2026-05-07T21:32:00"
}
```

---

## 10. 接口清单总表

| 序号 | 方法 | 路径 | 角色 | 说明 |
|------|------|------|------|------|
| A01 | POST | `/api/auth/login` | ALL | 登录 |
| A02 | POST | `/api/auth/logout` | ALL | 登出 |
| A03 | GET | `/api/user/me` | ALL | 当前用户信息 |
| V01 | GET | `/api/vehicles` | OWNER | 我的车辆列表 |
| V02 | POST | `/api/vehicles` | OWNER | 添加车辆 |
| V03 | DELETE | `/api/vehicles/{id}` | OWNER | 删除车辆 |
| R01 | POST | `/api/charging-requests` | OWNER | 提交充电请求 |
| R02 | DELETE | `/api/charging-requests/{id}` | OWNER | 取消充电请求 |
| R03 | GET | `/api/charging-requests/active` | OWNER | 查询活跃请求 |
| S01 | GET | `/api/sessions/active` | OWNER | 我的活跃会话 |
| S02 | POST | `/api/sessions/{id}/end` | OWNER | 结束充电 |
| S03 | POST | `/api/sessions/{id}/leave` | OWNER | 记录离场 |
| B01 | GET | `/api/bills` | OWNER | 我的账单列表 |
| B02 | GET | `/api/bills/{id}` | OWNER | 账单明细 |
| B03 | POST | `/api/bills/{id}/pay` | OWNER | 支付账单 |
| Q01 | GET | `/api/queue/mine` | OWNER | 我的排队位置 |
| Q02 | GET | `/api/admin/queue` | ADMIN | 全局队列状态 |
| M01 | GET | `/api/admin/dashboard` | ADMIN | 中控面板概览 |
| M02 | GET | `/api/admin/piles/{id}` | ADMIN | 桩详情 |
| M03 | POST | `/api/admin/faults` | ADMIN | 报告故障 |
| M04 | POST | `/api/admin/faults/{id}/resolve` | ADMIN | 解决故障 |
| M05 | POST | `/api/admin/sessions/{id}/force-stop` | ADMIN | 强制终止会话 |
| M06 | GET | `/api/admin/sessions` | ADMIN | 全部会话列表 |
| M07 | GET | `/api/admin/bills` | ADMIN | 全部账单列表 |
| M08 | GET | `/api/admin/overtime` | ADMIN | 超时停车记录 |

> **共 27 个 API + 7 个 WebSocket 端点**
