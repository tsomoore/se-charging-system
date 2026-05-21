# BUPT 智能充电桩调度计费系统 — 数据架构与存储建模

> 版本：v1.0 | 日期：2026-05-07 | 设计：吕芳（资深 DBA）

---

## 1. 实体提取

基于 PRD 和现有代码，提取 10 个核心实体：

| 实体 | 中文 | 核心属性 | 生命周期 |
|------|------|----------|----------|
| User | 用户 | username, password, role | 系统初始化创建 |
| Vehicle | 车辆 | plateNumber, type, batteryCapacity | 车主添加/删除 |
| ChargingPile | 充电桩 | pileNumber, type, status | 初始化→可用→占用→故障→恢复 |
| ChargingRequest | 充电请求 | status, submitTime, chargeType | 提交→排队→分配/取消 |
| QueueEntry | 排队记录 | position, requestTime | 入队→分配/取消时出队 |
| ChargingSession | 充电会话 | startTime, endTime, energyConsumed | 开始→充电中→结束/中断 |
| Bill | 账单 | billNumber, totalAmount, status | 会话结束时生成→支付 |
| BillItem | 账单明细 | itemType, description, amount | 随账单生成 |
| FaultRecord | 故障记录 | description, reportedAt, resolvedAt | 报告→解决 |
| ParkingOvertimeRecord | 超时停车 | overtimeMinutes, overtimeFee | 充电结束后触发→支付离场 |

---

## 2. 存储策略

| 数据类型 | 存储 | 理由 |
|----------|------|------|
| 业务实体（用户/车辆/桩/请求/会话/账单） | **H2 关系库** | 强一致性、关联查询、事务 |
| 枚举值（角色/状态/类型） | **Java Enum + DB VARCHAR** | 代码可读性 + DB 可查 |
| WebSocket 实时数据 | **内存（不持久化）** | 瞬态推送，无需存储 |
| 静态资源（CSS/JS） | **文件系统** | CDN 就绪 |
| 模板（Thymeleaf） | **文件系统** | 编译时打包进 JAR |

> **MVP 阶段：全 H2 内存库，无缓存中间件，无对象存储。**

---

## 3. ER 关系图

```mermaid
erDiagram
    User ||--o{ Vehicle : owns
    User ||--o{ ChargingRequest : submits
    User ||--o{ FaultRecord : reports
    Vehicle ||--o{ ChargingRequest : used_in
    ChargingRequest ||--o| QueueEntry : has
    ChargingRequest ||--o| ChargingSession : becomes
    ChargingPile ||--o{ ChargingSession : hosts
    ChargingPile ||--o{ FaultRecord : has
    ChargingSession ||--|| Bill : generates
    ChargingSession ||--o{ ParkingOvertimeRecord : triggers
    Bill ||--o{ BillItem : contains

    User {
        Long id PK
        String username UK
        String password
        UserRole role
    }
    Vehicle {
        Long id PK
        String plateNumber UK
        PileType type
        Double batteryCapacity
        Long ownerId FK
    }
    ChargingPile {
        Long id PK
        String pileNumber UK
        PileType type
        PileStatus status
    }
    ChargingRequest {
        Long id PK
        PileType chargeType
        RequestStatus status
        Long submitterId FK
        Long vehicleId FK
        Long assignedPileId FK
    }
    QueueEntry {
        Long id PK
        Integer position
        Long requestId FK
    }
    ChargingSession {
        Long id PK
        Long pileId FK
        Long requestId FK
        Long vehicleId FK
        SessionStatus status
        Double energyConsumed
        Double chargingCost
    }
    Bill {
        Long id PK
        String billNumber UK
        Double totalAmount
        BillStatus status
        Long sessionId FK
    }
    BillItem {
        Long id PK
        BillItemType itemType
        Double amount
        Long billId FK
    }
    FaultRecord {
        Long id PK
        String description
        Long pileId FK
        Long reportedById FK
    }
    ParkingOvertimeRecord {
        Long id PK
        Integer overtimeMinutes
        Double overtimeFee
        Long sessionId FK
    }
```

---

## 4. 枚举定义

| 枚举 | 值 | 说明 |
|------|-----|------|
| **UserRole** | `OWNER`, `ADMIN` | 车主 / 管理员 |
| **PileType** | `FAST`, `SLOW` | 快充桩 / 慢充桩 |
| **PileStatus** | `AVAILABLE`, `OCCUPIED`, `FAULT` | 可用 / 占用 / 故障 |
| **RequestStatus** | `QUEUED`, `ASSIGNED` | 排队中 / 已分配 |
| **SessionStatus** | `CHARGING`, `COMPLETED`, `INTERRUPTED` | 充电中 / 已完成 / 已中断 |
| **BillStatus** | `UNPAID`, `PAID` | 未支付 / 已支付 |
| **BillItemType** | `CHARGING_FEE`, `OVERTIME_FEE`, `OTHER` | 充电费 / 超时费 / 其他 |

---

## 5. SQL 建表脚本

```sql
-- ============================================
-- BUPT Charging Station — 完整建表语句
-- 数据库：H2（兼容 MySQL）
-- ============================================

-- 5.1 用户表
CREATE TABLE app_user (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    username    VARCHAR(50)  NOT NULL,
    password    VARCHAR(200) NOT NULL,
    role        VARCHAR(20)  NOT NULL DEFAULT 'OWNER',
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_username UNIQUE (username),
    CONSTRAINT chk_role CHECK (role IN ('OWNER', 'ADMIN'))
);

-- 5.2 车辆表
CREATE TABLE vehicle (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    plate_number      VARCHAR(20)  NOT NULL,
    type              VARCHAR(10)  NOT NULL DEFAULT 'FAST',
    battery_capacity  DOUBLE       NOT NULL DEFAULT 60.0,
    owner_id          BIGINT       NOT NULL,
    created_at        TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_plate_number UNIQUE (plate_number),
    CONSTRAINT fk_vehicle_owner FOREIGN KEY (owner_id)
        REFERENCES app_user(id) ON DELETE CASCADE,
    CONSTRAINT chk_vehicle_type CHECK (type IN ('FAST', 'SLOW'))
);

CREATE INDEX idx_vehicle_owner ON vehicle(owner_id);

-- 5.3 充电桩表
CREATE TABLE charging_pile (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    pile_number   VARCHAR(10)  NOT NULL,
    type          VARCHAR(10)  NOT NULL DEFAULT 'FAST',
    status        VARCHAR(20)  NOT NULL DEFAULT 'AVAILABLE',
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_pile_number UNIQUE (pile_number),
    CONSTRAINT chk_pile_type CHECK (type IN ('FAST', 'SLOW')),
    CONSTRAINT chk_pile_status CHECK (status IN ('AVAILABLE', 'OCCUPIED', 'FAULT'))
);

CREATE INDEX idx_pile_status ON charging_pile(status);
CREATE INDEX idx_pile_type_status ON charging_pile(type, status);

-- 5.4 充电请求表
CREATE TABLE charging_request (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    charge_type     VARCHAR(10)  NOT NULL,
    status          VARCHAR(20)  NOT NULL DEFAULT 'QUEUED',
    submit_time     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    submitter_id    BIGINT       NOT NULL,
    vehicle_id      BIGINT       NOT NULL,
    assigned_pile_id   BIGINT,
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_request_submitter FOREIGN KEY (submitter_id)
        REFERENCES app_user(id),
    CONSTRAINT fk_request_vehicle FOREIGN KEY (vehicle_id)
        REFERENCES vehicle(id),
    CONSTRAINT fk_request_pile FOREIGN KEY (assigned_pile_id)
        REFERENCES charging_pile(id),
    CONSTRAINT chk_request_status CHECK (status IN ('QUEUED', 'ASSIGNED')),
    CONSTRAINT chk_charge_type CHECK (charge_type IN ('FAST', 'SLOW'))
);

CREATE INDEX idx_request_status ON charging_request(status);
CREATE INDEX idx_request_submitter ON charging_request(submitter_id);

-- 5.5 排队记录表
CREATE TABLE queue_entry (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    position      INT          NOT NULL,
    request_time  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    request_id    BIGINT       NOT NULL,
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_queue_request FOREIGN KEY (request_id)
        REFERENCES charging_request(id) ON DELETE CASCADE,
    CONSTRAINT uk_queue_request UNIQUE (request_id)
);

CREATE INDEX idx_queue_position ON queue_entry(position);

-- 5.6 充电会话表
CREATE TABLE charging_session (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    pile_id          BIGINT       NOT NULL,
    request_id       BIGINT       NOT NULL,
    vehicle_id       BIGINT       NOT NULL,
    status           VARCHAR(20)  NOT NULL DEFAULT 'CHARGING',
    start_time       TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    end_time         TIMESTAMP,
    energy_consumed  DOUBLE       NOT NULL DEFAULT 0.0,
    charging_cost    DOUBLE       NOT NULL DEFAULT 0.0,
    created_at       TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_session_pile FOREIGN KEY (pile_id)
        REFERENCES charging_pile(id),
    CONSTRAINT fk_session_request FOREIGN KEY (request_id)
        REFERENCES charging_request(id),
    CONSTRAINT fk_session_vehicle FOREIGN KEY (vehicle_id)
        REFERENCES vehicle(id),
    CONSTRAINT uk_session_request UNIQUE (request_id),
    CONSTRAINT chk_session_status CHECK (status IN ('CHARGING', 'COMPLETED', 'INTERRUPTED'))
);

CREATE INDEX idx_session_status ON charging_session(status);
CREATE INDEX idx_session_pile ON charging_session(pile_id);

-- 5.7 账单表
CREATE TABLE bill (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    bill_number   VARCHAR(30)  NOT NULL,
    session_id    BIGINT       NOT NULL,
    total_amount  DOUBLE       NOT NULL DEFAULT 0.0,
    paid_amount   DOUBLE       NOT NULL DEFAULT 0.0,
    status        VARCHAR(20)  NOT NULL DEFAULT 'UNPAID',
    paid_at       TIMESTAMP,
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_bill_number UNIQUE (bill_number),
    CONSTRAINT uk_bill_session UNIQUE (session_id),
    CONSTRAINT fk_bill_session FOREIGN KEY (session_id)
        REFERENCES charging_session(id),
    CONSTRAINT chk_bill_status CHECK (status IN ('UNPAID', 'PAID'))
);

CREATE INDEX idx_bill_status ON bill(status);

-- 5.8 账单明细表
CREATE TABLE bill_item (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    bill_id       BIGINT       NOT NULL,
    item_type     VARCHAR(20)  NOT NULL,
    description   VARCHAR(200) NOT NULL,
    amount        DOUBLE       NOT NULL DEFAULT 0.0,
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_billitem_bill FOREIGN KEY (bill_id)
        REFERENCES bill(id) ON DELETE CASCADE,
    CONSTRAINT chk_item_type CHECK (item_type IN ('CHARGING_FEE', 'OVERTIME_FEE', 'OTHER'))
);

CREATE INDEX idx_billitem_bill ON bill_item(bill_id);

-- 5.9 故障记录表
CREATE TABLE fault_record (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    pile_id         BIGINT       NOT NULL,
    description     VARCHAR(500) NOT NULL,
    reported_by_id  BIGINT       NOT NULL,
    reported_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    resolved_at     TIMESTAMP,
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_fault_pile FOREIGN KEY (pile_id)
        REFERENCES charging_pile(id),
    CONSTRAINT fk_fault_reporter FOREIGN KEY (reported_by_id)
        REFERENCES app_user(id)
);

CREATE INDEX idx_fault_pile ON fault_record(pile_id);

-- 5.10 超时停车记录表
CREATE TABLE parking_overtime_record (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    session_id        BIGINT       NOT NULL,
    overtime_minutes  INT          NOT NULL DEFAULT 0,
    overtime_fee      DOUBLE       NOT NULL DEFAULT 0.0,
    status            VARCHAR(20)  NOT NULL DEFAULT 'UNPAID',
    started_at        TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at        TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_overtime_session UNIQUE (session_id),
    CONSTRAINT fk_overtime_session FOREIGN KEY (session_id)
        REFERENCES charging_session(id),
    CONSTRAINT chk_overtime_status CHECK (status IN ('UNPAID', 'PAID'))
);

-- ============================================
-- 初始演示数据
-- ============================================

-- 用户（密码均为 BCrypt 加密后的原文）
INSERT INTO app_user (username, password, role) VALUES
('admin',  '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', 'ADMIN'),
('owner',  '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', 'OWNER'),
('owner2', '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', 'OWNER');

-- 充电桩（5 个）
INSERT INTO charging_pile (pile_number, type, status) VALUES
('P01', 'FAST', 'AVAILABLE'),
('P02', 'FAST', 'AVAILABLE'),
('P03', 'SLOW', 'AVAILABLE'),
('P04', 'SLOW', 'AVAILABLE'),
('P05', 'SLOW', 'AVAILABLE');

-- 车辆
INSERT INTO vehicle (plate_number, type, battery_capacity, owner_id) VALUES
('京A12345', 'FAST', 60.0, 2),
('京B67890', 'SLOW', 80.0, 2),
('京C11111', 'FAST', 75.0, 3),
('京D22222', 'SLOW', 55.0, 3);
```

---

## 6. 索引策略总结

| 表 | 索引名 | 类型 | 字段 | 目的 |
|-----|--------|------|------|------|
| app_user | uk_username | UNIQUE | username | 登录查询 |
| vehicle | idx_vehicle_owner | BTREE | owner_id | 按车主查车辆 |
| vehicle | uk_plate_number | UNIQUE | plate_number | 车牌防重 |
| charging_pile | idx_pile_status | BTREE | status | 调度器查空闲桩 |
| charging_pile | idx_pile_type_status | BTREE | type, status | 按类型+状态组合查 |
| charging_request | idx_request_status | BTREE | status | 查排队请求 |
| charging_request | idx_request_submitter | BTREE | submitter_id | 按用户查请求 |
| queue_entry | idx_queue_position | BTREE | position | 按位置排序 |
| charging_session | idx_session_status | BTREE | status | 查活跃会话 |
| charging_session | idx_session_pile | BTREE | pile_id | 按桩查会话 |
| bill | idx_bill_status | BTREE | status | 查未付账单 |
| bill_item | idx_billitem_bill | BTREE | bill_id | 按账单查明细 |
| fault_record | idx_fault_pile | BTREE | pile_id | 按桩查故障史 |

---

## 7. 审计字段规范

所有实体继承 `BaseEntity`，自动维护：

| 字段 | 类型 | 触发 |
|------|------|------|
| `created_at` | TIMESTAMP | `@PrePersist` 自动填充 |
| `updated_at` | TIMESTAMP | `@PrePersist` + `@PreUpdate` 自动填充 |

> 注：当前实现使用 JPA 注解自动维护，未在 SQL 中设置 ON UPDATE 触发器。
