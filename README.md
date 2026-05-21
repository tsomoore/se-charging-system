# BUPT 智能充电桩调度计费系统

## 项目结构

```
bupt-charging/
├── pom.xml                          # Maven 配置（Spring Boot 2.6.13, Java 11）
├── README.md
└── src/main/
    ├── java/com/bupt/charging/
    │   ├── ChargingApplication.java # 启动入口
    │   ├── config/
    │   │   ├── SecurityConfig.java          # Spring Security（双角色 OWNER/ADMIN）
    │   │   ├── SecurityUser.java            # UserDetails 适配器
    │   │   ├── CustomUserDetailsService.java # 从 DB 加载用户
    │   │   ├── DataInitializer.java         # 启动时初始化演示数据
    │   │   ├── WebSocketConfig.java         # STOMP WebSocket 配置
    │   │   └── WebSocketPushService.java    # 推送服务封装
    │   ├── entity/                  # 11 个 JPA 实体 + 7 个枚举
    │   ├── repository/              # 10 个 JPA Repository
    │   ├── service/                 # 10 个业务服务
    │   └── controller/              # IndexController, OwnerController, AdminController
    └── resources/
        ├── application.properties   # 配置（H2 内存库，业务参数）
        ├── static/
        │   ├── css/style.css        # 全局样式
        │   └── js/ws.js             # WebSocket 客户端
        └── templates/
            ├── login.html
            ├── fragments/header.html
            ├── owner/dashboard.html
            ├── owner/queue.html
            ├── admin/dashboard.html
            ├── admin/pile-detail.html
            ├── admin/queue.html
            └── admin/bills.html
```

## 环境要求

- JDK 11+
- Maven 3.6+

## 技术栈

| 组件 | 版本 |
|------|------|
| Java | 11 |
| Spring Boot | 2.6.13 |
| Spring Security | 5.6.x |
| Spring Data JPA | 2.6.x |
| H2 Database | 内嵌内存库 |
| Thymeleaf | 模板引擎 |
| WebSocket (STOMP) | SockJS |
| Lombok | 代码简化 |

## 启动

```bash
# 编译打包
mvn clean package

# 启动（默认端口 8080）
mvn spring-boot:run
```

浏览器访问：**http://localhost:8080**

## 演示账号

| 用户名 | 密码 | 角色 | 说明 |
|--------|------|------|------|
| `admin` | `admin` | 管理员 | 中控面板、故障管理 |
| `owner` | `owner` | 车主（张三） | 提交请求、查看会话/账单 |
| `owner2` | `owner2` | 车主（李四） | 第二位车主 |

> 密码通过 BCrypt 加密存储。H2 内存库每次重启重置。

## 联调步骤

### 1. 基础流程（车主提交 → 分配 → 充电 → 结束 → 支付）

| 步骤 | 操作 | 预期结果 |
|------|------|----------|
| 1.1 | 浏览器访问 `http://localhost:8080` | 跳转登录页 |
| 1.2 | 用 `owner/owner` 登录 | 进入车主中心 |
| 1.3 | 选择车辆（京A12345），类型 FAST，点「提交请求」 | 提示成功，快充队列数+1 |
| 1.4 | 再提交慢充请求（京B67890，SLOW） | 慢充队列数+1 |
| 1.5 | 等待自动调度分配 | 会话区出现充电会话，桩状态变为 OCCUPIED |
| 1.6 | 点「结束充电」 | 会话结束，生成账单，桩恢复 AVAILABLE |
| 1.7 | 在账单表点「支付」 | 账单状态变为 PAID |
| 1.8 | 点「记录离场」 | 释放车位 |

### 2. 管理员端——中控面板

| 步骤 | 操作 | 预期结果 |
|------|------|----------|
| 2.1 | 用 `admin/admin` 登录 | 进入中控面板，5 桩状态一览 |
| 2.2 | 观察双队列表格 | 实时显示排队信息（车牌号、等待时间） |
| 2.3 | 查看活跃会话、未付账单、超时记录 | 均有表格展示 |

### 3. 故障处理

| 步骤 | 操作 | 预期结果 |
|------|------|----------|
| 3.1 | 管理员登录，在桩卡片输入故障描述，点「报告故障」 | 桩状态 → FAULT，该桩会话中断 |
| 3.2 | 点故障记录的「解决」 | 桩状态 → AVAILABLE |

### 4. WebSocket 实时推送验证

| 步骤 | 操作 | 预期结果 |
|------|------|----------|
| 4.1 | 同时打开两个浏览器窗口（admin + owner） | — |
| 4.2 | owner 窗口提交请求 | admin 窗口队列自动刷新（500ms 防抖） |
| 4.3 | 会话结束时 | 两端面板均自动刷新 |

## 业务参数（application.properties）

```properties
charging.total-piles=5          # 充电桩总数（P01/P02 快充，P03/P04/P05 慢充）
charging.waiting-capacity=15    # 双队列合计容量
charging.price-per-kwh=0.8      # 电价（元/kWh）
charging.overtime-fee-per-minute=0.5  # 超时停车费率（元/分钟）
charging.fast-charge-rate=1.0   # 快充倍率
charging.slow-charge-rate=0.33  # 慢充倍率
```

## H2 控制台

启动后访问：**http://localhost:8080/h2-console**

| 参数 | 值 |
|------|-----|
| JDBC URL | `jdbc:h2:mem:chargingdb` |
| 用户名 | `sa` |
| 密码 | （留空） |
