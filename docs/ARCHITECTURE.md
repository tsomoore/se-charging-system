# BUPT 智能充电桩调度计费系统 — 技术选型与架构设计

> 版本：v1.0 | 日期：2026-05-07 | 设计：吕芳（架构师）

---

## 1. 技术栈决策

### 1.1 现状分析

项目已采用 **Spring Boot 2.6.13 单体架构**。以下结合 PRD 场景逐项决策。

### 1.2 后端框架

| 方案 | 优势 | 劣势 | 决策 |
|------|------|------|------|
| **Spring Boot 2.6.13（现状）** | 团队已有代码；JPA 成熟；Security 双角色已就绪 | 版本稍旧；不支持 Java 21 | ✅ **保持** |
| Spring Boot 3.x | 支持 Java 21；Jakarta EE；AOT 编译 | 需大改 javax→jakarta 命名空间 | ❌ 迁移成本过高 |
| Node.js + Express | 轻量、事件驱动、WebSocket 原生 | 与现有 JPA 实体层不兼容；需推翻重写 | ❌ |

**结论：保持 Spring Boot 2.6.13 + Java 17。**

### 1.3 看门狗分析

> 场景：排队调度（SchedulingService 定时轮询）并非真正"抢单"高并发，而是单线程定时扫描。当前 `@Scheduled` 足以支撑。

| 瓶颈点 | 风险 | 对策 |
|--------|------|------|
| 调度器多实例 | 若部署多节点，同一请求可能被重复分配 | 单体部署无需分布式锁；未来扩展用 Redis SETNX |
| 队列并发写 | 多个车主同时提交请求 | `QueueService` 加 `@Transactional` + 数据库行锁 |
| WebSocket 广播 | 频繁推送可能压垮前端 | 500ms 防抖（已实现） |

**结论：当前单体 + H2 内存库满足 MVP。无需引入 Redis。**

### 1.4 前端

| 方案 | 优势 | 劣势 | 决策 |
|------|------|------|------|
| **Thymeleaf（现状）** | 服务端渲染；无需前后端分离；开发快 | 交互体验受限；无法 SPA | ✅ **保持，渐进增强** |
| React/Vue SPA | 组件化；丰富交互；可复用 | 需推翻重写；学习成本 | ❌ MVP 阶段不必要 |

**结论：保持 Thymeleaf + 现有 CSS 方案，按 Step 2 的 `ui-ux-design-spec.md` 渐进式升级样式。**

### 1.5 数据库

| 方案 | 适用场景 | 决策 |
|------|----------|------|
| **H2 内存库（现状）** | 开发/演示 | ✅ 保持（开发阶段） |
| MySQL / PostgreSQL | 生产 | 🔧 后续迁移（改 `application.properties` + 驱动即可） |

---

## 2. 项目分层架构

### 2.1 分层模型

```
┌─────────────────────────────────────────────┐
│              表现层 (Presentation)            │
│  Controller (MVC)  +  RestController (API)   │
│         Thymeleaf Templates (HTML)           │
├─────────────────────────────────────────────┤
│              应用层 (Application)             │
│          Service (业务逻辑)                    │
│    SchedulingService (定时调度)               │
│    WebSocketPushService (实时推送)            │
├─────────────────────────────────────────────┤
│              领域层 (Domain)                  │
│       Entity (JPA 实体) + Enum (枚举)         │
│         Repository (数据访问)                 │
├─────────────────────────────────────────────┤
│           基础设施层 (Infrastructure)          │
│   SecurityConfig (认证授权)                   │
│   DataInitializer (演示数据)                   │
│   GlobalExceptionHandler (全局异常)           │
│   Result<T> (统一响应包装)                    │
├─────────────────────────────────────────────┤
│              数据层 (Data)                    │
│          H2 In-Memory Database               │
└─────────────────────────────────────────────┘
```

### 2.2 项目目录结构（标准版）

```
bupt-charging/
├── pom.xml
├── README.md
├── docs/                              ← 📁 新增：设计文档
│   ├── PRD.md                         # 产品需求文档
│   ├── API.md                         # API 接口契约
│   ├── ui-ux-design-spec.md           # UI/UX 设计规范
│   ├── ARCHITECTURE.md                # 本文档
│   └── DATA_MODEL.md                  # Step 5 数据模型
├── src/
│   ├── main/
│   │   ├── java/com/bupt/charging/
│   │   │   ├── ChargingApplication.java       # 启动类
│   │   │   │
│   │   │   ├── common/                         ← 📁 新增：公共模块
│   │   │   │   ├── Result.java                 # 统一响应包装类
│   │   │   │   ├── GlobalExceptionHandler.java # 全局异常处理
│   │   │   │   ├── BusinessException.java      # 业务异常
│   │   │   │   └── PageResult.java             # 分页响应
│   │   │   │
│   │   │   ├── config/                         # 配置层
│   │   │   │   ├── SecurityConfig.java
│   │   │   │   ├── SecurityUser.java
│   │   │   │   ├── CustomUserDetailsService.java
│   │   │   │   ├── DataInitializer.java
│   │   │   │   ├── WebSocketConfig.java
│   │   │   │   ├── WebSocketPushService.java
│   │   │   │   └── WebConfig.java              ← 📁 新增：CORS 等全局 Web 配置
│   │   │   │
│   │   │   ├── entity/                         # 实体层 (11 Entity + 7 Enum)
│   │   │   │   ├── BaseEntity.java
│   │   │   │   ├── User.java            / UserRole.java
│   │   │   │   ├── Vehicle.java
│   │   │   │   ├── ChargingPile.java    / PileType.java / PileStatus.java
│   │   │   │   ├── ChargingRequest.java / RequestStatus.java
│   │   │   │   ├── ChargingSession.java / SessionStatus.java
│   │   │   │   ├── QueueEntry.java
│   │   │   │   ├── Bill.java           / BillStatus.java
│   │   │   │   ├── BillItem.java       / BillItemType.java
│   │   │   │   ├── FaultRecord.java
│   │   │   │   └── ParkingOvertimeRecord.java
│   │   │   │
│   │   │   ├── repository/                     # 数据访问层 (10 JPA Repository)
│   │   │   │
│   │   │   ├── service/                        # 业务逻辑层 (10 Service)
│   │   │   │   ├── UserService.java
│   │   │   │   ├── VehicleService.java
│   │   │   │   ├── PileService.java
│   │   │   │   ├── RequestService.java
│   │   │   │   ├── QueueService.java
│   │   │   │   ├── SchedulingService.java
│   │   │   │   ├── SessionService.java
│   │   │   │   ├── BillingService.java
│   │   │   │   ├── FaultService.java
│   │   │   │   ├── OvertimeService.java
│   │   │   │   └── DTO/                         ← 📁 新增：数据传输对象
│   │   │   │       ├── ChargingRequestDTO.java
│   │   │   │       ├── SessionDTO.java
│   │   │   │       ├── BillDTO.java
│   │   │   │       ├── DashboardDTO.java
│   │   │   │       └── FaultReportDTO.java
│   │   │   │
│   │   │   ├── controller/                     # 控制器层
│   │   │   │   ├── IndexController.java
│   │   │   │   ├── OwnerController.java
│   │   │   │   ├── AdminController.java
│   │   │   │   ├── api/                         ← 📁 新增：REST API 控制器
│   │   │   │   │   ├── AuthController.java      # A01-A03
│   │   │   │   │   ├── VehicleController.java   # V01-V03
│   │   │   │   │   ├── ChargingRequestController.java  # R01-R03
│   │   │   │   │   ├── SessionController.java   # S01-S03
│   │   │   │   │   ├── BillController.java      # B01-B03
│   │   │   │   │   ├── QueueController.java     # Q01-Q02
│   │   │   │   │   └── AdminApiController.java  # M01-M08
│   │   │   │   └── handler/                      ← 📁 新增：WebSocket 消息处理器
│   │   │   │
│   │   │   └── dto/                             ← 或统一放在 service/DTO/
│   │   │
│   │   └── resources/
│   │       ├── application.properties
│   │       ├── static/
│   │       │   ├── css/
│   │       │   │   ├── style.css                # 现有样式
│   │       │   │   └── v2.css                   ← 📁 新增：Step 2 设计规范 CSS
│   │       │   └── js/
│   │       │       ├── ws.js                    # WebSocket 客户端
│   │       │       └── api.js                   ← 📁 新增：API 调用封装
│   │       └── templates/
│   │           ├── login.html
│   │           ├── fragments/
│   │           │   └── header.html
│   │           ├── owner/                       # 3 页
│   │           ├── admin/                       # 4 页
│   │           └── error/                       ← 📁 新增：错误页
│   │               ├── 404.html
│   │               └── 500.html
│   │
│   └── test/java/com/bupt/charging/             ← 📁 待建：单元测试
│       ├── service/
│       │   ├── QueueServiceTest.java
│       │   ├── SchedulingServiceTest.java
│       │   ├── BillingServiceTest.java
│       │   └── FaultServiceTest.java
│       └── controller/
│           └── ChargingRequestControllerTest.java
│
└── .gitignore
```

---

## 3. 技术栈清单

### 3.1 运行时

| 组件 | 选型 | 版本 | 说明 |
|------|------|------|------|
| 语言 | Java | 17 | LTS，Spring Boot 2.6 最佳兼容 |
| 框架 | Spring Boot | 2.6.13 | Web + JPA + Security + WebSocket + Validation |
| 模板引擎 | Thymeleaf | 3.0.x | 服务端渲染，含 SpringSecurity 方言 |
| ORM | Spring Data JPA | 2.6.x | Hibernate 实现 |
| 数据库 | H2 | 内嵌 | 内存模式，开发/演示用 |
| 认证 | Spring Security | 5.6.x | 表单登录 + BCrypt + 双角色 |
| 实时通信 | STOMP over WebSocket | — | SockJS 降级兼容 |
| 简化代码 | Lombok | 1.18.30 | |

### 3.2 开发工具

| 组件 | 选型 | 说明 |
|------|------|------|
| 构建 | Maven | 3.8.7 |
| 热加载 | spring-boot-devtools | 开发阶段 |
| 测试 | JUnit 5 + Mockito | Step 7 补充 |
| API 文档 | — | 当前 Markdown，未来可选 Swagger/SpringDoc |

### 3.3 前端

| 组件 | 选型 | 说明 |
|------|------|------|
| 样式 | 原生 CSS + v2.css | 按 ui-ux-design-spec 渐进升级 |
| 图标 | Lucide Icons (CDN) | 替代 Emoji |
| 脚本 | 原生 JavaScript | ws.js + api.js |
| 实时 | SockJS + STOMP.js | WebSocket 客户端 |

---

## 4. 关键架构决策记录 (ADR)

### ADR-001：保持单体架构

**背景：** 系统为课程作业，用户量 < 50，并发请求 < 10/s。
**决策：** 单体 Spring Boot 应用，不做微服务拆分。
**后果：** 开发效率高；未来如需扩展，可按模块拆为微服务。

### ADR-002：H2 内存库

**背景：** 需要快速启动、无需外部依赖。
**决策：** H2 内存模式用于开发/演示。
**后果：** 重启数据丢失；迁移到 MySQL 只需改配置。

### ADR-003：Thymeleaf 而非前后端分离

**背景：** 项目已有 8 个 Thymeleaf 模板，团队熟悉。
**决策：** 保持 SSR，渐进增加 REST API 层。
**后果：** 页面交互能力受限；适合当前规模。

### ADR-004：调度器单线程轮询

**背景：** 充电桩分配不需要高并发抢单。
**决策：** `@Scheduled(fixedRate=...)` 单线程扫描空闲桩 + 队列。
**后果：** 简单可靠；若有毫秒级响应需求可改为事件驱动。

---

## 5. 已知技术债务

| 编号 | 问题 | 严重度 | 建议 |
|------|------|--------|------|
| TD-01 | 无单元测试 | 高 | Step 7 补充 JUnit |
| TD-02 | 无 REST API 层 | 中 | Step 7 实现 api/ 包 |
| TD-03 | 无 Result<T> 统一响应 | 中 | Step 7 实现 common/ 包 |
| TD-04 | 无 GlobalExceptionHandler | 中 | Step 7 实现 |
| TD-05 | CSS 使用 Emoji 图标 | 低 | Step 6 迁移至 Lucide |
| TD-06 | 页面风格不统一 | 低 | Step 6 按 v2.css 重构 |
| TD-07 | H2 内存库数据不持久 | 低 | 后续可选迁移 MySQL |
