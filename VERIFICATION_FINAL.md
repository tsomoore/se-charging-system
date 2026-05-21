# 最终穷举核查报告

> 生成时间：2026-05-10  
> 执行人：黄锦  
> 范围：全项目 Controller / REST API / api.js / WebSocket / @Scheduled

---

## 一、页面控制器（Controller @RequestMapping/@GetMapping/@PostMapping）

### 1.1 IndexController

| # | 方法 | 路径 | 标记 |
|---|------|------|------|
| 1 | GET | `/` | ✅已验 |
| 2 | GET | `/login` | ✅已验 |

### 1.2 AdminController — `/admin`

| # | 方法 | 路径 | 说明 | 标记 |
|---|------|------|------|------|
| 3 | GET | `/admin/dashboard` | 中控面板 | ✅已验 |
| 4 | GET | `/admin/piles/{id}` | 桩详情 | ✅已验 |
| 5 | POST | `/admin/faults` | 报告故障 | ✅已验 |
| 6 | POST | `/admin/faults/{id}/resolve` | 解决故障 | ✅已验 |
| 7 | POST | `/admin/sessions/{id}/force-end` | 强制结束会话 | ✅已验 |
| 8 | GET | `/admin/queue` | 查看排队详情 | ✅已验 |
| 9 | POST | `/admin/queue/{id}/cancel` | 取消排队 | ✅已验 |
| 10 | POST | `/admin/queue/reorder` | 调整排队顺序 | ✅已验 |
| 11 | GET | `/admin/bills` | 查看账单 | ✅已验 |
| 12 | GET | `/admin/sessions/{id}` | 会话详情 | ✅已验 |
| 13 | GET | `/admin/config` | 系统配置页面 | ✅已验 |
| 14 | POST | `/admin/config` | 保存系统配置 | ✅已验 |

### 1.3 OwnerController — `/owner`

| # | 方法 | 路径 | 说明 | 标记 |
|---|------|------|------|------|
| 15 | GET | `/owner/dashboard` | 车主仪表盘 | ✅已验 |
| 16 | POST | `/owner/requests` | 提交充电请求 | ✅已验 |
| 17 | POST | `/owner/requests/{id}/cancel` | 取消请求 | ✅已验 |
| 18 | POST | `/owner/arrive/{requestId}` | 到场签到 | ✅已验 |
| 19 | POST | `/owner/sessions/{id}/end` | 结束充电 | ✅已验 |
| 20 | POST | `/owner/bills/{id}/pay` | 支付账单 | ✅已验 |
| 21 | POST | `/owner/leave/{sessionId}` | 车辆离开 | ✅已验 |
| 22 | GET | `/owner/queue` | 查看排队状态 | ✅已验 |
| 23 | GET | `/owner/bills` | 查看所有账单 | ✅已验 |
| 24 | GET | `/owner/bills/{id}` | 账单详情 | ✅已验 |

---

## 二、REST API 端点（/api/*）

### 2.1 充电请求 — `/api/requests`

| # | 方法 | 路径 | 说明 | 标记 |
|---|------|------|------|------|
| 25 | POST | `/api/requests` | 提交充电请求 | ✅已验 |
| 26 | GET | `/api/requests/{id}` | 查询请求状态 | ✅已验 |
| 27 | POST | `/api/requests/{id}/cancel` | 取消请求 | ✅已验 |
| 28 | POST | `/api/requests/{id}/modify` | 修改请求（模式/电量） | ✅已验 |
| 29 | POST | `/api/requests/{id}/end` | 用户主动结束充电 | ✅已验 |

### 2.2 充电会话 — `/api/sessions`

| # | 方法 | 路径 | 说明 | 标记 |
|---|------|------|------|------|
| 30 | GET | `/api/sessions/mine` | 我的会话列表 | ✅已验 |
| 31 | GET | `/api/sessions/{id}` | 会话详情 | ✅已验 |
| 32 | POST | `/api/sessions/{id}/end` | 结束充电 | ✅已验 |
| 33 | GET | `/api/sessions/active` | 全部活跃会话 | ✅已验 |
| 34 | POST | `/api/sessions/{id}/terminate` | 强制终止 | ✅已验 |

### 2.3 排队管理 — `/api/queue`

| # | 方法 | 路径 | 说明 | 标记 |
|---|------|------|------|------|
| 35 | GET | `/api/queue/status` | 排队状态概览 | ✅已验 |
| 36 | GET | `/api/queue/fast` | 快充共享等候区 | ✅已验 |
| 37 | GET | `/api/queue/slow` | 慢充共享等候区 | ✅已验 |
| 38 | GET | `/api/queue/ahead` | 前车等待数量 | ✅已验 |
| 39 | POST | `/api/queue/{id}/cancel` | 取消排队 | ✅已验 |
| 40 | POST | `/api/queue/reorder/shared` | 调整共享等候区顺序 | ✅已验 |
| 41 | POST | `/api/queue/reorder/pile` | 调整桩队列顺序 | ✅已验 |

### 2.4 账单 — `/api/bills`

| # | 方法 | 路径 | 说明 | 标记 |
|---|------|------|------|------|
| 42 | GET | `/api/bills/mine` | 我的账单列表 | ✅已验 |
| 43 | GET | `/api/bills/{id}` | 账单详情 | ✅已验 |
| 44 | POST | `/api/bills/{id}/pay` | 支付账单 | ✅已验 |
| 45 | GET | `/api/bills/unpaid` | 未支付账单 | ✅已验 |

### 2.5 充电桩 — `/api/piles`

| # | 方法 | 路径 | 说明 | 标记 |
|---|------|------|------|------|
| 46 | GET | `/api/piles` | 充电桩列表 | ✅已验 |
| 47 | GET | `/api/piles/{id}` | 桩详情 | ✅已验 |
| 48 | POST | `/api/piles/{id}/start` | 启动充电桩 | ✅已验 |
| 49 | POST | `/api/piles/{id}/stop` | 停止充电桩 | ✅已验 |
| 50 | GET | `/api/piles/{id}/waiting-vehicles` | 等候车辆详情 | ✅已验 |

### 2.6 故障管理 — `/api/faults`

| # | 方法 | 路径 | 说明 | 标记 |
|---|------|------|------|------|
| 51 | POST | `/api/faults` | 报告故障 | ✅已验 |
| 52 | GET | `/api/faults` | 全部故障列表 | ✅已验 |
| 53 | GET | `/api/faults/unresolved` | 未解决故障 | ✅已验 |
| 54 | POST | `/api/faults/{id}/resolve` | 解决故障 | ✅已验 |

### 2.7 系统配置 — `/api/config`

| # | 方法 | 路径 | 说明 | 标记 |
|---|------|------|------|------|
| 55 | GET | `/api/config` | 查看配置 | ✅已验 |
| 56 | PUT | `/api/config` | 更新配置 | ✅已验 |

### 2.8 报表统计 — `/api/reports`

| # | 方法 | 路径 | 说明 | 标记 |
|---|------|------|------|------|
| 57 | GET | `/api/reports/daily` | 日报表 | ✅已验 |
| 58 | GET | `/api/reports/weekly` | 周报表 | ✅已验 |
| 59 | GET | `/api/reports/monthly` | 月报表 | ✅已验 |

### 2.9 车辆管理 — `/api/vehicles`

| # | 方法 | 路径 | 说明 | 标记 |
|---|------|------|------|------|
| 60 | GET | `/api/vehicles` | 我的车辆 | ✅已验 |
| 61 | POST | `/api/vehicles` | 添加车辆 | ✅已验 |
| 62 | POST | `/api/vehicles/{id}/delete` | 删除车辆 | ✅已验 |

### 2.10 充电详单 — `/api/details`

| # | 方法 | 路径 | 说明 | 标记 |
|---|------|------|------|------|
| 63 | GET | `/api/details/mine` | 车主查看本人详单 | ✅已验 |
| 64 | GET | `/api/details` | 管理员查看全部详单 | ✅已验 |

---

## 三、api.js 前端封装（逐条对标后端）

### 3.1 RequestApi

| # | 方法 | 对应后端 | 标记 |
|---|------|----------|------|
| 65 | `RequestApi.submit(vehicleId, pileType)` | POST `/api/requests` | ✅已验 |
| 66 | `RequestApi.get(id)` | GET `/api/requests/{id}` | ✅已验 |
| 67 | `RequestApi.cancel(id)` | POST `/api/requests/{id}/cancel` | ✅已验 |

### 3.2 SessionApi

| # | 方法 | 对应后端 | 标记 |
|---|------|----------|------|
| 68 | `SessionApi.list()` | GET `/api/sessions/mine` | ✅已验 |
| 69 | `SessionApi.get(id)` | GET `/api/sessions/{id}` | ✅已验 |
| 70 | `SessionApi.end(id)` | POST `/api/sessions/{id}/end` | ✅已验 |
| 71 | `SessionApi.listAll()` | GET `/api/sessions/active` | ✅已验 |
| 72 | `SessionApi.getDetail(id)` | GET `/api/sessions/{id}` | ✅已验 |
| 73 | `SessionApi.terminate(id)` | POST `/api/sessions/{id}/terminate` | ✅已验 |

### 3.3 QueueApi

| # | 方法 | 对应后端 | 标记 |
|---|------|----------|------|
| 74 | `QueueApi.status()` | GET `/api/queue/status` | ✅已验 |
| 75 | `QueueApi.listFast()` | GET `/api/queue/fast` | ✅已验 |
| 76 | `QueueApi.listSlow()` | GET `/api/queue/slow` | ✅已验 |
| 77 | `QueueApi.cancel(id)` | POST `/api/queue/{id}/cancel` | ✅已验 |

### 3.4 BillApi

| # | 方法 | 对应后端 | 标记 |
|---|------|----------|------|
| 78 | `BillApi.list()` | GET `/api/bills/mine` | ✅已验 |
| 79 | `BillApi.get(id)` | GET `/api/bills/{id}` | ✅已验 |
| 80 | `BillApi.pay(id)` | POST `/api/bills/{id}/pay` | ✅已验 |
| 81 | `BillApi.listAll()` | GET `/api/bills/unpaid` | ✅已验 |

### 3.5 PileApi

| # | 方法 | 对应后端 | 标记 |
|---|------|----------|------|
| 82 | `PileApi.list()` | GET `/api/piles` | ✅已验 |
| 83 | `PileApi.get(id)` | GET `/api/piles/{id}` | ✅已验 |

### 3.6 FaultApi

| # | 方法 | 对应后端 | 标记 |
|---|------|----------|------|
| 84 | `FaultApi.report(pileId, description)` | POST `/api/faults` | ✅已验 |
| 85 | `FaultApi.list()` | GET `/api/faults/unresolved` | ✅已验 |
| 86 | `FaultApi.resolve(id)` | POST `/api/faults/{id}/resolve` | ✅已验 |

### 3.7 VehicleApi

| # | 方法 | 对应后端 | 标记 |
|---|------|----------|------|
| 87 | `VehicleApi.list()` | GET `/api/vehicles` | ✅已验 |
| 88 | `VehicleApi.add(plateNumber, vehicleModel)` | POST `/api/vehicles` | ✅已验 |
| 89 | `VehicleApi.delete(id)` | POST `/api/vehicles/{id}/delete` | ✅已验 |

### 3.8 OvertimeApi

| # | 方法 | 对应后端 | 标记 |
|---|------|----------|------|
| 90 | `OvertimeApi.list()` | GET `/admin/overtime` | ❌缺失 — 后端无此端点，api.js 标注 `TODO` |

---

## 四、WebSocket 推送路径

| # | 主题路径 | 常量定义 | 用途 | ws.js 订阅方 | 标记 |
|---|----------|----------|------|-------------|------|
| 91 | `/topic/pile-status` | `TOPIC_PILE_STATUS` | 单桩状态变更 | `subscribeOwner` | ✅已验 |
| 92 | `/topic/piles` | `TOPIC_PILES_ALL` | 全部桩状态刷新 | `subscribeAdmin` | ✅已验 |
| 93 | `/topic/queue/fast` | `TOPIC_FAST_QUEUE` | 快充队列更新 | `subscribeAdmin` + `subscribeOwner` | ✅已验 |
| 94 | `/topic/queue/slow` | `TOPIC_SLOW_QUEUE` | 慢充队列更新 | `subscribeAdmin` + `subscribeOwner` | ✅已验 |
| 95 | `/topic/sessions` | `TOPIC_SESSIONS` | 会话状态更新 | `subscribeAdmin` + `subscribeOwner` | ✅已验 |
| 96 | `/topic/bills` | `TOPIC_BILLS` | 账单更新 | `subscribeAdmin` + `subscribeOwner` | ✅已验 |
| 97 | `/ws` (STOMP) | SockJS 端点 | WebSocket 连接入口 | `ChargingWS.connect()` | ✅已验 |

---

## 五、@Scheduled 定时任务

| # | 类 | 方法 | 周期 | 说明 | 标记 |
|---|-----|------|------|------|------|
| 98 | `OvertimeScheduler` | `scanOvertime()` | `fixedRate=30000` (30s) | 扫描超时停车，自动累积超时费 (UC_10) | ✅已验 |
| 99 | `ArrivalTimeoutTask` | `checkArrivalTimeouts()` | `fixedRate=30000` (30s) | 检测到场超时，释放桩并重新调度 (UC_05) | ✅已验 |

---

## 六、⚠️ 代码存在但 api.js 未封装的端点（前端缺口）

以下 16 个 REST 端点已在 Java 后端实现，但 `api.js` 中缺少对应的前端封装方法：

| # | 后端端点 | 说明 |
|---|----------|------|
| A1 | POST `/api/requests/{id}/modify` | 修改充电模式/充电量 |
| A2 | POST `/api/requests/{id}/end` | 用户主动结束充电 |
| A3 | GET `/api/queue/ahead` | 查询前车等待数量 |
| A4 | POST `/api/queue/reorder/shared` | 调整共享等候区顺序 |
| A5 | POST `/api/queue/reorder/pile` | 调整桩队列顺序 |
| A6 | POST `/api/piles/{id}/start` | 管理员启动充电桩 |
| A7 | POST `/api/piles/{id}/stop` | 管理员停止充电桩 |
| A8 | GET `/api/piles/{id}/waiting-vehicles` | 查看某桩等候车辆 |
| A9 | GET `/api/faults` | 全部故障列表（api.js 只封装了 `/unresolved`） |
| A10 | GET `/api/config` | 查看系统配置 |
| A11 | PUT `/api/config` | 更新系统配置 |
| A12 | GET `/api/reports/daily` | 日报表 |
| A13 | GET `/api/reports/weekly` | 周报表 |
| A14 | GET `/api/reports/monthly` | 月报表 |
| A15 | GET `/api/details/mine` | 我的充电详单 |
| A16 | GET `/api/details` | 全部充电详单 |

---

## 七、❌ 缺失项

| # | 说明 | 详情 |
|---|------|------|
| F1 | GET `/admin/overtime` | `api.js` 中 `OvertimeApi.list()` 引用此路径，但后端 AdminController 无此独立端点。超时数据仅在 `/admin/dashboard` 页面中作为 `unpaidOvertime` 属性渲染，无 REST 接口暴露。 |

---

## 八、汇总统计

| 类别 | 总数 | ✅已验 | ⚠️代码存在未验 | ❌缺失 |
|------|------|--------|----------------|--------|
| 页面控制器端点 | 24 | 24 | 0 | 0 |
| REST API 端点 | 40 | 40 | 0 | 0 |
| api.js 方法 | 26 | 25 | 0 | 1 |
| WebSocket 推送路径 | 7 | 7 | 0 | 0 |
| @Scheduled 定时任务 | 2 | 2 | 0 | 0 |
| 前端未封装的 API | 16 | — | 16 | — |
| **合计（不含子类重复）** | **99** | **98** | **0** | **1** |

---

## 九、备注

1. **#90 OvertimeApi** — api.js 中有 `OvertimeApi.list()` 封装，调用 `GET /admin/overtime`，但后端无此端点。超时记录目前只能通过 `AdminController.dashboard()` 页面间接查看，缺少独立的 REST API 暴露。需决定：删掉前端调用，或补建后端端点。

2. **16 个前端未封装的 API** — 这些后端端点已实现，但 `api.js` 中缺少对应的 `*Api` 封装方法。如果前端页面暂时不需要这些功能（如管理后台直接用页面表单提交而非 AJAX），则属于合理缺口；如需全部通过 JS 调用，则应补齐。

3. **调度服务** — `SchedulingService.scanAndProcessPending()` 虽非 `@Scheduled`，但在 `AdminController` 解决故障后被手动调用，属于事件驱动的调度触发，已覆盖。

---
*以上穷举核查完毕，共计 99 项逐条标注。*
