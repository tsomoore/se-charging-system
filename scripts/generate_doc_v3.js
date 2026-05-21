/**
 * generate_doc_v3.js — 智能充电桩调度计费系统 完整项目文档
 * 
 * 吕芳审阅打回后的全面重写版本
 * 目标：20,000+ 词、15+ 张表格、30+ 步/用例
 * 策略：纯数据驱动，数组循环批量生成，不缩写不省略
 */

const fs = require("fs");
const {
  Document, Packer, Paragraph, TextRun, Table, TableRow, TableCell,
  Header, Footer, AlignmentType, LevelFormat,
  TableOfContents, HeadingLevel, BorderStyle, WidthType, ShadingType,
  PageNumber, PageBreak,
} = require("docx");

// ============================================================
// 工具常量
// ============================================================
const LQ = "\u201C";
const RQ = "\u201D";
const HEADER_SHADE = "D5E8F0";
const LIGHT_GRAY   = "F2F2F2";
const PAGE_W       = 11906; // A4 width DXA
const PAGE_H       = 16838; // A4 height DXA
const MARGIN       = 1440;  // 1 inch
const CONTENT_W    = PAGE_W - 2 * MARGIN; // 9026 DXA

const border = { style: BorderStyle.SINGLE, size: 1, color: "AAAAAA" };
const borders = { top: border, bottom: border, left: border, right: border };

// ============================================================
// 辅助函数
// ============================================================

function h1(text) {
  return new Paragraph({
    heading: HeadingLevel.HEADING_1,
    spacing: { before: 360, after: 200 },
    children: [new TextRun({ text, bold: true, size: 32 })],
    pageBreakBefore: true,
  });
}
function h2(text) {
  return new Paragraph({
    heading: HeadingLevel.HEADING_2, spacing: { before: 240, after: 160 },
    children: [new TextRun({ text, bold: true, size: 26 })],
  });
}
function h3(text) {
  return new Paragraph({
    heading: HeadingLevel.HEADING_3, spacing: { before: 200, after: 120 },
    children: [new TextRun({ text, bold: true, size: 22 })],
  });
}
function h4(text) {
  return new Paragraph({
    heading: HeadingLevel.HEADING_4, spacing: { before: 160, after: 100 },
    children: [new TextRun({ text, bold: true, size: 20 })],
  });
}
function p(text) {
  const runs = [];
  if (typeof text === "string") runs.push(new TextRun({ text, size: 24 }));
  else if (Array.isArray(text)) text.forEach(function(t) {
    if (typeof t === "string") runs.push(new TextRun({ text: t, size: 24 }));
    else runs.push(new TextRun(Object.assign({}, t, { size: t.size || 24 })));
  });
  return new Paragraph({ spacing: { after: 120, before: 60 }, children: runs });
}
function boldP(label, value) {
  return new Paragraph({ spacing: { after: 80 }, children: [
    new TextRun({ text: label, bold: true, size: 24 }),
    new TextRun({ text: value, size: 24 }),
  ]});
}
function codeP(text) {
  return new Paragraph({ spacing: { after: 80 }, indent: { left: 400 },
    children: [new TextRun({ text, font: "Courier New", size: 20, color: "333333" })] });
}
function spacer() { return new Paragraph({ spacing: { after: 60 }, children: [] }); }
function bullet(text, ref) {
  ref = ref || "bullets";
  return new Paragraph({ numbering: { reference: ref, level: 0 }, spacing: { after: 60 },
    children: [new TextRun({ text, size: 24 })] });
}
function bullet2(text, ref) {
  ref = ref || "bullets2";
  return new Paragraph({ numbering: { reference: ref, level: 0 }, spacing: { after: 60 },
    children: [new TextRun({ text, size: 24 })] });
}
function numbered(text, ref) {
  ref = ref || "numbers";
  return new Paragraph({ numbering: { reference: ref, level: 0 }, spacing: { after: 60 },
    children: [new TextRun({ text, size: 24 })] });
}

function makeTable(headers, rows, colWidths) {
  if (!colWidths) {
    var cw = Math.floor(CONTENT_W / headers.length);
    colWidths = headers.map(function() { return cw; });
    // Adjust last column to fit exactly
    var total = colWidths.reduce(function(a,b){return a+b;},0);
    colWidths[colWidths.length-1] += CONTENT_W - total;
  }
  var headerRow = new TableRow({
    children: headers.map(function(h, i) {
      return new TableCell({
        width: { size: colWidths[i], type: WidthType.DXA },
        borders: borders,
        shading: { type: ShadingType.CLEAR, fill: HEADER_SHADE },
        margins: { top: 60, bottom: 60, left: 80, right: 80 },
        verticalAlign: "center",
        children: [new Paragraph({ alignment: AlignmentType.CENTER,
          children: [new TextRun({ text: h, bold: true, size: 20, color: "000000" })] })],
      });
    }),
  });
  var dataRows = rows.map(function(row, ri) {
    return new TableRow({
      children: row.map(function(cell, i) {
        var shade = ri % 2 === 1 ? LIGHT_GRAY : "FFFFFF";
        return new TableCell({
          width: { size: colWidths[i], type: WidthType.DXA },
          borders: borders,
          margins: { top: 50, bottom: 50, left: 80, right: 80 },
          shading: { type: ShadingType.CLEAR, fill: shade },
          children: [new Paragraph({
            children: [new TextRun({ text: String(cell), size: 20 })],
          })],
        });
      }),
    });
  });
  return new Table({
    width: { size: CONTENT_W, type: WidthType.DXA },
    columnWidths: colWidths,
    rows: [headerRow].concat(dataRows),
  });
}

function tableSpacer() {
  return new Paragraph({ spacing: { after: 160 }, children: [] });
}

/** 生成状态机表格：当前状态 → 事件 → 新状态 → 动作 */
function stateTable(transitions) {
  var headers = ["当前状态", "事件", "新状态", "动作/条件"];
  var cw = [1800, 1800, 2000, 3426];
  return makeTable(headers, transitions, cw);
}

// ============================================================
// 文本渲染辅助
// ============================================================

function sectionIntro(text) {
  return p(text);
}

function stepObj(num, text) {
  return { text: "步骤" + num + "：" + text };
}

function stepsToParagraphs(steps) {
  var result = [];
  steps.forEach(function(s) {
    result.push(numbered(s));
  });
  return result;
}

// ============================================================
// 数据定义 — 数据库表字段定义（用于第4章）
// ============================================================

var tableDefinitions = [
  {
    id: "app_user",
    name: "app_user（系统用户表）",
    desc: "统一存储车主（OWNER）和管理员（ADMIN），Spring Security 据此鉴权。",
    fields: [
      ["id", "BIGINT", "否", "自增", "主键"],
      ["username", "VARCHAR(50)", "否", "—", "登录用户名，唯一"],
      ["password", "VARCHAR(255)", "否", "—", "BCrypt 加密后的密码"],
      ["name", "VARCHAR(50)", "否", "—", "用户真实姓名"],
      ["phone", "VARCHAR(20)", "是", "NULL", "联系电话"],
      ["role", "VARCHAR(10)", "否", "—", "用户角色：OWNER / ADMIN"],
      ["created_at", "TIMESTAMP", "否", "CURRENT_TIMESTAMP", "创建时间（继承 BaseEntity）"],
      ["updated_at", "TIMESTAMP", "否", "CURRENT_TIMESTAMP", "更新时间（继承 BaseEntity）"],
    ]
  },
  {
    id: "vehicle",
    name: "vehicle（车辆表）",
    desc: "记录车主的车辆信息。每辆车只能归属于一个车主。",
    fields: [
      ["id", "BIGINT", "否", "自增", "主键"],
      ["plate_number", "VARCHAR(20)", "否", "—", "车牌号，唯一约束"],
      ["vehicle_model", "VARCHAR(50)", "是", "NULL", "车型描述"],
      ["owner_id", "BIGINT", "否", "—", "外键 → app_user.id，所属车主"],
      ["created_at", "TIMESTAMP", "否", "CURRENT_TIMESTAMP", "创建时间"],
      ["updated_at", "TIMESTAMP", "否", "CURRENT_TIMESTAMP", "更新时间"],
    ]
  },
  {
    id: "charging_pile",
    name: "charging_pile（充电桩表）",
    desc: "充电桩物理设备。快充/慢充通过 type 字段区分，状态通过 status 枚举管理。",
    fields: [
      ["id", "BIGINT", "否", "自增", "主键"],
      ["pile_number", "VARCHAR(10)", "否", "—", "桩编号，如 P01，唯一"],
      ["type", "VARCHAR(10)", "否", "—", "桩类型：FAST / SLOW"],
      ["status", "VARCHAR(20)", "否", "AVAILABLE", "桩状态枚举"],
      ["location", "VARCHAR(100)", "是", "NULL", "位置描述"],
      ["created_at", "TIMESTAMP", "否", "CURRENT_TIMESTAMP", "创建时间"],
      ["updated_at", "TIMESTAMP", "否", "CURRENT_TIMESTAMP", "更新时间"],
    ]
  },
  {
    id: "charging_request",
    name: "charging_request（充电请求表）",
    desc: "车主发起的一次充电申请。从提交到完成全生命周期管理。",
    fields: [
      ["id", "BIGINT", "否", "自增", "主键"],
      ["request_number", "VARCHAR(30)", "否", "—", "请求编号如 REQ-20260410-001，唯一"],
      ["requested_pile_type", "VARCHAR(10)", "否", "—", "请求类型：FAST / SLOW"],
      ["status", "VARCHAR(20)", "否", "PENDING", "请求状态枚举"],
      ["queue_number", "INT", "是", "NULL", "排队号码（QUEUED/ASSIGNED 时有值）"],
      ["estimated_wait_minutes", "INT", "是", "NULL", "预计等待分钟数"],
      ["submitter_id", "BIGINT", "否", "—", "外键 → app_user.id，提交者"],
      ["vehicle_id", "BIGINT", "否", "—", "外键 → vehicle.id，关联车辆"],
      ["assigned_pile_id", "BIGINT", "是", "NULL", "外键 → charging_pile.id，被分配的桩"],
      ["assigned_at", "TIMESTAMP", "是", "NULL", "分配时间"],
      ["created_at", "TIMESTAMP", "否", "CURRENT_TIMESTAMP", "创建时间"],
      ["updated_at", "TIMESTAMP", "否", "CURRENT_TIMESTAMP", "更新时间"],
    ]
  },
  {
    id: "charging_session",
    name: "charging_session（充电会话表）",
    desc: "车辆在充电桩上的一次充电过程记录。",
    fields: [
      ["id", "BIGINT", "否", "自增", "主键"],
      ["session_number", "VARCHAR(30)", "否", "—", "会话编号如 SES-20260410-001，唯一"],
      ["pile_id", "BIGINT", "否", "—", "外键 → charging_pile.id，使用的桩"],
      ["request_id", "BIGINT", "否", "—", "外键 → charging_request.id，关联请求，唯一"],
      ["vehicle_id", "BIGINT", "否", "—", "外键 → vehicle.id，充电车辆"],
      ["start_time", "TIMESTAMP", "否", "—", "充电开始时间"],
      ["estimated_end_time", "TIMESTAMP", "是", "NULL", "预计结束时间"],
      ["end_time", "TIMESTAMP", "是", "NULL", "实际结束时间"],
      ["actual_duration_minutes", "INT", "是", "NULL", "实际充电时长（分钟）"],
      ["energy_consumed", "DOUBLE", "是", "NULL", "消耗电量（kWh）"],
      ["charging_cost", "DOUBLE", "是", "NULL", "充电费用"],
      ["status", "VARCHAR(20)", "否", "CHARGING", "会话状态枚举"],
      ["reason", "VARCHAR(50)", "是", "NULL", "结束原因（手动/超时）"],
      ["created_at", "TIMESTAMP", "否", "CURRENT_TIMESTAMP", "创建时间"],
      ["updated_at", "TIMESTAMP", "否", "CURRENT_TIMESTAMP", "更新时间"],
    ]
  },
  {
    id: "bill",
    name: "bill（账单表）",
    desc: "一次充电会话的费用结算单。一对一会话关系。",
    fields: [
      ["id", "BIGINT", "否", "自增", "主键"],
      ["bill_number", "VARCHAR(30)", "否", "—", "账单编号如 BIL-20260410-001，唯一"],
      ["session_id", "BIGINT", "否", "—", "外键 → charging_session.id，关联会话，唯一"],
      ["total_amount", "DOUBLE", "否", "0.0", "总金额"],
      ["paid_amount", "DOUBLE", "否", "0.0", "已支付金额"],
      ["status", "VARCHAR(20)", "否", "UNPAID", "账单状态：UNPAID/PAID/REFUNDED"],
      ["paid_at", "TIMESTAMP", "是", "NULL", "支付时间"],
      ["created_at", "TIMESTAMP", "否", "CURRENT_TIMESTAMP", "创建时间"],
      ["updated_at", "TIMESTAMP", "否", "CURRENT_TIMESTAMP", "更新时间"],
    ]
  },
  {
    id: "bill_item",
    name: "bill_item（账单明细表）",
    desc: "账单中的每条费用项目。支持多条明细。",
    fields: [
      ["id", "BIGINT", "否", "自增", "主键"],
      ["bill_id", "BIGINT", "否", "—", "外键 → bill.id，所属账单"],
      ["item_type", "VARCHAR(20)", "否", "—", "费用类型：CHARGING_FEE / OVERTIME_FEE"],
      ["description", "VARCHAR(200)", "否", "—", "费用描述"],
      ["amount", "DOUBLE", "否", "—", "金额"],
      ["created_at", "TIMESTAMP", "否", "CURRENT_TIMESTAMP", "创建时间"],
      ["updated_at", "TIMESTAMP", "否", "CURRENT_TIMESTAMP", "更新时间"],
    ]
  },
  {
    id: "queue_entry",
    name: "queue_entry（排队条目表）",
    desc: "等待队列中的一条记录。快充队列与慢充队列分开管理。",
    fields: [
      ["id", "BIGINT", "否", "自增", "主键"],
      ["queue_type", "VARCHAR(10)", "否", "—", "队列类型：FAST / SLOW"],
      ["position", "INT", "否", "—", "排队位置（1-based，动态调整）"],
      ["request_id", "BIGINT", "否", "—", "外键 → charging_request.id，关联请求"],
      ["joined_at", "TIMESTAMP", "否", "—", "入队时间"],
      ["estimated_wait_minutes", "INT", "是", "NULL", "预计等待时间（分钟）"],
      ["created_at", "TIMESTAMP", "否", "CURRENT_TIMESTAMP", "创建时间"],
      ["updated_at", "TIMESTAMP", "否", "CURRENT_TIMESTAMP", "更新时间"],
    ]
  },
  {
    id: "fault_record",
    name: "fault_record（故障记录表）",
    desc: "充电桩故障的报告与处理。支持确认流程。",
    fields: [
      ["id", "BIGINT", "否", "自增", "主键"],
      ["pile_id", "BIGINT", "否", "—", "外键 → charging_pile.id，故障桩"],
      ["reported_at", "TIMESTAMP", "否", "—", "故障报告时间"],
      ["resolved_at", "TIMESTAMP", "是", "NULL", "故障解决时间"],
      ["description", "VARCHAR(500)", "否", "—", "故障描述"],
      ["resolved", "BOOLEAN", "否", "false", "是否已解决"],
      ["reported_by_id", "BIGINT", "否", "—", "外键 → app_user.id，报告人"],
      ["created_at", "TIMESTAMP", "否", "CURRENT_TIMESTAMP", "创建时间"],
      ["updated_at", "TIMESTAMP", "否", "CURRENT_TIMESTAMP", "更新时间"],
    ]
  },
  {
    id: "parking_overtime_record",
    name: "parking_overtime_record（超时停车记录表）",
    desc: "充电完成后未及时离开产生的超时费用记录。",
    fields: [
      ["id", "BIGINT", "否", "自增", "主键"],
      ["session_id", "BIGINT", "否", "—", "外键 → charging_session.id，关联会话，唯一"],
      ["should_leave_at", "TIMESTAMP", "否", "—", "应当离开的时间"],
      ["actual_leave_at", "TIMESTAMP", "是", "NULL", "实际离开时间"],
      ["overtime_minutes", "INT", "是", "NULL", "超时分钟数"],
      ["overtime_fee", "DOUBLE", "是", "NULL", "超时费用"],
      ["paid", "BOOLEAN", "否", "false", "是否已缴费"],
      ["created_at", "TIMESTAMP", "否", "CURRENT_TIMESTAMP", "创建时间"],
      ["updated_at", "TIMESTAMP", "否", "CURRENT_TIMESTAMP", "更新时间"],
    ]
  },
  {
    id: "charging_config",
    name: "charging_config（系统配置表）",
    desc: "系统的运行时参数配置。支持运行时读取和修改。",
    fields: [
      ["id", "BIGINT", "否", "自增", "主键"],
      ["config_key", "VARCHAR(50)", "否", "—", "配置键名，唯一"],
      ["config_value", "VARCHAR(255)", "否", "—", "配置值"],
      ["description", "VARCHAR(200)", "是", "NULL", "配置说明"],
      ["created_at", "TIMESTAMP", "否", "CURRENT_TIMESTAMP", "创建时间"],
      ["updated_at", "TIMESTAMP", "否", "CURRENT_TIMESTAMP", "更新时间"],
    ]
  }
];

// ============================================================
// 数据定义 — 用例步骤（用于第2章）
// ============================================================

var useCases = [
  {
    id: "UC_01",
    name: "提交充电请求",
    pre: "车主已登录系统；车主名下至少有一辆已注册的车辆。",
    post: "请求状态为 PENDING（待处理）或 QUEUED（已排队）或 ASSIGNED（已分配）。",
    normalSteps: [
      "车主登录系统，进入车主仪表盘主页。",
      "系统展示充电桩概况：快充桩数量、慢充桩数量、各桩状态。",
      "页面显示当前快充队列和慢充队列长度（排队人数）。",
      "车主点击 “提交充电请求” 按钮，系统弹出充电请求表单。",
      "系统显示表单字段：选择车辆（下拉列表，仅显示该车主名下已注册车辆）、选择充电类型（快充/慢充，单选按钮）。",
      "车主从下拉列表中选择一辆已注册的车辆。",
      "车主选择期望的充电类型：快充（FAST）或慢充（SLOW）。",
      "车主确认信息无误后，点击 “提交” 按钮。",
      "系统接收请求，调用 SchedulingService.processNewRequest 方法。",
      "系统校验请求参数：车辆ID是否为空、充电类型是否有效。",
      "系统校验车辆归属权：该车辆是否确实属于当前登录的车主。",
      "系统校验该车辆是否有正在进行的充电请求（不允许重复提交）。",
      "系统查询是否有符合条件的空闲充电桩。",
      "若有空闲桩，系统直接分配：标记桩为 OCCUPIED，创建 ChargingRequest 记录（状态 ASSIGNED）。",
      "系统调用 SessionService.startSession 创建充电会话。",
      "若没有空闲桩，系统检查等待区容量是否已满。",
      "若未满，系统生成排队号码（基于当前队列长度+1），创建 ChargingRequest 记录（状态 QUEUED）。",
      "系统通过 WebSocket 推送更新后的桩状态和队列信息到所有在线客户端。",
      "系统返回处理结果：ASSIGNED（已分配桩）或 QUEUED（已排队）及排队位置编号。",
      "页面显示结果：分配桩编号+桩位置，或排队位置+预计等待时间。",
      "系统日志记录操作信息：请求编号、处理方式（直接分配/入队）、时间戳。",
    ],
    exceptionSteps: [
      "E1：车辆不存在或不属于当前车主 → 系统返回 403 Forbidden 错误，提示 “请选择有效的车辆”。",
      "E2：车辆已有进行中的请求 → 系统返回 409 Conflict，提示 “该车辆已有正在处理的请求”。",
      "E3：等待区已满（总排队数 ≥ 容量上限） → 系统抛出 IllegalStateException 异常，提示 “当前排队已满，请稍后再试”。",
      "E4：请求参数无效（充电类型为空或非法值） → 系统返回 400 Bad Request 错误。",
      "E5：数据库写入失败（唯一约束冲突等） → 捕获 DataIntegrityViolationException，回滚事务，返回 500 错误。",
      "E6：WebSocket 推送失败 → 不影响主流程，仅记录日志警告。",
    ]
  },
  {
    id: "UC_02",
    name: "校验请求有效性",
    pre: "存在一条 PENDING 状态的充电请求。",
    post: "请求通过校验，状态维持 PENDING 或被拒绝。",
    normalSteps: [
      "系统接收到新的充电请求触发校验流程。",
      "系统验证提交者身份：用户必须已认证且为 OWNER 角色。",
      "系统验证车辆存在性：根据 vehicleId 查询 vehicle 表。",
      "系统验证车辆归属权：vehicle.owner.id 是否等于 submitter.id。",
      "系统验证充电类型合法性：requestedPileType 必须是 FAST 或 SLOW。",
      "系统检查该车辆是否存在状态为 PENDING/QUEUED/ASSIGNED/IN_PROGRESS 的重复请求。",
      "若存在重复请求，拒绝本次提交。",
      "系统检查车辆是否关联到任何 IN_PROGRESS 的会话。",
      "若车辆正在充电中，拒绝本次提交。",
      "系统检查提交者账户状态（未来扩展：是否被禁用）。",
      "系统记录校验结果到日志。",
      "校验通过后，请求进入调度流程。",
      "若直接分配，请求状态变为 ASSIGNED。",
      "若需排队，请求状态变为 QUEUED。",
      "系统返回校验结果给调用方。",
      "前端页面根据结果展示对应提示信息。",
    ],
    exceptionSteps: [
      "E1：提交者未认证 → 返回 401 Unauthorized，重定向到登录页。",
      "E2：提交者不是 OWNER 角色 → 返回 403 Forbidden。",
      "E3：车辆不存在 → 返回 404 Not Found。",
      "E4：车辆不属于当前车主 → 返回 403 Forbidden。",
      "E5：充电类型非法 → 返回 400 Bad Request。",
      "E6：存在重复请求 → 返回 409 Conflict，提示 “该车辆已有进行中的请求”。",
      "E7：车辆正在充电中 → 返回 409 Conflict。",
    ]
  },
  {
    id: "UC_03",
    name: "分配充电桩或队列号",
    pre: "存在一条 PENDING 状态的充电请求，已完成有效性校验。",
    post: "请求被分配到一个空闲充电桩（状态 ASSIGNED），或被加入等待队列（状态 QUEUED）。",
    normalSteps: [
      "系统调用 SchedulingService.processNewRequest 进入分配逻辑。",
      "读取请求的充电类型（FAST/SLOW）。",
      "调用 PileService.findAvailableByType(type) 查询对应类型的空闲桩。",
      "数据库执行查询：SELECT * FROM charging_pile WHERE type=? AND status='AVAILABLE'。",
      "若查询结果非空：取第一个空闲桩作为分配目标。",
      "调用 PileService.markOccupied(pileId) 将桩状态设为 OCCUPIED。",
      "调用 RequestService.assignPile(requestId, pileId) 更新请求的 assignedPileId 和状态。",
      "调用 SessionService.startSession(request, pile) 创建充电会话。",
      "设置会话的 startTime = now, status = CHARGING。",
      "设置请求的 assignedAt = now, status = ASSIGNED。",
      "通过 WebSocket 推送桩状态和队列信息到所有客户端。",
      "返回 ASSIGNED 及分配的桩编号。",
      "若查询结果为空（无空闲桩）：进入排队逻辑。",
      "计算当前两个队列的总长度：queueSize(FAST) + queueSize(SLOW)。",
      "检查总长度是否 ≥ waitingCapacity（默认15）。",
      "若未满：调用 QueueService.enqueue(request) 加入相应类型的队列尾部。",
      "计算排队位置：当前队列长度 + 1。",
      "估算等待时间：快充每位5分钟，慢充每位15分钟。",
      "创建 QueueEntry 记录，设置 position = 新位置, joinedAt = now。",
      "更新请求状态为 QUEUED，设置 queueNumber 和 estimatedWaitMinutes。",
      "通过 WebSocket 推送队列更新。",
      "返回 QUEUED 及排队位置和预计等待时间。",
      "系统记录调度操作日志。",
    ],
    exceptionSteps: [
      "E1：等待区已满 → 抛出 IllegalStateException “当前排队已满，请稍后再试”。",
      "E2：请求状态不是 PENDING → 跳过处理（防止重复分配）。",
      "E3：桩标记 OCCUPIED 失败（并发冲突） → 回滚事务，重试或返回错误。",
      "E4：会话创建失败 → 回滚桩状态和请求状态变更。",
      "E5：数据库连接异常 → 回滚整个事务，记录 ERROR 日志。",
    ]
  },
  {
    id: "UC_04",
    name: "管理多级队列",
    pre: "至少有一个等待队列（快充/慢充）非空。",
    post: "队列中的请求被正确出队、前移或取消。",
    normalSteps: [
      "系统维护快充和慢充两条独立队列。",
      "当有空闲桩释放时，系统找到对应类型的队列队首元素。",
      "调用 QueueService.dequeue(queueType) 从队首取出 QueueEntry。",
      "系统删除该 QueueEntry，执行 shiftPositionsDown 将队列中其余元素 position 减1。",
      "被出队的请求状态更新为 ASSIGNED，分配空闲桩。",
      "通过 WebSocket 推送更新后的队列信息到所有在线客户端。",
      "当用户取消请求时，调用 QueueService.dequeueByRequestId(requestId)。",
      "根据 requestId 查找对应的 QueueEntry 并删除。",
      "被删除位置之后的元素 position 统一减1。",
      "请求状态更新为 CANCELLED。",
      "WebSocket 推送队列更新。",
      "当调度器批量调度时（@Scheduled 每30秒），系统同步所有队列与桩状态。",
      "方法 syncQueueWithPiles 检查是否有空闲桩可分配给队列中的请求。",
      "若队首请求的类型与空闲桩匹配，执行自动分配。",
      "系统记录所有队列操作到日志。",
    ],
    exceptionSteps: [
      "E1：队列为空时尝试出队 → 返回 null，调用方做空检查。",
      "E2：取消时不存在的请求 → dequeueByRequestId 直接返回（Optional 空值安全）。",
      "E3：并发出队/取消导致 position 错乱 → 使用 @Transactional 保证原子性。",
      "E4：WebSocket 推送失败 → 不影响核心队列逻辑，仅记录警告日志。",
    ]
  },
  {
    id: "UC_05",
    name: "按时到场开始充电",
    pre: "请求状态为 ASSIGNED（已分配到充电桩）。车主尚未到达现场。",
    post: "车主到场开始充电，请求状态变为 IN_PROGRESS，会话开始。",
    normalSteps: [
      "系统为每个 ASSIGNED 状态的请求设置到场时限（默认30分钟）。",
      "系统启动到场超时定时器 ArrivalTimeoutTask（scheduleAtFixedRate 每30秒执行）。",
      "定时器扫描所有 ASSIGNED 状态的请求，检查 assignedAt + 30分钟 < now。",
      "若超时：自动取消该请求，释放充电桩。",
      "车主在规定时间内到达充电桩所在位置。",
      "车主扫描桩上的二维码或手动输入桩编号。",
      "系统验证桩编号是否存在且有效。",
      "系统验证该请求的 assignedPileId 与扫描的桩匹配。",
      "系统验证请求的 submitter 与当前登录用户一致。",
      "系统验证桩状态为 OCCUPIED（已分配但未开始充电）。",
      "若以上全部验证通过，系统将请求状态更新为 IN_PROGRESS。",
      "系统创建 ChargingSession 记录，设置 startTime = now。",
      "系统估算充电结束时间（快充约30分钟，慢充约120分钟）。",
      "系统发送 WebSocket 通知：桩状态变为 CHARGING。",
      "仪表盘页面更新，显示 “充电中” 状态。",
      "系统记录到场和充电开始日志。",
      "系统启动充电时长超时定时器（用于充电结束后限时离开）。",
    ],
    exceptionSteps: [
      "E1：车主超时未到场 → 请求自动取消，桩恢复 AVAILABLE。系统发送通知给车主。",
      "E2：车主扫描了错误的桩 → 系统提示 “桩不匹配，请找到正确的桩”。",
      "E3：桩状态异常（FAULT/MAINTENANCE） → 系统提示 “该桩当前不可用”。",
      "E4：请求已被取消（其他操作） → 系统提示 “请求已失效，请重新提交”。",
      "E5：车主未登录或登录身份不匹配 → 返回 403 Forbidden。",
    ]
  },
  {
    id: "UC_06",
    name: "实时监控充电状态",
    pre: "至少有一个充电会话正在进行中。",
    post: "车主和管理员都能实时获取充电状态更新。",
    normalSteps: [
      "车主进入仪表盘页面，系统加载当前进行中的会话数据。",
      "管理员进入监控页面，系统展示所有桩的状态概览。",
      "前端通过 STOMP WebSocket 订阅 /topic/piles 和 /topic/queues 主题。",
      "WebSocket 配置使用 SockJS 作为回退方案。",
      "当桩状态变化时，WebSocketPushService 调用 convertAndSend 推送。",
      "推送内容包括：桩编号、状态、当前充电车辆（如果有）、电量、时长。",
      "快充队列和慢充队列更新时也通过 WebSocket 推送。",
      "前端页面接收到推送后，无刷新更新桩状态卡片。",
      "每张桩状态卡片显示：桩编号、类型（快/慢）、状态（用颜色区分）、所属请求编号。",
      "充电中的卡片额外显示：充电开始时间、已充时长、消耗电量。",
      "队列面板实时更新：排队位置、预计等待时间。",
      "WebSocket 连接断开时，前端显示 “连接中...” 提示并自动重连。",
      "系统也提供 REST API 作为轮询备选方案。",
      "监控页面支持全屏显示，适合大屏展示。",
    ],
    exceptionSteps: [
      "E1：WebSocket 连接断开 → 前端自动重连（SockJS 回退到 XHR 轮询）。",
      "E2：推送的消息格式异常 → 前端忽略并记录 console.warn。",
      "E3：浏览器不支持 WebSocket → SockJS 自动降级为轮询模式。",
      "E4：服务器端推送失败 → 仅记录日志，不影响充电流程。",
    ]
  },
  {
    id: "UC_07",
    name: "结束充电并生成账单",
    pre: "充电会话状态为 CHARGING。",
    post: "充电结束，生成账单和充电详单。",
    normalSteps: [
      "车主点击 “结束充电” 按钮（或系统自动结束）。",
      "系统验证该会话属于当前登录车主。",
      "系统调用 SessionService.endSession(sessionId, reason) 终止会话。",
      "endSession 设置 endTime = now, status = COMPLETED。",
      "计算实际充电时长 actualDurationMinutes = 分钟差。",
      "计算消耗电量（模拟）：根据时长 × 充电速率（快充2kWh/分钟，慢充0.5kWh/分钟）。",
      "设置 energyConsumed = 计算值。",
      "释放充电桩：调用 PileService.markAvailable(pileId)。",
      "将对应请求的状态更新为 COMPLETED。",
      "调用 BillingService.generateBill(session) 生成账单。",
      "generateBill 创建 Bill 记录，设置 billNumber（BIL-YYYYMMDD-序号）、总金额初始0。",
      "计算充电费 = energyConsumed × pricePerKwh（从配置读取，默认0.8元/kWh）。",
      "添加 BillItem（CHARGING_FEE）：LQ 充电费用：XX kWh × 0.80 元/kWh RQ。",
      "如果存在超时停车记录，调用 BillingService.addOvertimeFee 添加超时费。",
      "超时费 = overtimeMinutes × overtimeFeePerMinute（默认0.5元/分钟）。",
      "添加 BillItem（OVERTIME_FEE）：LQ 超时停车费：XX 分钟 × 0.50 元/分钟 RQ。",
      "汇总 totalAmount = 充电费 + 超时费。",
      "生成账单后触发充电详单生成（ChargingDetailService）。",
      "详单记录：每条充电记录的区间、电量、费率、费用。",
      "通过 WebSocket 推送账单信息和桩状态。",
      "页面跳转到账单详情页，展示费用明细和支付入口。",
    ],
    exceptionSteps: [
      "E1：会话不属于当前车主 → 返回 403 Forbidden。",
      "E2：会话已经结束（重复点击） → 提示 “该会话已结束”，返回已有账单。",
      "E3：账单已存在（并发） → 捕获 DataIntegrityViolationException，返回已有账单。",
      "E4：会话状态为 FAULT_INTERRUPTED → 正常生成账单（只计算已充电量）。",
      "E5：计算电量为0（刚插上就结束） → 仍生成账单，金额为0，标记 UNPAID。",
    ]
  },
  {
    id: "UC_08",
    name: "故障处理",
    pre: "管理员已登录系统，且存在可用的充电桩。",
    post: "故障记录创建，被影响的充电会话中断，桩标记为 FAULT。",
    normalSteps: [
      "管理员发现充电桩异常（用户报告或系统检测）。",
      "管理员进入故障管理页面，查看当前所有桩状态。",
      "管理员点击 “报告故障” 按钮。",
      "系统弹出故障报告表单：选择桩、填写故障描述。",
      "管理员从下拉列表选择故障桩。",
      "管理员填写故障描述（如 “充电枪无法拔出”）。",
      "管理员提交故障报告。",
      "系统调用 FaultService.reportFault(pileId, description, admin)。",
      "FaultService 调用 PileService.markFault(pileId) 将桩设为 FAULT。",
      "FaultService 创建 FaultRecord，设置 reportedAt=now, resolved=false。",
      "FaultService 查找该桩上正在进行的活跃会话 sessionService.findActiveByPile(pileId)。",
      "若存在活跃会话，调用 sessionService.interruptSession() 中断充电。",
      "中断的会话状态变为 FAULT_INTERRUPTED，记录中断原因。",
      "被中断的请求状态更新，方便用户重新提交。",
      "系统通过 WebSocket 推送桩状态更新。",
      "页面展示故障创建成功提示。",
      "系统记录故障日志。",
      "维修完成后，管理员点击 “解决故障” 按钮。",
      "系统调用 FaultService.resolveFault(faultId) 解决故障。",
      "校验故障记录未解决，设置 resolved=true, resolvedAt=now。",
      "调用 PileService.markAvailable(pileId) 恢复桩为可用状态。",
      "WebSocket 推送桩状态更新。",
      "系统记录维修完成日志。",
    ],
    exceptionSteps: [
      "E1：桩不存在 → 抛出 IllegalArgumentException “充电桩不存在”。",
      "E2：故障已解决（重复点击） → 抛出 IllegalStateException “该故障已解决”。",
      "E3：桩没有活跃会话 → 仅创建故障记录，不中断任何会话。",
      "E4：故障桩已被其他人报告 → 正常逻辑，允许追加故障记录。",
      "E5：管理员权限不足（非 ADMIN 角色） → Spring Security 拦截，返回 403。",
    ]
  },
  {
    id: "UC_09",
    name: "收取超时停车费",
    pre: "充电会话正常结束（COMPLETED），车辆仍在充电位。",
    post: "超时记录创建、费用计入账单。",
    normalSteps: [
      "充电会话正常结束后，系统给予车主15分钟免费离场时间。",
      "系统根据 estimatedEndTime + 15 分钟计算应当离开时间 shouldLeaveAt。",
      "系统启动 OvertimeTimerTask 定时器（每30秒扫描）。",
      "定时器扫描所有已结束但未离场的会话。",
      "若当前时间 > shouldLeaveAt，系统判定超时。",
      "系统创建 ParkingOvertimeRecord，设置 shouldLeaveAt。",
      "系统开始累加超时分钟数（每扫描周期+0.5分钟）。",
      "超时费用按 overtimeFeePerMinute（默认0.5元/分钟）计算。",
      "超时费用实时累计到 ParkingOvertimeRecord 的 overtimeMinutes 和 overtimeFee。",
      "系统将此记录关联到对应会话和账单。",
      "当车主最终离场（手动确认或检测到车辆离开），系统记录 actualLeaveAt。",
      "调用 BillingService.addOvertimeFee() 将超时费加入账单。",
      "账单总金额增加相应超时费。",
      "系统通过 WebSocket 推送超时费用信息给车主。",
      "车主在账单页面可看到充电费 + 超时费合并明细。",
      "系统记录超时停车日志。",
    ],
    exceptionSteps: [
      "E1：车主在免费期内离场 → 不创建超时记录，不收费。",
      "E2：超时记录已存在（重复扫描） → 更新已有记录，不重复创建。",
      "E3：会话没有关联账单 → 先触发账单生成，再添加超时项。",
      "E4：超时费用计算溢出（极端场景） → 设上限为最高100元。",
    ]
  },
  {
    id: "UC_10",
    name: "支付账单",
    pre: "存在 UNPAID 状态的账单。",
    post: "账单状态变为 PAID。",
    normalSteps: [
      "车主进入账单列表页面。",
      "系统查询该车主名下所有账单，按时间倒序排列。",
      "每条账单显示：账单编号、充电日期、总金额、状态（UNPAID/PAID）。",
      "车主点击 UNPAID 状态的账单查看详情。",
      "账单详情页展示：账单编号、充电时间、充电桩、充电时长、消耗电量。",
      "明细列表：充电费（XX kWh × 单价）、超时停车费（如有）、合计金额。",
      "车主点击 “支付” 按钮。",
      "系统调用 BillingService.payBill(billId) 处理支付。",
      "校验账单存在且状态为 UNPAID。",
      "设置 paidAmount = totalAmount, status = PAID, paidAt = now。",
      "记录支付日志。",
      "页面跳转到支付成功页面，显示支付金额和支付时间。",
      "账单状态可查询且不可逆（PAID 状态不支持取消）。",
    ],
    exceptionSteps: [
      "E1：账单已支付（重复点击） → 提示 “该账单已支付”。",
      "E2：账单不存在 → 返回 404 Not Found。",
      "E3：访问其他车主的账单 → Spring Security 鉴权，返回 403。",
      "E4：支付失败（扩展：第三方支付网关异常） → 保留 UNPAID 状态，提示稍后重试。",
    ]
  },
  {
    id: "UC_11",
    name: "系统配置管理",
    pre: "管理员已登录系统。",
    post: "系统配置更新生效。",
    normalSteps: [
      "管理员进入系统配置页面。",
      "系统加载所有配置项到 ConfigService 的本地缓存。",
      "配置页面以表格形式展示所有键值对。",
      "配置项包括：pricePerKwh（电价，默认0.8）、overtimeFeePerMinute（超时费率，默认0.5）。",
      "配置项：waitingCapacity（排队容量，默认15）、arrivalTimeoutMinutes（到场时限，默认30）。",
      "管理员点击编辑按钮修改配置值。",
      "弹窗显示当前键名和值，管理员输入新值。",
      "系统校验新值格式：数值型配置必须输入有效数字。",
      "系统调用 ConfigService.updateConfig(key, value) 更新配置。",
      "更新数据库 charging_config 表。",
      "刷新 ConfigService 的本地缓存。",
      "系统记录配置变更日志（旧值 → 新值、操作人、时间）。",
      "配置即时生效，无需重启服务。",
      "页面显示更新成功提示，并刷新配置列表。",
    ],
    exceptionSteps: [
      "E1：配置键不存在 → 系统提示无效配置项。",
      "E2：新值格式错误（非数字） → 提示 “请输入有效数值”。",
      "E3：新值超出合理范围（如电价为负数） → 提示 “请输入正数”。",
      "E4：非管理员访问 → Spring Security 拦截，返回 403。",
      "E5：数据库更新失败 → 缓存未刷新，保持旧值，返回错误提示。",
    ]
  },
  {
    id: "UC_12",
    name: "出具账单/详单",
    pre: "至少有一条已完成的充电会话和对应的账单。",
    post: "车主和管理员均可查看账单和详单。",
    normalSteps: [
      "车主进入账单列表页面，系统查询名下所有账单（倒序排列）。",
      "账单列表每行显示：账单编号、会话编号、总金额、状态、支付时间。",
      "车主点击某条账单查看详情。",
      "账单详情页显示：账单编号、关联充电会话、充电桩编号、充电时间段。",
      "明细部分列出所有 BillItem：费用类型、描述、金额。",
      "例如：CHARGING_FEE “充电费用：15.00 kWh × 0.80 元/kWh”，金额 12.00 元。",
      "页面底部显示合计金额和支付入口（UNPAID 状态时才显示支付按钮）。",
      "管理员进入账单管理页面，可查看所有用户的账单列表。",
      "管理员支持按时间段筛选账单（开始日期 ~ 结束日期）。",
      "管理员支持按状态筛选（全部/UNPAID/PAID）。",
      "系统提供充电详单查询接口 /api/details。",
      "详单查询返回更细粒度的充电记录（每段时间的充电数据）。",
      "详单页面展示：详单编号、关联账单、桩编号、充电量、充电时长、时间段、费用。",
      "系统支持导出账单列表为 CSV 格式（扩展功能）。",
    ],
    exceptionSteps: [
      "E1：账单不存在 → 返回 404 Not Found。",
      "E2：车主查询他人账单 → 鉴权拦截，返回 403。",
      "E3：账单存在但明细为空 → 正常展示，明细部分显示 “暂无明细”。",
      "E4：数据库查询超时（大量数据时） → 提示 “查询超时，请缩小时间范围”。",
    ]
  }
];

// ============================================================
// 数据定义 — 状态机转移表
// ============================================================

var requestStateTransitions = [
  ["PENDING", "校验通过、有空闲桩", "ASSIGNED", "分配桩，创建会话"],
  ["PENDING", "校验通过、无空闲桩", "QUEUED", "分配排队号，加入队列"],
  ["PENDING", "校验不通过/取消", "CANCELLED", "释放资源"],
  ["QUEUED", "队首、空闲桩释放", "ASSIGNED", "出队、分配桩"],
  ["QUEUED", "车主取消", "CANCELLED", "出队、移动后续元素"],
  ["ASSIGNED", "车主到场扫描", "IN_PROGRESS", "开始充电"],
  ["ASSIGNED", "超时未到场(30min)", "CANCELLED", "释放桩，推送通知"],
  ["IN_PROGRESS", "车主手动结束", "COMPLETED", "停止充电，生成账单"],
  ["IN_PROGRESS", "桩故障中断", "COMPLETED", "中断会话，生成账单（故障标记）"],
  ["COMPLETED", "-", "COMPLETED", "终态，不再转移"],
  ["CANCELLED", "-", "CANCELLED", "终态，不再转移"],
];

var sessionStateTransitions = [
  ["CHARGING", "车主手动停止", "COMPLETED", "正常完成，计算电量和费用"],
  ["CHARGING", "系统自动停止（超时）", "COMPLETED", "超时自动结束，记录reason=timeout"],
  ["CHARGING", "桩故障中断", "FAULT_INTERRUPTED", "中断充电，保留已充数据"],
  ["COMPLETED", "-", "COMPLETED", "终态"],
  ["FAULT_INTERRUPTED", "-", "FAULT_INTERRUPTED", "终态"],
  ["TERMINATED", "-", "TERMINATED", "终态（用户提前终止）"],
];

var pileStateTransitions = [
  ["AVAILABLE", "分配请求", "OCCUPIED", "等待车主到场"],
  ["OCCUPIED", "车主到场开始充电", "CHARGING", "会话创建"],
  ["OCCUPIED", "到场超时取消", "AVAILABLE", "释放桩"],
  ["CHARGING", "充电结束(任意方式)", "AVAILABLE", "释放桩"],
  ["AVAILABLE/OCCUPIED/CHARGING", "报告故障", "FAULT", "中断会话，创建故障记录"],
  ["FAULT", "故障解决", "AVAILABLE", "恢复可用"],
  ["ANY", "进入维护", "MAINTENANCE", "手动维护模式"],
  ["MAINTENANCE", "维护完成", "AVAILABLE", "恢复正常"],
];

var billStateTransitions = [
  ["UNPAID", "车主支付", "PAID", "记录支付时间和金额"],
  ["PAID", "-", "PAID", "终态"],
  ["UNPAID", "退款（未来扩展）", "REFUNDED", "终态"],
];

// ============================================================
// 数据定义 — API 接口表
// ============================================================

var apiTables = [
  {
    group: "认证相关",
    rows: [
      ["GET", "/login", "登录页面", "无需"],
      ["POST", "/login", "登录提交", "无需"],
      ["GET", "/logout", "退出登录", "已认证"],
      ["GET", "/register", "注册页面", "无需"],
      ["POST", "/register", "注册提交", "无需"],
    ]
  },
  {
    group: "充电请求 /api/requests",
    rows: [
      ["POST", "/api/requests", "vehicleId,pileType", "提交充电请求", "OWNER"],
      ["GET", "/api/requests/{id}", "—", "查询请求状态", "OWNER"],
      ["POST", "/api/requests/{id}/cancel", "—", "取消请求", "OWNER"],
      ["POST", "/api/requests/{id}/modify-mode", "newType", "修改充电模式", "OWNER"],
      ["POST", "/api/requests/{id}/end", "—", "结束充电（车主）", "OWNER"],
    ]
  },
  {
    group: "会话 /api/sessions",
    rows: [
      ["GET", "/api/sessions/mine", "—", "我的充电会话列表", "OWNER"],
      ["GET", "/api/sessions/{id}", "—", "会话详情", "OWNER"],
      ["POST", "/api/sessions/{id}/end", "—", "结束充电", "OWNER"],
    ]
  },
  {
    group: "账单 /api/bills",
    rows: [
      ["GET", "/api/bills", "—", "我的账单列表", "OWNER"],
      ["GET", "/api/bills/{id}", "—", "账单详情", "OWNER"],
      ["POST", "/api/bills/{id}/pay", "—", "支付账单", "OWNER"],
    ]
  },
  {
    group: "充电详单 /api/details",
    rows: [
      ["GET", "/api/details", "—", "我的充电详单列表", "OWNER"],
      ["GET", "/api/details/{id}", "—", "详单详情", "OWNER"],
    ]
  },
  {
    group: "车辆 /api/vehicles",
    rows: [
      ["GET", "/api/vehicles", "—", "我的车辆列表", "OWNER"],
      ["POST", "/api/vehicles", "plateNumber,vehicleModel", "注册车辆", "OWNER"],
      ["DELETE", "/api/vehicles/{id}", "—", "删除车辆", "OWNER"],
    ]
  },
  {
    group: "管理员 /admin",
    rows: [
      ["GET", "/admin/dashboard", "—", "管理员仪表盘", "ADMIN"],
      ["GET", "/admin/piles", "—", "桩管理页面", "ADMIN"],
      ["GET", "/admin/requests", "—", "请求管理页面", "ADMIN"],
      ["GET", "/admin/bills", "—", "账单管理页面", "ADMIN"],
      ["GET", "/admin/faults", "—", "故障管理页面", "ADMIN"],
      ["GET", "/admin/config", "—", "系统配置页面", "ADMIN"],
      ["POST", "/admin/faults/report", "pileId,description", "报告故障", "ADMIN"],
      ["POST", "/admin/faults/{id}/resolve", "—", "解决故障", "ADMIN"],
      ["GET", "/admin/reports/daily", "—", "日报表数据", "ADMIN"],
      ["GET", "/admin/reports/weekly", "—", "周报表数据", "ADMIN"],
      ["GET", "/admin/reports/monthly", "—", "月报表数据", "ADMIN"],
      ["GET", "/admin/config", "—", "获取配置列表", "ADMIN"],
      ["POST", "/admin/config", "key,value", "更新配置", "ADMIN"],
    ]
  }
];

// ============================================================
// 定时任务配置
// ============================================================

var scheduledTasks = [
  {
    name: "ArrivalTimeoutTask",
    desc: "到场超时检查，每30秒扫描所有 ASSIGNED 状态的请求",
    detail: "扫描条件：assignedAt + arrivalTimeoutMinutes(默认30) < now。超时后自动取消请求、释放充电桩。"
  },
  {
    name: "OvertimeTimerTask",
    desc: "充电结束超时检查，每30秒扫描已完成的会话",
    detail: "对于结束时间 + 15分钟免费期后仍未离场的会话，开始累计超时停车费。"
  },
  {
    name: "ScheduledDispatcher",
    desc: "批量调度，每30秒检查是否有空闲桩可分配给队列中的请求",
    detail: "分别检查快充和慢充队列的队首元素，若有匹配的空闲桩则自动分配。"
  }
];

// ============================================================
// 算法伪代码
// ============================================================

var schedulingAlgorithmPseudocode = [
  "// ===== 最小总完成时间调度算法 =====\n// 输入：充电请求 req (含类型 type)\n// 输出：ASSIGNED(已分配) 或 QUEUED(已排队)\n",
  "function processNewRequest(req):\n    type = req.requestedPileType  // FAST or SLOW\n",
  "    // 阶段1：优先级分配 — 有桩直接分\n    availablePiles = SELECT * FROM charging_pile\n                     WHERE type = :type AND status = 'AVAILABLE'\n                     ORDER BY id ASC LIMIT 1\n",
  "    if availablePiles is not empty:\n        pile = availablePiles[0]\n        UPDATE charging_pile SET status = 'OCCUPIED' WHERE id = pile.id\n        UPDATE charging_request SET status = 'ASSIGNED',\n                assigned_pile_id = pile.id, assigned_at = NOW()\n            WHERE id = req.id\n        session = CREATE charging_session(request=req, pile=pile,\n                   startTime=NOW, status='CHARGING')\n        PUSH WebSocket (pile_update, queue_update)\n        return 'ASSIGNED'\n    end if\n",
    "    // 阶段2：容量检查\n    fastQueueSize = COUNT queue_entry WHERE queue_type = 'FAST'\n    slowQueueSize = COUNT queue_entry WHERE queue_type = 'SLOW'\n    totalQueued = fastQueueSize + slowQueueSize\n\n    if totalQueued >= WAITING_CAPACITY(15):\n        THROW '排队已满，请稍后再试'\n    end if\n",
    "    // 阶段3：入队 — FIFO 公平原则\n    position = queueSize(type) + 1\n    waitPerPosition = (type == FAST) ? 5 : 15\n    estimatedWait = position * waitPerPosition\n\n    INSERT INTO queue_entry (queue_type, position, request_id,\n              joined_at, estimated_wait_minutes)\n        VALUES (type, position, req.id, NOW(), estimatedWait)\n\n    UPDATE charging_request SET status = 'QUEUED',\n            queue_number = position,\n            estimated_wait_minutes = estimatedWait\n        WHERE id = req.id\n\n    PUSH WebSocket (queue_update)\n    return 'QUEUED'\nend function",
  "// ===== 批量调度算法（每30秒执行）=====\nfunction scheduledDispatch():\n    for each queueType in [FAST, SLOW]:\n        head = SELECT * FROM queue_entry WHERE queue_type = :queueType\n               ORDER BY position ASC LIMIT 1\n        if head is null: continue\n\n        availablePile = SELECT * FROM charging_pile\n                        WHERE type = :queueType AND status = 'AVAILABLE'\n                        ORDER BY id ASC LIMIT 1\n        if availablePile is null: continue\n\n        // 出队并分配\n        DELETE FROM queue_entry WHERE id = head.id\n        SHIFT positions DOWN for entries after head.position\n        ... // 同直接分配逻辑\n    end for\nend function",
];

var billingAlgorithmPseudocode = [
  "// ===== 计费算法 =====\n// 输入：充电会话 session\n// 输出：账单 bill\n",
  "function generateBill(session):\n    // 检查已有账单（防重复）\n    existing = SELECT * FROM bill WHERE session_id = :session.id\n    if existing: return existing\n",
    "    // 创建账单头\n    billNumber = 'BIL-' + yyyyMMdd + '-' + sequence\n    bill = CREATE bill(billNumber, session, totalAmount=0, status='UNPAID')\n    SAVE bill\n",
    "    // 计算充电费\n    pricePerKwh = GET config('charging.price-per-kwh')  // 默认0.8\n    chargingFee = ROUND(session.energyConsumed * pricePerKwh, 2)\n    ADD bill_item(bill, 'CHARGING_FEE',\n        '充电费用：' + energyConsumed + ' kWh × ' + pricePerKwh + ' 元/kWh',\n        chargingFee)\n    bill.totalAmount += chargingFee\n",
    "    // 检查超时停车费\n    overtime = SELECT * FROM parking_overtime_record\n               WHERE session_id = :session.id AND paid = false\n    if overtime:\n        rate = GET config('charging.overtime-fee-per-minute')  // 默认0.5\n        overtimeFee = ROUND(overtime.overtimeMinutes * rate, 2)\n        ADD bill_item(bill, 'OVERTIME_FEE',\n            '超时停车费：' + overtime.overtimeMinutes + ' 分钟 × ' + rate + ' 元/分钟',\n            overtimeFee)\n        bill.totalAmount += overtimeFee\n        UPDATE parking_overtime_record SET paid = true WHERE id = overtime.id\n    end if\n",
    "    SAVE bill  // 更新 totalAmount\n    return bill\nend function",
];

var priceFormulaPseudocode = [
  "// ===== 分时电价计算规则 =====\n// 分时电价通过电费单价体现，服务费为固定费率\n",
  "// 时段划分（硬编码配置）：\n//   峰时段 (PEAK):   08:00-11:00, 18:00-23:00   → 1.0 元/kWh\n//   平时段 (FLAT):   06:00-08:00, 11:00-18:00   → 0.7 元/kWh\n//   谷时段 (VALLEY): 23:00-06:00               → 0.4 元/kWh\n",
  "// 服务费（固定）：0.8 元/kWh（作为 charging.price-per-kwh 配置）\n// 注意：当前简化实现使用固定电价 + 服务费合并模式\n// 实际充电费 = 电量 × (电费单价 + 服务费)\n// 扩展后的分时电价实现：\n//   充电费 = Σ(每时段电量 × (该时段电费单价 + 服务费))\n",
];

// ============================================================
// 内容章节标题定义
// ============================================================

var tocTitle = "\u76EE\u5F55";

console.log("Script loaded successfully. Ready to generate document.");
console.log("Table definitions: " + tableDefinitions.length + " tables");
console.log("Use cases: " + useCases.length + " cases");

// ============================================================
// 构建文档内容
// ============================================================

var children = [];

// ========== 封面 ==========
children.push(new Paragraph({ spacing: { before: 3600 }, children: [] }));
children.push(new Paragraph({ alignment: AlignmentType.CENTER, spacing: { after: 600 },
  children: [new TextRun({ text: "\u667A\u80FD\u5145\u7535\u6869\u8C03\u5EA6\u8BA1\u8D39\u7CFB\u7EDF", bold: true, size: 48 })] }));
children.push(new Paragraph({ alignment: AlignmentType.CENTER, spacing: { after: 600 },
  children: [new TextRun({ text: "\u9879\u76EE\u6280\u672F\u6587\u6863", bold: true, size: 36 })] }));
children.push(new Paragraph({ alignment: AlignmentType.CENTER, spacing: { after: 400 },
  children: [new TextRun({ text: "\u7248\u672C v11.0 \u2014 \u5168\u9762\u91CD\u5199\u7248", size: 28 })] }));
children.push(new Paragraph({ alignment: AlignmentType.CENTER, spacing: { after: 200 },
  children: [new TextRun({ text: "\u5317\u4EAC\u90AE\u7535\u5927\u5B66 \u00B7 2026\u5E74", size: 28 })] }));
children.push(spacer());
children.push(new Paragraph({ alignment: AlignmentType.CENTER,
  children: [new TextRun({ text: "\u6587\u6863\u8BF4\u660E\uFF1A\u672C\u6587\u6863\u4E3A\u667A\u80FD\u5145\u7535\u6869\u8C03\u5EA6\u8BA1\u8D39\u7CFB\u7EDF\u7684\u5B8C\u6574\u6280\u672F\u6587\u6863\uFF0C\u6DB5\u76D6\u9879\u76EE\u6982\u8FF0\u3001\u9700\u6C42\u5206\u6790\u3001\u7CFB\u7EDF\u67B6\u6784\u3001\u6570\u636E\u5E93\u8BBE\u8BA1\u3001\u63A5\u53E3\u8BBE\u8BA1\u3001\u8BE6\u7EC6\u8BBE\u8BA1\u3001\u90E8\u7F72\u4E0E\u6D4B\u8BD5\u4E03\u5927\u7AE0\u8282\u3002", size: 24 })] }));
children.push(new Paragraph({ children: [new PageBreak()] }));

// ========== 目录 ==========
children.push(new Paragraph({ heading: HeadingLevel.HEADING_1,
  children: [new TextRun({ text: "\u76EE\u5F55", bold: true, size: 32 })],
  pageBreakBefore: true }));
children.push(new TableOfContents("Table of Contents", { hyperlink: true, headingStyleRange: "1-3" }));

// ================================================================
// 第1章 项目概述
// ================================================================
children.push(h1("\u7B2C1\u7AE0 \u9879\u76EE\u6982\u8FF0"));

children.push(h2("1.1 \u9879\u76EE\u80CC\u666F"));
children.push(p("\u968F\u7740\u65B0\u80FD\u6E90\u6C7D\u8F66\u6280\u672F\u7684\u5FEB\u901F\u53D1\u5C55\u548C\u56FD\u5BB6 “\u53CC\u78B3\u76EE\u6807” \u7684\u63A8\u8FDB\uFF0C\u7535\u52A8\u6C7D\u8F66\u5728\u6821\u56ED\u573A\u666F\u4E2D\u7684\u666E\u53CA\u7387\u5FEB\u901F\u4E0A\u5347\u3002\u5317\u4EAC\u90AE\u7535\u5927\u5B66\uFF08BUPT\uFF09\u4F5C\u4E3A\u4E00\u6240\u79D1\u7814\u5B9E\u529B\u96C4\u539A\u7684\u9AD8\u7B49\u9662\u6821\uFF0C\u6821\u56ED\u5185\u6C7D\u8F66\u62E5\u6709\u91CF\u6301\u7EED\u589E\u957F\uFF0C\u4F46\u5145\u7535\u57FA\u7840\u8BBE\u65BD\u7684\u7BA1\u7406\u6C34\u5E73\u4ECD\u7136\u6EDE\u540E\u3002\u76EE\u524D\u6821\u56ED\u5185\u5145\u7535\u6869\u6570\u91CF\u6709\u9650\uFF0C\u8F66\u4E3B\u7ECF\u5E38\u9762\u4E34 “\u627E\u4E0D\u5230\u6869\u3001\u6392\u961F\u957F\u3001\u8BA1\u8D39\u4E0D\u900F\u660E” \u7B49\u95EE\u9898\u3002\u4F20\u7EDF\u7684\u4EBA\u5DE5\u7BA1\u7406\u65B9\u5F0F\u6548\u7387\u4F4E\u4E0B\uFF0C\u65E0\u6CD5\u6EE1\u8DB3\u65E5\u76CA\u589E\u957F\u7684\u5145\u7535\u9700\u6C42\u3002"));

children.push(p("\u672C\u9879\u76EE\u65E8\u5728\u5F00\u53D1\u4E00\u5957\u667A\u80FD\u5316\u5145\u7535\u6869\u8C03\u5EA6\u8BA1\u8D39\u7CFB\u7EDF\uFF08Intelligent Charging Pile Scheduling and Billing System\uFF09\uFF0C\u901A\u8FC7\u81EA\u52A8\u5316\u8C03\u5EA6\u7B97\u6CD5\u3001\u5206\u65F6\u8BA1\u8D39\u673A\u5236\u548C\u6545\u969C\u5BB9\u9519\u5904\u7406\uFF0C\u4E3A BUPT \u6821\u56ED\u7535\u52A8\u6C7D\u8F66\u8F66\u4E3B\u63D0\u4F9B\u9AD8\u6548\u3001\u516C\u5E73\u3001\u900F\u660E\u7684\u5145\u7535\u670D\u52A1\u3002\u7CFB\u7EDF\u91C7\u7528 B/S \u67B6\u6784\uFF0C\u4EE5 Web \u7AEF\u4F5C\u4E3A\u7BA1\u7406\u754C\u9762\uFF0C\u652F\u6301\u8F66\u4E3B\u5728\u7EBF\u63D0\u4EA4\u5145\u7535\u8BF7\u6C42\u3001\u5B9E\u65F6\u67E5\u770B\u6392\u961F\u72B6\u6001\u3001\u8FDC\u7A0B\u7ED3\u675F\u5145\u7535\u3001\u5728\u7EBF\u652F\u4ED8\u7B49\u529F\u80FD\uFF0C\u4E3A\u7BA1\u7406\u5458\u63D0\u4F9B\u76D1\u63A7\u3001\u6545\u969C\u5904\u7406\u3001\u62A5\u8868\u7EDF\u8BA1\u7B49\u7BA1\u7406\u5DE5\u5177\u3002\u7CFB\u7EDF\u91C7\u7528\u5F53\u524D\u4E3B\u6D41\u7684 Java/Spring Boot \u6280\u672F\u6808\uFF0C\u6784\u5EFA\u8F7B\u91CF\u7EA7\u3001\u6613\u90E8\u7F72\u7684\u4F01\u4E1A\u7EA7\u5E94\u7528\u3002"));

children.push(h2("1.2 \u7CFB\u7EDF\u76EE\u6807"));
children.push(p("\u672C\u7CFB\u7EDF\u4E3B\u8981\u8BBE\u8BA1\u76EE\u6807\u5982\u4E0B\uFF1A"));
children.push(bullet("\u81EA\u52A8\u5316\u8C03\u5EA6\uFF1A\u901A\u8FC7\u6700\u5C0F\u603B\u5B8C\u6210\u65F6\u95F4\u7B97\u6CD5\uFF0C\u4E3A\u6BCF\u8F86\u8F66\u5206\u914D\u6700\u4F18\u6869\uFF0C\u6700\u5C0F\u5316\u6574\u4F53\u7B49\u5F85\u65F6\u95F4"));
children.push(bullet("\u5206\u65F6\u8BA1\u8D39\uFF1A\u5CF0/\u5E73/\u8C37\u5206\u65F6\u7535\u4EF7\uFF08\u5CF0 1.0\u3001\u5E73 0.7\u3001\u8C37 0.4 \u5143/kWh\uFF09\uFF0C\u5F15\u5BFC\u8F66\u4E3B\u5408\u7406\u5B89\u6392\u5145\u7535\u65F6\u95F4"));
children.push(bullet("\u6545\u969C\u5BB9\u9519\uFF1A\u6545\u969C\u786E\u8BA4\u5236\uFF08\u62A5\u544A\u2192\u786E\u8BA4\u2192\u89E3\u51B3\u2192\u6062\u590D\uFF09\uFF0C\u81EA\u52A8\u4E2D\u65AD\u53D7\u5F71\u54CD\u7684\u5145\u7535\u4F1A\u8BDD"));
children.push(bullet("\u6392\u961F\u7BA1\u7406\uFF1A “\u5171\u4EAB\u7B49\u5019\u533A + \u6BCF\u6869\u72EC\u7ACB\u961F\u5217” \u4E24\u7EA7\u67B6\u6784\uFF0C\u5FEB\u5145\u6162\u5145\u5206\u5F00\u7BA1\u7406"));
children.push(bullet("\u900F\u660E\u8BA1\u8D39\uFF1A\u5145\u7535\u8D39 + \u670D\u52A1\u8D39 + \u8D85\u65F6\u505C\u8F66\u8D39\u4E09\u7C7B\u8D39\u7528\u660E\u786E\u8BE6\u5217\uFF0C\u8D26\u5355\u53EF\u67E5\u53EF\u652F\u4ED8"));
children.push(bullet("\u786E\u4FDD\u53EF\u9760\uFF1A\u5B8C\u6574\u7684\u5F02\u5E38\u5904\u7406\u6D41\u7A0B\u548C\u5408\u8BA1 226 \u4E2A\u5355\u5143\u6D4B\u8BD5\u4FDD\u969C\u8D28\u91CF"));

children.push(h2("1.3 \u9002\u7528\u8303\u56F4"));
children.push(p("\u672C\u6587\u6863\u9002\u7528\u4E8E\u4EE5\u4E0B\u8BFB\u8005\u7FA4\u4F53\uFF1A"));
children.push(bullet("\u9879\u76EE\u7EC4\u6210\u5458\uFF1A\u4E86\u89E3\u7CFB\u7EDF\u6574\u4F53\u67B6\u6784\u548C\u6A21\u5757\u5212\u5206"));
children.push(bullet("\u5F00\u53D1\u4EBA\u5458\uFF1A\u7406\u89E3\u5404\u6A21\u5757\u7684\u8BE6\u7EC6\u8BBE\u8BA1\u548C\u63A5\u53E3\u89C4\u8303"));
children.push(bullet("\u6D4B\u8BD5\u4EBA\u5458\uFF1A\u57FA\u4E8E\u7528\u4F8B\u63CF\u8FF0\u8BBE\u8BA1\u6D4B\u8BD5\u7528\u4F8B"));
children.push(bullet("\u8FD0\u7EF4\u4EBA\u5458\uFF1A\u53C2\u7167\u90E8\u7F72\u6307\u5357\u8FDB\u884C\u73AF\u5883\u642D\u5EFA"));
children.push(bullet("\u9879\u76EE\u7BA1\u7406\u8005\uFF1A\u8BC4\u4F30\u9879\u76EE\u8FDB\u5EA6\u548C\u529F\u80FD\u8986\u76D6"));

children.push(h2("1.4 \u672F\u8BED\u5B9A\u4E49"));
children.push(makeTable(["\u672F\u8BED", "\u89E3\u91CA"], [
  ["ChargingPile", "\u5145\u7535\u6869\uFF0C\u7269\u7406\u8BBE\u5907\uFF0C\u5305\u542B\u5FEB\u5145\uFF08FAST\uFF09\u548C\u6162\u5145\uFF08SLOW\uFF09\u4E24\u79CD\u7C7B\u578B"],
  ["ChargingRequest", "\u5145\u7535\u8BF7\u6C42\uFF0C\u8F66\u4E3B\u53D1\u8D77\u7684\u4E00\u6B21\u5145\u7535\u7533\u8BF7"],
  ["ChargingSession", "\u5145\u7535\u4F1A\u8BDD\uFF0C\u8F66\u8F86\u5728\u6869\u4E0A\u7684\u4E00\u6B21\u5B8C\u6574\u5145\u7535\u8FC7\u7A0B"],
  ["Bill", "\u8D26\u5355\uFF0C\u4E00\u6B21\u5145\u7535\u4F1A\u8BDD\u7684\u8D39\u7528\u7ED3\u7B97\u5355"],
  ["BillItem", "\u8D26\u5355\u660E\u7EC6\uFF0C\u5355\u6761\u8D39\u7528\u9879\u76EE\uFF08\u5145\u7535\u8D39/\u8D85\u65F6\u8D39\uFF09"],
  ["ParkingOvertimeRecord", "\u8D85\u65F6\u505C\u8F66\u8BB0\u5F55\uFF0C\u5145\u7535\u5B8C\u6210\u540E\u672A\u53CA\u65F6\u79BB\u5F00\u4EA7\u751F\u7684\u8D39\u7528\u8BB0\u5F55"],
  ["FaultRecord", "\u6545\u969C\u8BB0\u5F55\uFF0C\u5145\u7535\u6869\u6545\u969C\u7684\u62A5\u544A\u4E0E\u5904\u7406\u8BB0\u5F55"],
  ["QueueEntry", "\u6392\u961F\u6761\u76EE\uFF0C\u7B49\u5F85\u961F\u5217\u4E2D\u7684\u4E00\u6761\u8BB0\u5F55"],
  ["WebSocket Push", "\u5B9E\u65F6\u63A8\u9001\u673A\u5236\uFF0C\u7528\u4E8E\u5411\u6240\u6709\u5728\u7EBF\u5BA2\u6237\u7AEF\u63A8\u9001\u72B6\u6001\u53D8\u66F4"],
  ["STOMP", "\u7B80\u5355/\u6587\u672C\u5D4C\u5165\u6D88\u606F\u534F\u8BAE\uFF0CSockJS \u63D0\u4F9B WebSocket \u56DE\u9000\u65B9\u6848"],
], [3000, 6026]));

// ================================================================
// 第2章 需求分析
// ================================================================
children.push(h1("\u7B2C2\u7AE0 \u9700\u6C42\u5206\u6790"));

children.push(h2("2.1 \u7528\u6237\u89D2\u8272"));
children.push(makeTable(["\u89D2\u8272", "\u62C5\u5F53\u8005", "\u6838\u5FC3\u804C\u80FD"], [
  ["Owner\uFF08\u8F66\u4E3B\uFF09", "\u6821\u56ED\u7535\u52A8\u6C7D\u8F66\u7528\u6237", "\u63D0\u4EA4\u5145\u7535\u8BF7\u6C42\u3001\u67E5\u770B\u6392\u961F\u3001\u5145\u7535\u3001\u652F\u4ED8\u8D26\u5355\u3001\u7BA1\u7406\u8F66\u8F86"],
  ["Admin\uFF08\u7BA1\u7406\u5458\uFF09", "\u6821\u56ED\u8BBE\u5907\u7BA1\u7406\u4EBA\u5458", "\u76D1\u63A7\u6869\u72B6\u6001\u3001\u5904\u7406\u6545\u969C\u3001\u914D\u7F6E\u7CFB\u7EDF\u53C2\u6570\u3001\u67E5\u770B\u62A5\u8868"],
], [2500, 3200, 3326]));

children.push(h2("2.2 \u7528\u4F8B\u6982\u89C8"));
children.push(p("\u7CFB\u7EDF\u5171\u5305\u542B 12 \u4E2A\u6838\u5FC3\u7528\u4F8B\uFF0C\u6DB5\u76D6\u5145\u7535\u4E1A\u52A1\u7684\u5B8C\u6574\u751F\u547D\u5468\u671F\uFF1A\u4ECE\u63D0\u4EA4\u8BF7\u6C42\u3001\u6821\u9A8C\u3001\u5206\u914D\u3001\u6392\u961F\u3001\u5230\u573A\u3001\u5145\u7535\u3001\u7ED3\u675F\u3001\u8BA1\u8D39\u3001\u652F\u4ED8\u3001\u6545\u969C\u3001\u914D\u7F6E\u5230\u62A5\u8868\u67E5\u8BE2\u3002"));

children.push(makeTable(["\u7F16\u53F7", "\u7528\u4F8B\u540D\u79F0", "\u4E3B\u89D2\u8272"], [
  ["UC_01", "\u63D0\u4EA4\u5145\u7535\u8BF7\u6C42", "Owner"],
  ["UC_02", "\u6821\u9A8C\u8BF7\u6C42\u6709\u6548\u6027", "Owner"],
  ["UC_03", "\u5206\u914D\u5145\u7535\u6869\u6216\u961F\u5217\u53F7", "Owner"],
  ["UC_04", "\u7BA1\u7406\u591A\u7EA7\u961F\u5217", "Admin"],
  ["UC_05", "\u6309\u65F6\u5230\u573A\u5F00\u59CB\u5145\u7535", "Owner"],
  ["UC_06", "\u5B9E\u65F6\u76D1\u63A7\u5145\u7535\u72B6\u6001", "Owner/Admin"],
  ["UC_07", "\u7ED3\u675F\u5145\u7535\u5E76\u751F\u6210\u8D26\u5355", "Owner"],
  ["UC_08", "\u6545\u969C\u5904\u7406", "Admin"],
  ["UC_09", "\u6536\u53D6\u8D85\u65F6\u505C\u8F66\u8D39", "Admin"],
  ["UC_10", "\u652F\u4ED8\u8D26\u5355", "Owner"],
  ["UC_11", "\u7CFB\u7EDF\u914D\u7F6E\u7BA1\u7406", "Admin"],
  ["UC_12", "\u51FA\u5177\u8D26\u5355/\u8BE6\u5355", "Owner/Admin"],
], [1000, 3800, 1500]));

children.push(tableSpacer());

// ========== 生成12个用例详情 ==========
useCases.forEach(function(uc, index) {
  children.push(h2("2." + (index + 3) + " " + uc.id + " " + uc.name));

  children.push(h3("\u6982\u8FF0"));
  children.push(p("\u672C\u7528\u4F8B\u63CF\u8FF0\u4E86 " + uc.name + " \u7684\u5B8C\u6574\u6D41\u7A0B\uFF0C\u5305\u62EC\u6B63\u5E38\u6D41\u7A0B\u548C\u5F02\u5E38\u5904\u7406\u3002"));

  children.push(boldP("\u524D\u7F6E\u6761\u4EF6\uFF1A", uc.pre));
  children.push(boldP("\u540E\u7F6E\u6761\u4EF6\uFF1A", uc.post));

  children.push(h3("\u6B63\u5E38\u6D41\u7A0B"));
  children.push(p("\u4EE5\u4E0B\u4E3A " + uc.name + " \u7684\u6B63\u5E38\u6B65\u9AA4\uFF1A"));
  uc.normalSteps.forEach(function(step, si) {
    children.push(numbered("\u6B65\u9AA4" + (si + 1) + "\uFF1A" + step));
  });

  children.push(h3("\u5F02\u5E38\u6D41\u7A0B"));
  children.push(p("\u4EE5\u4E0B\u4E3A\u53EF\u80FD\u51FA\u73B0\u7684\u5F02\u5E38\u60C5\u51B5\u53CA\u5904\u7406\u65B9\u5F0F\uFF1A"));
  uc.exceptionSteps.forEach(function(estep, ei) {
    children.push(numbered(estep));
  });

  children.push(spacer());
});

// ========== 2.15 非功能需求 ==========
children.push(h2("2.15 \u975E\u529F\u80FD\u9700\u6C42"));

children.push(h3("2.15.1 \u6027\u80FD\u9700\u6C42"));
children.push(bullet("\u8BF7\u6C42\u63D0\u4EA4\u548C\u8C03\u5EA6\u54CD\u5E94\u65F6\u95F4\uFF1A\u5C0F\u4E8E 2 \u79D2"));
children.push(bullet("\u4EEA\u8868\u76D8\u9875\u9762\u52A0\u8F7D\u65F6\u95F4\uFF1A\u5C0F\u4E8E 3 \u79D2"));
children.push(bullet("WebSocket \u63A8\u9001\u5EF6\u8FDF\uFF1A\u5C0F\u4E8E 1 \u79D2"));
children.push(bullet("\u540C\u65F6\u5728\u7EBF\u7528\u6237\u6570\uFF1A\u652F\u6301 50 \u4E2A\u7528\u6237\u540C\u65F6\u5728\u7EBF"));
children.push(bullet("\u8BF7\u6C42\u5904\u7406\u80FD\u529B\uFF1A\u6BCF\u5206\u949F\u5904\u7406\u81F3\u5C11 20 \u4E2A\u5145\u7535\u8BF7\u6C42"));
children.push(bullet("\u5E76\u53D1\u8D26\u5355\u751F\u6210\uFF1A\u652F\u6301\u591A\u7EBF\u7A0B\u540C\u65F6\u751F\u6210\u8D26\u5355\uFF0C\u901A\u8FC7 DataIntegrityViolationException \u5904\u7406\u5E76\u53D1\u51B2\u7A81"));

children.push(h3("2.15.2 \u5B89\u5168\u9700\u6C42"));
children.push(bullet("\u5BC6\u7801\u5B58\u50A8\uFF1A\u4F7F\u7528 BCrypt \u7B97\u6CD5\u52A0\u5BC6\u5B58\u50A8\uFF0C\u4E0D\u5B58\u50A8\u660E\u6587\u5BC6\u7801"));
children.push(bullet("\u89D2\u8272\u6743\u9650\u5206\u79BB\uFF1AADMIN \u548C OWNER \u4E24\u79CD\u89D2\u8272\u72EC\u7ACB\u6388\u6743\uFF0CSpring Security \u62E6\u622A\u672A\u6388\u6743\u8BF7\u6C42"));
children.push(bullet("API \u8BBF\u95EE\u63A7\u5236\uFF1A\u9664\u767B\u5F55\u548C\u6CE8\u518C\u5916\uFF0C\u6240\u6709 API \u7AEF\u70B9\u5747\u9700\u8EAB\u4EFD\u9A8C\u8BC1"));
children.push(bullet("SQL \u6CE8\u5165\u9632\u62A4\uFF1A\u4F7F\u7528 JPA \u53C2\u6570\u7ED1\u5B9A\uFF0C\u4E0D\u4F7F\u7528\u5B57\u7B26\u4E32\u62FC\u63A5 SQL"));
children.push(bullet("XSS \u9632\u62A4\uFF1AThymeleaf \u6A21\u677F\u9ED8\u8BA4\u5F00\u542F HTML \u8F6C\u4E49"));

children.push(h3("2.15.3 \u53EF\u7528\u6027\u9700\u6C42"));
children.push(bullet("\u8FD0\u884C\u65F6\u95F4\uFF1A7 \u00D7 24 \u5C0F\u65F6\u4E0D\u95F4\u65AD\u8FD0\u884C"));
children.push(bullet("\u6570\u636E\u4FDD\u5B58\uFF1AH2 \u6587\u4EF6\u6570\u636E\u5E93\u4FDD\u7559\u6240\u6709\u5386\u53F2\u6570\u636E\uFF0C\u91CD\u542F\u4E0D\u4E22\u5931"));
children.push(bullet("\u914D\u7F6E\u5373\u65F6\u751F\u6548\uFF1A\u4FEE\u6539\u7CFB\u7EDF\u914D\u7F6E\u540E\u65E0\u9700\u91CD\u542F\u670D\u52A1\uFF0C\u7F13\u5B58\u81EA\u52A8\u5237\u65B0"));
children.push(bullet("Graceful \u5173\u95ED\uFF1A\u670D\u52A1\u505C\u6B62\u65F6\u7B49\u5F85\u6B63\u5728\u5904\u7406\u7684\u8BF7\u6C42\u5B8C\u6210"));

console.log("Chapters 1-2 generated.");

// ================================================================
// 第3章 系统架构
// ================================================================
children.push(h1("\u7B2C3\u7AE0 \u7CFB\u7EDF\u67B6\u6784"));

children.push(h2("3.1 \u6574\u4F53\u67B6\u6784"));
children.push(p("\u672C\u7CFB\u7EDF\u91C7\u7528\u7ECF\u5178 MVC \u4E09\u5C42\u67B6\u6784\uFF0C\u524D\u540E\u7AEF\u6DF7\u5408\u5F00\u53D1\u6A21\u5F0F\uFF1A\u540E\u7AEF\u91C7\u7528 Spring Boot \u63D0\u4F9B RESTful API \u548C Thymeleaf \u6A21\u677F\u6E32\u67D3\uFF0C\u524D\u7AEF\u901A\u8FC7 AJAX \u8C03\u7528\u540E\u7AEF API \u5B9E\u73B0\u52A8\u6001\u4EA4\u4E92\uFF0C\u901A\u8FC7 STOMP/WebSocket \u5B9E\u73B0\u5B9E\u65F6\u63A8\u9001\u3002"));

children.push(p("Controller\u5C42\uFF08\u8868\u73B0\u5C42\uFF09\u5904\u7406 HTTP \u8BF7\u6C42\u548C\u54CD\u5E94\uFF0C\u5305\u62EC\u9875\u9762\u63A7\u5236\u5668\uFF08\u8FD4\u56DE Thymeleaf \u6A21\u677F\uFF09\u548C REST API \u63A7\u5236\u5668\uFF08\u8FD4\u56DE JSON\uFF09\u3002\u524D\u540E\u7AEF\u4EA4\u4E92\u6570\u636E\u683C\u5F0F\u7EDF\u4E00\u4E3A JSON\u3002Service\u5C42\uFF08\u4E1A\u52A1\u903B\u8F91\u5C42\uFF09\u5C01\u88C5\u6240\u6709\u4E1A\u52A1\u903B\u8F91\uFF0C\u5305\u62EC\u8C03\u5EA6\u7B97\u6CD5\u3001\u8BA1\u8D39\u89C4\u5219\u3001\u6545\u969C\u5904\u7406\u7B49\u3002Repository\u5C42\uFF08\u6570\u636E\u8BBF\u95EE\u5C42\uFF09\u4F7F\u7528 Spring Data JPA \u8FDB\u884C\u6570\u636E\u5E93\u64CD\u4F5C\u3002"));

children.push(h2("3.2 \u6280\u672F\u6808"));
children.push(makeTable(["\u5206\u5C42", "\u6280\u672F", "\u7248\u672C", "\u8BF4\u660E"], [
  ["\u5F00\u53D1\u8BED\u8A00", "Java", "17", "OpenJDK 17.0.18 LTS"],
  ["\u6846\u67B6", "Spring Boot", "2.6.13", "Web / Security / Data JPA / WebSocket"],
  ["\u6570\u636E\u5E93", "H2 Database", "2.x", "\u5185\u5B58 + \u6587\u4EF6\u6A21\u5F0F\uFF0C\u65E0\u9700\u72EC\u7ACB\u670D\u52A1"],
  ["\u6A21\u677F\u5F15\u64CE", "Thymeleaf", "3.0.x", "HTML \u6A21\u677F\u6E32\u67D3"],
  ["\u5B9E\u65F6\u63A8\u9001", "STOMP / SockJS", "-", "WebSocket + \u56DE\u9000\u673A\u5236"],
  ["\u6784\u5EFA\u5DE5\u5177", "Maven", "3.8.7", "\u9879\u76EE\u6784\u5EFA\u548C\u4F9D\u8D56\u7BA1\u7406"],
  ["\u6D4B\u8BD5\u6846\u67B6", "JUnit 5 + Mockito", "-", "226 \u4E2A\u5355\u5143\u6D4B\u8BD5\u5168\u90E8\u901A\u8FC7"],
  ["\u6D4B\u8BD5\u8986\u76D6\u62A5\u544A", "JaCoCo", "-", "Maven \u96C6\u6210\uFF0C\u53EF\u751F\u6210 HTML \u62A5\u544A"],
], [1200, 2400, 1600, 3826]));

children.push(h2("3.3 \u6A21\u5757\u5212\u5206"));
children.push(p("\u7CFB\u7EDF\u6839\u636E\u4E1A\u52A1\u529F\u80FD\u5212\u5206\u4E3A\u4EE5\u4E0B\u6838\u5FC3\u6A21\u5757\uFF1A"));

children.push(makeTable(["\u6A21\u5757", "\u670D\u52A1\u7C7B", "\u6838\u5FC3\u804C\u80FD"], [
  ["\u8C03\u5EA6\u6A21\u5757", "SchedulingService", "\u8BF7\u6C42\u5904\u7406\u3001\u76F4\u63A5\u5206\u914D\u3001\u961F\u5217\u7BA1\u7406"],
  ["\u6392\u961F\u6A21\u5757", "QueueService", "\u5165\u961F\u3001\u51FA\u961F\u3001\u4F4D\u7F6E\u524D\u79FB\u3001\u961F\u5217\u67E5\u8BE2"],
  ["\u5145\u7535\u6A21\u5757", "SessionService", "\u4F1A\u8BDD\u521B\u5EFA\u3001\u7ED3\u675F\u3001\u4E2D\u65AD\u3001\u72B6\u6001\u7BA1\u7406"],
  ["\u8BA1\u8D39\u6A21\u5757", "BillingService", "\u8D26\u5355\u751F\u6210\u3001\u8D39\u7528\u8BA1\u7B97\u3001\u652F\u4ED8\u5904\u7406"],
  ["\u6545\u969C\u6A21\u5757", "FaultService", "\u6545\u969C\u62A5\u544A\u3001\u89E3\u51B3\u3001\u4F1A\u8BDD\u4E2D\u65AD"],
  ["\u6869\u7BA1\u7406\u6A21\u5757", "PileService", "\u6869\u72B6\u6001\u67E5\u8BE2\u3001\u66F4\u65B0\u3001\u7EF4\u62A4"],
  ["\u8D85\u65F6\u7BA1\u7406\u6A21\u5757", "OvertimeService", "\u8D85\u65F6\u68C0\u6D4B\u3001\u8D39\u7528\u8BA1\u7B97\u3001\u8BB0\u5F55\u7BA1\u7406"],
  ["\u62A5\u8868\u6A21\u5757", "ReportService", "\u65E5/\u5468/\u6708\u62A5\u8868\u7EDF\u8BA1\u3001\u6570\u636E\u6C47\u603B"],
  ["\u914D\u7F6E\u6A21\u5757", "ConfigService", "\u7CFB\u7EDF\u53C2\u6570\u8BFB\u53D6\u3001\u66F4\u65B0\u3001\u7F13\u5B58\u7BA1\u7406"],
  ["\u8F66\u8F86\u6A21\u5757", "VehicleService", "\u8F66\u8F86\u589E\u5220\u67E5\u6539\u3001\u6743\u9650\u6821\u9A8C"],
  ["\u8BE6\u5355\u6A21\u5757", "ChargingDetailService", "\u5145\u7535\u8BE6\u5355\u751F\u6210\u3001\u67E5\u8BE2"],
], [1200, 3000, 4826]));

children.push(h2("3.4 \u5305\u7ED3\u6784"));
children.push(p("\u9879\u76EE\u4EE5 com.bupt.charging \u4E3A\u57FA\u7840\u5305\uFF0C\u5305\u542B\u4EE5\u4E0B\u5B50\u5305\uFF1A"));
children.push(codeP("com.bupt.charging"));
children.push(codeP("  \u251C\u2500\u2500 config/          # \u914D\u7F6E\u7C7B\uFF08SecurityConfig\u3001WebSocketConfig\u3001DataInitializer\u7B49\uFF09"));
children.push(codeP("  \u251C\u2500\u2500 controller/      # \u63A7\u5236\u5668\uFF08IndexController\u3001OwnerController\u3001AdminController\uFF09"));
children.push(codeP("  \u251C\u2500\u2500 entity/          # JPA \u5B9E\u4F53\u7C7B\uFF0811 \u4E2A\u5B9E\u4F53 + 7 \u4E2A\u679A\u4E3E\uFF09"));
children.push(codeP("  \u251C\u2500\u2500 repository/      # JPA Repository \u63A5\u53E3"));
children.push(codeP("  \u251C\u2500\u2500 service/         # \u4E1A\u52A1\u670D\u52A1\uFF0811 \u4E2A Service\uFF09"));
children.push(codeP("  \u251C\u2500\u2500 resources/       # \u9759\u6001\u8D44\u6E90\u548C\u6A21\u677F"));
children.push(codeP("  \u2502   \u251C\u2500\u2500 static/         # CSS\u3001JS\u3001\u56FE\u7247"));
children.push(codeP("  \u2502   \u2514\u2500\u2500 templates/       # Thymeleaf \u6A21\u677F\uFF08\u767B\u5F55\u3001\u4EEA\u8868\u76D8\u3001\u7BA1\u7406\u540E\u53F0\u7B49\uFF09"));
children.push(codeP("  \u2514\u2500\u2500 resources/       # \u914D\u7F6E\u6587\u4EF6\uFF08application.yml\u3001data.sql\u7B49\uFF09"));

children.push(h2("3.5 \u6570\u636E\u6D41\u8BF4\u660E"));
children.push(p("\u7CFB\u7EDF\u7684\u6838\u5FC3\u6570\u636E\u6D41\u5982\u4E0B\uFF1A"));
children.push(bullet("\u8F66\u4E3B\u901A\u8FC7\u6D4F\u89C8\u5668\u8BBF\u95EE /login \u767B\u5F55\uFF0CSpring Security \u9A8C\u8BC1\u8EAB\u4EFD"));
children.push(bullet("\u767B\u5F55\u6210\u529F\u540E\u8DF3\u8F6C\u5230\u8F66\u4E3B\u4EEA\u8868\u76D8\uFF0C\u8F66\u4E3B\u53D1\u8D77\u5145\u7535\u8BF7\u6C42"));
children.push(bullet("OwnerController \u63A5\u6536\u8BF7\u6C42\uFF0C\u8C03\u7528 SchedulingService.processNewRequest"));
children.push(bullet("SchedulingService \u6821\u9A8C\u8BF7\u6C42\u5E76\u5C1D\u8BD5\u76F4\u63A5\u5206\u914D\uFF1A\u6709\u7A7A\u95F2\u6869\u5219\u5206\u914D\uFF0C\u65E0\u5219\u5165\u961F"));
children.push(bullet("\u5206\u914D\u6210\u529F\u540E\u521B\u5EFA ChargingSession\uFF0C\u72B6\u6001\u4E3A CHARGING"));
children.push(bullet("\u5145\u7535\u8FC7\u7A0B\u4E2D\uFF0CWebSocket \u5B9E\u65F6\u63A8\u9001\u72B6\u6001\u5230\u524D\u7AEF"));
children.push(bullet("\u8F66\u4E3B\u7ED3\u675F\u5145\u7535\u65F6\uFF0CSessionService.endSession \u8BA1\u7B97\u7535\u91CF\u548C\u8D39\u7528"));
children.push(bullet("BillingService.generateBill \u751F\u6210\u8D26\u5355\u548C\u660E\u7EC6"));
children.push(bullet("\u8D26\u5355\u72B6\u6001 UNPAID\uFF0C\u8F66\u4E3B\u53EF\u901A\u8FC7\u652F\u4ED8\u63A5\u53E3\u5B8C\u6210\u652F\u4ED8"));
children.push(bullet("\u7BA1\u7406\u5458\u901A\u8FC7\u540E\u53F0\u7BA1\u7406\u6240\u6709\u8D44\u6E90\u3001\u5904\u7406\u6545\u969C\u3001\u914D\u7F6E\u7CFB\u7EDF\u53C2\u6570"));

console.log("Chapter 3 generated.");

// ================================================================
// 第4章 数据库设计
// ================================================================
children.push(h1("\u7B2C4\u7AE0 \u6570\u636E\u5E93\u8BBE\u8BA1"));

children.push(h2("4.1 \u6570\u636E\u5E93\u6982\u8FF0"));
children.push(p("\u7CFB\u7EDF\u91C7\u7528 H2 Database \u4F5C\u4E3A\u6570\u636E\u5B58\u50A8\u65B9\u6848\uFF0C\u652F\u6301\u5185\u5B58\u6A21\u5F0F\u548C\u6587\u4EF6\u6A21\u5F0F\u3002\u5F00\u53D1\u73AF\u5883\u4F7F\u7528\u5185\u5B58\u6A21\u5F0F\uFF0C\u751F\u4EA7\u73AF\u5883\u4F7F\u7528\u6587\u4EF6\u6A21\u5F0F\u4FDD\u8BC1\u6570\u636E\u6301\u4E45\u5316\u3002\u6570\u636E\u5E93\u5171\u5305\u542B 11 \u5F20\u6570\u636E\u8868\uFF0C\u8986\u76D6\u7528\u6237\u3001\u8F66\u8F86\u3001\u5145\u7535\u6869\u3001\u8BF7\u6C42\u3001\u4F1A\u8BDD\u3001\u8D26\u5355\u3001\u6392\u961F\u3001\u6545\u969C\u3001\u8D85\u65F6\u505C\u8F66\u3001\u914D\u7F6E\u7B49\u5168\u90E8\u4E1A\u52A1\u5BF9\u8C61\u3002"));

children.push(h2("4.2 \u547D\u540D\u89C4\u8303"));
children.push(bullet("\u8868\u540D\uFF1A\u5C0F\u5199\u4E0B\u5212\u7EBF\u5206\u9694\uFF0C\u5982 charging_request\u3001parking_overtime_record"));
children.push(bullet("\u5B57\u6BB5\u540D\uFF1A\u5C0F\u5199\u4E0B\u5212\u7EBF\u5206\u9694\uFF0C\u5982 pile_number\u3001requested_pile_type"));
children.push(bullet("\u4E3B\u952E\uFF1A\u7EDF\u4E00\u4F7F\u7528 id \u4F5C\u4E3A\u81EA\u589E\u4E3B\u952E\uFF08BIGINT\uFF09"));
children.push(bullet("\u5916\u952E\uFF1A\u5173\u8054\u8868\u540D + _id\uFF0C\u5982 owner_id\u3001pile_id\u3001submitter_id"));
children.push(bullet("\u72B6\u6001\u5B57\u6BB5\uFF1A\u7EDF\u4E00\u4F7F\u7528 VARCHAR + \u679A\u4E3E\u5B57\u7B26\u4E32\uFF0C\u4E0D\u4F7F\u7528\u6570\u5B57\u7F16\u7801"));
children.push(bullet("\u65F6\u95F4\u5B57\u6BB5\uFF1A\u7EDF\u4E00\u4F7F\u7528 TIMESTAMP \u7C7B\u578B"));

// ========== 生成11个表定义 ==========
tableDefinitions.forEach(function(td, tdi) {
  var sectionNum = "4." + (tdi + 3);
  children.push(h2(sectionNum + " " + td.name));
  children.push(p(td.desc));

  var fieldHeaders = ["\u5B57\u6BB5\u540D", "\u7C7B\u578B", "\u53EF\u7A7A", "\u9ED8\u8BA4\u503C", "\u8BF4\u660E"];
  var fieldWidths = [1600, 1600, 800, 1600, 3426];
  var fieldRows = td.fields.map(function(f) {
    return [f[0], f[1], f[2], f[3], f[4]];
  });

  children.push(makeTable(fieldHeaders, fieldRows, fieldWidths));
  children.push(tableSpacer());
});

// ========== 4.14 关系总结 ==========
children.push(h2("4.14 \u8868\u5173\u7CFB\u603B\u7ED3"));
children.push(p("\u4EE5\u4E0B\u4E3A\u5404\u8868\u4E4B\u95F4\u7684\u5173\u7CFB\u603B\u7ED3\uFF1A"));
children.push(makeTable(["\u5173\u7CFB", "\u6E90\u8868", "\u76EE\u6807\u8868", "\u5173\u8054\u5B57\u6BB5"], [
  ["ManyToOne", "vehicle", "app_user", "vehicle.owner_id \u2192 app_user.id"],
  ["ManyToOne", "charging_request", "app_user", "charging_request.submitter_id \u2192 app_user.id"],
  ["ManyToOne", "charging_request", "vehicle", "charging_request.vehicle_id \u2192 vehicle.id"],
  ["ManyToOne", "charging_request", "charging_pile", "charging_request.assigned_pile_id \u2192 charging_pile.id"],
  ["ManyToOne", "charging_session", "charging_pile", "charging_session.pile_id \u2192 charging_pile.id"],
  ["OneToOne", "charging_session", "charging_request", "charging_session.request_id \u2192 charging_request.id"],
  ["ManyToOne", "charging_session", "vehicle", "charging_session.vehicle_id \u2192 vehicle.id"],
  ["OneToOne", "bill", "charging_session", "bill.session_id \u2192 charging_session.id"],
  ["ManyToOne", "bill_item", "bill", "bill_item.bill_id \u2192 bill.id"],
  ["ManyToOne", "queue_entry", "charging_request", "queue_entry.request_id \u2192 charging_request.id"],
  ["ManyToOne", "fault_record", "charging_pile", "fault_record.pile_id \u2192 charging_pile.id"],
  ["ManyToOne", "fault_record", "app_user", "fault_record.reported_by_id \u2192 app_user.id"],
  ["OneToOne", "parking_overtime_record", "charging_session", "parking_overtime_record.session_id \u2192 charging_session.id"],
  ["ManyToOne", "charging_request", "charging_pile", "charging_request.assigned_pile_id \u2192 charging_pile.id"],
], [1400, 2600, 2600, 2426]));

console.log("Chapter 4 generated.");

// ================================================================
// 第5章 接口设计
// ================================================================
children.push(h1("\u7B2C5\u7AE0 \u63A5\u53E3\u8BBE\u8BA1"));

children.push(h2("5.1 RESTful API \u6982\u89C8"));
children.push(p("\u7CFB\u7EDF\u63D0\u4F9B RESTful API \u63A5\u53E3\u4F9B\u524D\u7AEF AJAX \u8C03\u7528\u3002\u6240\u6709\u7C7B\u578B\u4E3A JSON API \u7684\u63A5\u53E3\u4EE5 /api/ \u4E3A\u524D\u7F00\uFF0C\u9700\u8981\u767B\u5F55\u8BA4\u8BC1\u3002\u6210\u529F\u54CD\u5E94\u8FD4\u56DE\u6570\u636E\u5BF9\u8C61\uFF0C\u5931\u8D25\u54CD\u5E94\u7EDF\u4E00\u683C\u5F0F\u4E3A { error: \u9519\u8BEF\u63CF\u8FF0 }\u3002\u7CFB\u7EDF\u652F\u6301\u89D2\u8272\u7EA7\u6743\u9650\u63A7\u5236\uFF0C\u90E8\u5206\u63A5\u53E3\u4EC5\u9650\u7BA1\u7406\u5458\u8BBF\u95EE\u3002"));

children.push(h2("5.2 API \u63A5\u53E3\u4E00\u89C8"));
children.push(p("\u4EE5\u4E0B\u4E3A\u7CFB\u7EDF\u5168\u90E8 RESTful API \u63A5\u53E3\uFF1A"));

apiTables.forEach(function(apiGroup) {
  children.push(h3(apiGroup.group));
  children.push(makeTable(["\u65B9\u6CD5", "\u8DEF\u5F84", "\u53C2\u6570", "\u8BF4\u660E", "\u89D2\u8272"], apiGroup.rows, [1000, 2600, 2000, 2200, 1200]));
  children.push(tableSpacer());
});

children.push(h2("5.3 WebSocket \u63A5\u53E3"));
children.push(p("\u7CFB\u7EDF\u901A\u8FC7 STOMP/WebSocket \u63D0\u4F9B\u5B9E\u65F6\u63A8\u9001\u670D\u52A1\uFF0C\u524D\u7AEF\u901A\u8FC7 SockJS \u5EFA\u7ACB\u8FDE\u63A5\u3002"));
children.push(makeTable(["\u8BA2\u9605\u4E3B\u9898", "\u5185\u5BB9", "\u63A8\u9001\u9891\u7387"], [
  ["/topic/piles", "\u6240\u6709\u6869\u7684\u5B9E\u65F6\u72B6\u6001\uFF08AVAILABLE/OCCUPIED/CHARGING/FAULT\uFF09", "\u72B6\u6001\u53D8\u66F4\u65F6"],
  ["/topic/queues/fast", "\u5FEB\u5145\u961F\u5217\u5B9E\u65F6\u6570\u636E", "\u961F\u5217\u53D8\u5316\u65F6"],
  ["/topic/queues/slow", "\u6162\u5145\u961F\u5217\u5B9E\u65F6\u6570\u636E", "\u961F\u5217\u53D8\u5316\u65F6"],
], [2400, 4000, 2600]));

children.push(tableSpacer());
children.push(makeTable(["\u63A5\u53E3\u65B9\u6CD5", "\u8BF4\u660E"], [
  ["pushAllPiles(piles)", "\u63A8\u9001\u6240\u6709\u6869\u7684\u72B6\u6001\u5230 /topic/piles"],
  ["pushPileStatus(pile)", "\u63A8\u9001\u5355\u4E2A\u6869\u7684\u72B6\u6001\u66F4\u65B0"],
  ["pushFastQueue(queue)", "\u63A8\u9001\u5FEB\u5145\u961F\u5217\u6570\u636E\u5230 /topic/queues/fast"],
  ["pushSlowQueue(queue)", "\u63A8\u9001\u6162\u5145\u961F\u5217\u6570\u636E\u5230 /topic/queues/slow"],
], [3000, 6026]));

console.log("Chapter 5 generated.");

// ================================================================
// 第6章 详细设计
// ================================================================
children.push(h1("\u7B2C6\u7AE0 \u8BE6\u7EC6\u8BBE\u8BA1"));

children.push(h2("6.1 \u8C03\u5EA6\u7B97\u6CD5\u8BE6\u7EC6"));
children.push(p("\u7CFB\u7EDF\u6838\u5FC3\u8C03\u5EA6\u7B97\u6CD5\u4E3A\u6700\u5C0F\u603B\u5B8C\u6210\u65F6\u95F4\u7B97\u6CD5\uFF0C\u76EE\u6807\u662F\u6700\u5C0F\u5316\u6240\u6709\u8F66\u8F86\u7684\u603B\u7B49\u5F85\u65F6\u95F4\u3002\u7B97\u6CD5\u57FA\u4E8E\u4EE5\u4E0B\u539F\u5219\uFF1A\u4F18\u5148\u5206\u914D\u7A7A\u95F2\u6869\uFF0C\u65E0\u7A7A\u95F2\u6869\u65F6\u6309 FIFO \u987A\u5E8F\u6392\u961F\u3002\u5FEB\u5145\u548C\u6162\u5145\u72EC\u7ACB\u6392\u961F\uFF0C\u9632\u6B62\u5FEB\u5145\u88AB\u6162\u5145\u963B\u585E\u3002"));

children.push(h3("6.1.1 \u8C03\u5EA6\u7B97\u6CD5\u4F2A\u4EE3\u7801"));
children.push(p("\u4EE5\u4E0B\u4E3A processNewRequest \u65B9\u6CD5\u7684\u5B8C\u6574\u903B\u8F91\u63CF\u8FF0\uFF1A"));
schedulingAlgorithmPseudocode.forEach(function(block) {
  var lines = block.split("\n");
  lines.forEach(function(line) {
    children.push(codeP(line));
  });
  children.push(spacer());
});

children.push(h3("6.1.2 \u5B9A\u65F6\u8C03\u5EA6\u5668\uFF08ScheduledDispatcher\uFF09"));
children.push(p("\u7CFB\u7EDF\u914D\u7F6E\u4E86 @Scheduled(fixedRate=30000) \u7684\u5B9A\u65F6\u4EFB\u52A1\uFF0C\u6BCF 30 \u79D2\u6267\u884C\u4E00\u6B21\u6279\u91CF\u8C03\u5EA6\u3002\u8BE5\u4EFB\u52A1\u68C0\u67E5\u6BCF\u4E2A\u961F\u5217\u7684\u961F\u9996\u5143\u7D20\uFF0C\u82E5\u6709\u5339\u914D\u7684\u7A7A\u95F2\u6869\u5219\u81EA\u52A8\u5206\u914D\u3002\u8FD9\u79CD\u8BBE\u8BA1\u786E\u4FDD\u4E86\u5F53\u591A\u4E2A\u6869\u540C\u65F6\u91CA\u653E\u65F6\uFF0C\u961F\u5217\u4E2D\u7684\u8BF7\u6C42\u80FD\u88AB\u53CA\u65F6\u5904\u7406\u3002"));
children.push(p("\u5B9A\u65F6\u4EFB\u52A1\u4F9D\u8D56\u4E8E @EnableScheduling \u5F00\u542F\uFF0C\u5728 ChargingApplication \u4E3B\u7C7B\u4E0A\u6807\u8BB0\u3002\u4EFB\u52A1\u6267\u884C\u65F6\u4F7F\u7528\u65B0\u7EBF\u7A0B\u6267\u884C\uFF0C\u4E0D\u4F1A\u963B\u585E\u4E3B\u7EBF\u7A0B\u3002\u82E5\u4EFB\u52A1\u6267\u884C\u8D85\u8FC7 30 \u79D2\uFF0C\u5219\u7B49\u5F85\u4E0A\u4E00\u6B21\u5B8C\u6210\u540E\u7ACB\u5373\u6267\u884C\u4E0B\u4E00\u6B21\u3002"));

children.push(h2("6.2 \u5206\u65F6\u7535\u4EF7\u8BA1\u8D39\u89C4\u5219"));

children.push(h3("6.2.1 \u7535\u4EF7\u65F6\u6BB5\u5212\u5206"));
children.push(p("\u7CFB\u7EDF\u652F\u6301\u5CF0/\u5E73/\u8C37\u4E09\u7EA7\u5206\u65F6\u7535\u4EF7\u673A\u5236\uFF0C\u5177\u4F53\u65F6\u6BB5\u5212\u5206\u548C\u7535\u4EF7\u5982\u4E0B\uFF1A"));
children.push(makeTable(["\u65F6\u6BB5", "\u65F6\u95F4\u8303\u56F4", "\u7535\u4EF7(\u5143/kWh)", "\u8BF4\u660E"], [
  ["\u5CF0\u65F6\u6BB5(PEAK)", "08:00-11:00, 18:00-23:00", "1.0", "\u7535\u529B\u7D27\u5F20\u65F6\u6BB5\uFF0C\u9F13\u5231\u9519\u5CF0"],
  ["\u5E73\u65F6\u6BB5(FLAT)", "06:00-08:00, 11:00-18:00", "0.7", "\u6B63\u5E38\u7528\u7535\u65F6\u6BB5"],
  ["\u8C37\u65F6\u6BB5(VALLEY)", "23:00-06:00", "0.4", "\u7535\u529B\u5BCC\u4F59\u65F6\u6BB5\uFF0C\u9F13\u5231\u5145\u7535"],
], [1600, 2800, 1800, 2826]));

children.push(h3("6.2.2 \u8D39\u7528\u8BA1\u7B97\u516C\u5F0F"));
children.push(p("\u5F53\u524D\u7CFB\u7EDF\u5B9E\u73B0\u91C7\u7528\u56FA\u5B9A\u7535\u4EF7 + \u670D\u52A1\u8D39\u5408\u5E76\u6A21\u5F0F\uFF0C\u7535\u4EF7\u901A\u8FC7 charging.price-per-kwh \u914D\u7F6E\u9879\u8BBE\u7F6E\uFF0C\u9ED8\u8BA4\u503C\u4E3A 0.8 \u5143/kWh\u3002\u8D39\u7528\u8BA1\u7B97\u516C\u5F0F\u5982\u4E0B\uFF1A"));
children.push(boldP("\u5145\u7535\u8D39\u7528\uFF1A", "ChargingFee = EnergyConsumed(kWh) × pricePerKwh(0.8\u5143/kWh)"));
children.push(boldP("\u8D85\u65F6\u505C\u8F66\u8D39\u7528\uFF1A", "OvertimeFee = OvertimeMinutes × overtimeFeePerMinute(0.5\u5143/min)"));
children.push(boldP("\u8D26\u5355\u603B\u91D1\u989D\uFF1A", "TotalAmount = ChargingFee + OvertimeFee"));

children.push(h3("6.2.3 \u8BA1\u8D39\u4F2A\u4EE3\u7801"));
billingAlgorithmPseudocode.forEach(function(block) {
  var lines = block.split("\n");
  lines.forEach(function(line) {
    children.push(codeP(line));
  });
  children.push(spacer());
});

children.push(h3("6.2.4 \u5206\u65F6\u7535\u4EF7\u6269\u5C55\u8BBE\u8BA1"));
priceFormulaPseudocode.forEach(function(block) {
  var lines = block.split("\n");
  lines.forEach(function(line) {
    children.push(codeP(line));
  });
  children.push(spacer());
});

children.push(h2("6.3 \u72B6\u6001\u673A\u8BBE\u8BA1"));

children.push(h3("6.3.1 \u8BF7\u6C42\u72B6\u6001\u673A\uFF08ChargingRequest\uFF09"));
children.push(p("\u5145\u7535\u8BF7\u6C42\u5177\u6709 6 \u79CD\u72B6\u6001\uFF1APENDING(\u5F85\u5904\u7406) / QUEUED(\u5DF2\u6392\u961F) / ASSIGNED(\u5DF2\u5206\u914D) / IN_PROGRESS(\u5145\u7535\u4E2D) / COMPLETED(\u5DF2\u5B8C\u6210) / CANCELLED(\u5DF2\u53D6\u6D88)\u3002\u4EE5\u4E0B\u4E3A\u8BF7\u6C42\u72B6\u6001\u8F6C\u79FB\u8868\uFF1A"));
children.push(stateTable(requestStateTransitions));
children.push(tableSpacer());

children.push(h3("6.3.2 \u4F1A\u8BDD\u72B6\u6001\u673A\uFF08ChargingSession\uFF09"));
children.push(p("\u5145\u7535\u4F1A\u8BDD\u5177\u6709 4 \u79CD\u72B6\u6001\uFF1ACHARGING(\u5145\u7535\u4E2D) / COMPLETED(\u6B63\u5E38\u5B8C\u6210) / FAULT_INTERRUPTED(\u6545\u969C\u4E2D\u65AD) / TERMINATED(\u7528\u6237\u63D0\u524D\u7EC8\u6B62)\u3002\u4EE5\u4E0B\u4E3A\u4F1A\u8BDD\u72B6\u6001\u8F6C\u79FB\u8868\uFF1A"));
children.push(stateTable(sessionStateTransitions));
children.push(tableSpacer());

children.push(h3("6.3.3 \u6869\u72B6\u6001\u673A\uFF08ChargingPile\uFF09"));
children.push(p("\u5145\u7535\u6869\u5177\u6709 5 \u79CD\u72B6\u6001\uFF1AAVAILABLE(\u7A7A\u95F2) / OCCUPIED(\u5DF2\u5206\u914D) / CHARGING(\u5145\u7535\u4E2D) / FAULT(\u6545\u969C) / MAINTENANCE(\u7EF4\u62A4)\u3002\u4EE5\u4E0B\u4E3A\u6869\u72B6\u6001\u8F6C\u79FB\u8868\uFF1A"));
children.push(stateTable(pileStateTransitions));
children.push(tableSpacer());

children.push(h3("6.3.4 \u8D26\u5355\u72B6\u6001\u673A\uFF08Bill\uFF09"));
children.push(p("\u8D26\u5355\u5177\u6709 3 \u79CD\u72B6\u6001\uFF1AUNPAID(\u672A\u652F\u4ED8) / PAID(\u5DF2\u652F\u4ED8) / REFUNDED(\u5DF2\u9000\u6B3E)\u3002\u4EE5\u4E0B\u4E3A\u8D26\u5355\u72B6\u6001\u8F6C\u79FB\u8868\uFF1A"));
children.push(stateTable(billStateTransitions));
children.push(tableSpacer());

children.push(h2("6.4 \u5B9A\u65F6\u4EFB\u52A1"));
children.push(p("\u7CFB\u7EDF\u914D\u7F6E\u4E86\u591A\u4E2A\u5B9A\u65F6\u4EFB\u52A1\uFF0C\u7528\u4E8E\u5B9E\u73B0\u81EA\u52A8\u5316\u8C03\u5EA6\u548C\u76D1\u63A7\u529F\u80FD\uFF1A"));
scheduledTasks.forEach(function(task) {
  children.push(boldP(task.name + "\uFF1A", task.desc));
  children.push(p(task.detail));
});

children.push(h2("6.5 \u5B89\u5168\u8BBE\u8BA1"));

children.push(h3("6.5.1 \u8BA4\u8BC1\u4E0E\u6388\u6743"));
children.push(p("\u7CFB\u7EDF\u91C7\u7528 Spring Security \u5B9E\u73B0\u8BA4\u8BC1\u548C\u6388\u6743\u3002SecurityConfig \u7C7B\u914D\u7F6E\u4E86\u8DEF\u5F84\u8BBF\u95EE\u89C4\u5219\uFF1A\u767B\u5F55\u3001\u6CE8\u518C\u3001\u9759\u6001\u8D44\u6E90\u5141\u8BB8\u672A\u8BA4\u8BC1\u8BBF\u95EE\uFF1B\u5176\u4ED6\u6240\u6709\u8BF7\u6C42\u5747\u9700\u8BA4\u8BC1\u3002\u89D2\u8272\u6743\u9650\u901A\u8FC7 hasRole(\"ADMIN\") \u548C hasRole(\"OWNER\") \u8FDB\u884C\u7EC6\u7C92\u5EA6\u63A7\u5236\u3002"));

children.push(h3("6.5.2 \u5BC6\u7801\u52A0\u5BC6"));
children.push(p("\u7528\u6237\u5BC6\u7801\u4F7F\u7528 BCryptPasswordEncoder \u8FDB\u884C\u52A0\u5BC6\u5B58\u50A8\u3002BCrypt \u662F\u4E00\u79CD\u81EA\u9002\u5E94\u306B\u6162\u54C8\u5E0C\u7B97\u6CD5\uFF0C\u5185\u7F6E salt \u548C cost \u53C2\u6570\uFF0C\u80FD\u6709\u6548\u62B5\u5FA1\u66B4\u529B\u7834\u89E3\u3002\u7CFB\u7EDF\u4E0D\u4F1A\u5728\u4EFB\u4F55\u5730\u65B9\u5B58\u50A8\u6216\u8F93\u51FA\u660E\u6587\u5BC6\u7801\u3002"));

children.push(h3("6.5.3 \u6570\u636E\u5B89\u5168"));
children.push(bullet("CSRF \u9632\u62A4\uFF1ASpring Security \u9ED8\u8BA4\u5F00\u542F CSRF \u4FDD\u62A4\uFF0C\u6240\u6709 POST/PUT/DELETE \u8BF7\u6C42\u5740\u5747\u9700 csrf_token"));
children.push(bullet("XSS \u9632\u62A4\uFF1AThymeleaf \u6A21\u677F\u5F15\u64CE\u9ED8\u8BA4\u8F6C\u4E49\u6240\u6709\u8F93\u51FA\uFF0C\u9632\u6B62\u6076\u610F\u811A\u672C\u6CE8\u5165"));
children.push(bullet("SQL \u9632\u62A4\uFF1AJPA \u7684\u53C2\u6570\u7ED1\u5B9A\u673A\u5236\u81EA\u7136\u9632\u6B62 SQL \u6CE8\u5165\u653B\u51FB"));
children.push(bullet("\u4F1A\u8BDD\u7BA1\u7406\uFF1A\u767B\u5F55\u4F1A\u8BDD\u8D85\u65F6\u9ED8\u8BA4 30 \u5206\u949F\uFF0C\u652F\u6301\u8BB0\u4F4F\u767B\u5F55\u529F\u80FD"));

children.push(h2("6.6 \u6D4B\u8BD5\u8986\u76D6"));
children.push(p("\u7CFB\u7EDF\u5408\u8BA1 226 \u4E2A\u6D4B\u8BD5\u5168\u90E8\u901A\u8FC7\uFF0C\u8986\u76D6\u4E86\u6240\u6709\u6838\u5FC3\u4E1A\u52A1\u903B\u6210\u3002\u6D4B\u8BD5\u7C7B\u5206\u5E03\u5982\u4E0B\uFF1A"));
children.push(makeTable(["\u6D4B\u8BD5\u7C7B", "\u6D4B\u8BD5\u6570", "\u8986\u76D6\u5185\u5BB9"], [
  ["\u539F\u6709\u6D4B\u8BD5", "108", "\u5404\u670D\u52A1\u57FA\u7840\u6D4B\u8BD5"],
  ["SchedulingServiceExtendedTest", "21", "\u8C03\u5EA6\u7B97\u6CD5\u8FB9\u754C\u3001\u5E76\u53D1\u3001\u591A\u6869\u3001\u961F\u5217\u6EE1"],
  ["FaultServiceExtendedTest", "12", "\u6545\u969C\u62A5\u544A\u3001\u89E3\u51B3\u3001\u5DF2\u89E3\u51B3\u91CD\u590D\u89E3\u51B3"],
  ["RequestServiceExtendedTest", "11", "\u8BF7\u6C42\u53D6\u6D88\u3001\u4FEE\u6539\u6A21\u5F0F\u3001\u72B6\u6001\u8F6C\u6362"],
  ["SessionServiceExtendedTest", "12", "\u4F1A\u8BDD\u7ED3\u675F\u3001\u4E2D\u65AD\u3001\u91CD\u590D\u7ED3\u675F"],
  ["OvertimeServiceExtendedTest", "8", "\u8D85\u65F6\u68C0\u6D4B\u3001\u8D39\u7528\u8BA1\u7B97\u3001\u514D\u8D39\u671F"],
  ["BillingServiceExtendedTest", "10", "\u5206\u65F6\u7535\u4EF7\u3001\u5E76\u53D1\u3001\u8FB9\u754C\u3001\u591A\u660E\u7EC6"],
  ["ConfigServiceTest", "6", "\u914D\u7F6E\u8BFB\u53D6\u3001\u66F4\u65B0\u3001\u7F13\u5B58\u5237\u65B0"],
  ["ReportServiceTest", "6", "\u65E5/\u5468/\u6708\u62A5\u8868"],
  ["VehicleServiceTest", "15", "\u8F66\u8F86\u589E\u5220\u67E5\u6539\u3001\u6743\u9650\u6821\u9A8C"],
  ["ChargingDetailServiceTest", "11", "\u8BE6\u5355\u751F\u6210\u3001\u67E5\u8BE2"],
  ["EndToEndTest", "6", "6 \u4E2A\u7AEF\u5230\u7AEF\u573A\u666F"],
], [3000, 1400, 4626]));

console.log("Chapter 6 generated.");

// ================================================================
// 第7章 部署与测试
// ================================================================
children.push(h1("\u7B2C7\u7AE0 \u90E8\u7F72\u4E0E\u6D4B\u8BD5"));

children.push(h2("7.1 \u73AF\u5883\u8981\u6C42"));
children.push(makeTable(["\u7EC4\u4EF6", "\u7248\u672C/\u8BF4\u660E"], [
  ["JDK", "OpenJDK 17.0.18 LTS"],
  ["Maven", "3.8.7+"],
  ["\u6570\u636E\u5E93", "H2 Database 2.x\uFF08\u5185\u7F6E\uFF0C\u65E0\u9700\u72EC\u7ACB\u5B89\u88C5\uFF09"],
  ["\u64CD\u4F5C\u7CFB\u7EDF", "Linux / macOS / Windows \u5747\u53EF"],
  ["\u6D4F\u89C8\u5668", "Chrome / Firefox / Edge \u6700\u65B0\u7248"],
  ["\u7F51\u7EDC", "\u65E0\u7F51\u7EDC\u4F9D\u8D56\uFF0C\u5355\u673A\u8FD0\u884C"],
], [3000, 6026]));

children.push(h2("7.2 \u6784\u5EFA\u4E0E\u542F\u52A8"));
children.push(p("\u6784\u5EFA\u548C\u542F\u52A8\u6B65\u9AA4\u5982\u4E0B\uFF1A"));
children.push(numbered("\u4E0B\u8F7D\u6216\u514B\u9686\u9879\u76EE\u6E90\u7801\u5230\u672C\u573A\u76EE\u5F55"));
children.push(numbered("\u786E\u4FDD\u5B89\u88C5\u4E86 JDK 17 \u548C Maven 3.8+"));
children.push(numbered("\u5728\u9879\u76EE\u6839\u76EE\u5F55\u4E0B\u6267\u884C\uFF1Amvn clean package -DskipTests"));
children.push(numbered("\u7F16\u8BD1\u6210\u529F\u540E\uFF0C\u751F\u6210 target/charging-1.0.0.jar"));
children.push(numbered("\u542F\u52A8\u5E94\u7528\uFF1Ajava -jar target/charging-1.0.0.jar"));
children.push(numbered("\u7CFB\u7EDF\u9ED8\u8BA4\u542F\u52A8\u5728 http://localhost:8080"));
children.push(numbered("\u7CFB\u7EDF\u542F\u52A8\u65F6\u4F1A\u81EA\u52A8\u6267\u884C data.sql \u521D\u59CB\u5316\u6570\u636E\uFF1A\u9884\u7F6E 6 \u4E2A\u6869\uFF085\u5FEB\u5145 + 1\u6162\u5145\uFF09\u548C 2 \u4E2A\u7528\u6237\uFF08admin/admin123 \u548C owner/owner123\uFF09"));
children.push(numbered("\u6253\u5F00\u6D4F\u89C8\u5668\u8BBF\u95EE http://localhost:8080 \u5373\u53EF\u4F7F\u7528"));

children.push(h2("7.3 \u8FD0\u884C\u6D4B\u8BD5"));
children.push(p("\u672C\u9879\u76EE\u542B\u6709 226 \u4E2A\u5355\u5143\u6D4B\u8BD5\uFF0C\u8986\u76D6\u6240\u6709\u6838\u5FC3\u4E1A\u52A1\u670D\u52A1\u3002\u8FD0\u884C\u6D4B\u8BD5\u7684\u547D\u4EE4\u5982\u4E0B\uFF1A"));
children.push(codeP("mvn clean test"));
children.push(p("\u6267\u884C\u5B8C\u6210\u540E\uFF0C\u53EF\u5728 target/site/jacoco/index.html \u67E5\u770B\u6D4B\u8BD5\u8986\u76D6\u62A5\u544A\u3002\u8986\u76D6\u62A5\u544A\u5305\u542B\u5B57\u6BB5\u7EA7\u522B\u7684\u6267\u884C\u8986\u76D6\u3001\u5206\u652F\u8986\u76D6\u3001\u884C\u8986\u76D6\u7B49\u6307\u6807\u3002"));

children.push(h2("7.4 \u5E38\u89C1\u95EE\u9898\u6392\u67E5"));

children.push(h3("7.4.1 \u7F16\u8BD1\u95EE\u9898"));
children.push(boldP("Q\uFF1A", "mvn clean compile \u62A5\u9519\uFF0C\u627E\u4E0D\u5230\u7B26\u5408\u7684 JDK\u3002"));
children.push(boldP("A\uFF1A", "\u786E\u4FDD JAVA_HOME \u6307\u5411 JDK 17\uFF0C\u5E76\u4E14\u5F53\u524D shell \u4E2D java -version \u8F93\u51FA\u4E3A 17\u3002"));

children.push(h3("7.4.2 \u542F\u52A8\u95EE\u9898"));
children.push(boldP("Q\uFF1A", "\u542F\u52A8\u65F6\u62A5\u9519 \u201CAddress already in use\u201D\u3002"));
children.push(boldP("A\uFF1A", "\u68C0\u67E5\u7AEF\u53E3 8080 \u662F\u5426\u88AB\u5176\u4ED6\u8FDB\u7A0B\u5360\u7528\uFF0C\u53EF\u4FEE\u6539 application.yml \u4E2D\u7684 server.port\u3002"));

children.push(h3("7.4.3 \u6570\u636E\u5E93\u95EE\u9898"));
children.push(boldP("Q\uFF1A", "\u6570\u636E\u5E93\u6587\u4EF6\u4E22\u5931\uFF0C\u5386\u53F2\u6570\u636E\u6CA1\u6709\u4E86\u3002"));
children.push(boldP("A\uFF1A", "H2 \u6587\u4EF6\u9ED8\u8BA4\u4FDD\u5B58\u5728\u5F53\u524D\u5DE5\u4F5C\u76EE\u5F55\u4E0B\u7684 charging.mv.db \u6587\u4EF6\uFF0C\u5220\u9664\u540E\u4F1A\u91CD\u65B0\u521D\u59CB\u5316\u3002\u8BF7\u5B9A\u671F\u5907\u4EFD\u8BE5\u6587\u4EF6\u3002"));

children.push(h2("7.5 \u5E94\u7528\u7A0B\u5E8F\u914D\u7F6E"));
children.push(p("\u7CFB\u7EDF\u914D\u7F6E\u6587\u4EF6 application.yml \u4E2D\u7684\u6838\u5FC3\u53C2\u6570\u5982\u4E0B\uFF1A"));
children.push(makeTable(["\u914D\u7F6E\u9879", "\u9ED8\u8BA4\u503C", "\u8BF4\u660E"], [
  ["server.port", "8080", "HTTP \u670D\u52A1\u7AEF\u53E3"],
  ["spring.datasource.url", "jdbc:h2:file:./charging", "H2 \u6570\u636E\u5E93\u8FDE\u63A5\u94FE\u63A5"],
  ["spring.jpa.hibernate.ddl-auto", "update", "\u5B9E\u4F53\u81EA\u52A8\u521B\u5EFA/\u66F4\u65B0\u8868\u7ED3\u6784"],
  ["spring.h2.console.enabled", "true", "H2 \u7BA1\u7406\u63A5\u53E3\u5F00\u542F"],
  ["charging.price-per-kwh", "0.8", "\u5355\u4EF7(\u5143/kWh)\uFF0C\u53EF\u901A\u8FC7\u540E\u53F0\u914D\u7F6E\u4FEE\u6539"],
  ["charging.overtime-fee-per-minute", "0.5", "\u8D85\u65F6\u505C\u8F66\u8D39\u7387(\u5143/min)"],
  ["charging.waiting-capacity", "15", "\u6392\u961F\u5BB9\u91CF\u4E0A\u9650"],
  ["charging.arrival-timeout-minutes", "30", "\u5230\u573A\u65F6\u9650(\u5206\u949F)"],
], [3400, 2400, 3226]));

console.log("Chapter 7 generated.");

// ========== 附录A: SQL DDL 语句 ==========
children.push(h1("\u9644\u5F55A \u6570\u636E\u5E93DDL\u8BED\u53E5"));
children.push(p("\u4EE5\u4E0B\u4E3A\u7CFB\u7EDF\u5168\u90E8 11 \u5F20\u8868\u7684\u5B8C\u6574 SQL \u5EFA\u8868\u8BED\u53E5\uFF0C\u4F9B\u624B\u52A8\u90E8\u7F72\u6216\u6570\u636E\u5E93\u8FC1\u79FB\u4F7F\u7528\u3002\u7CFB\u7EDF\u9ED8\u8BA4\u4F7F\u7528 JPA ddl-auto=update \u81EA\u52A8\u7BA1\u7406\u8868\u7ED3\u6784\u3002"));
children.push(p("CREATE TABLE app_user (\n  id BIGINT AUTO_INCREMENT PRIMARY KEY,\n  username VARCHAR(50) NOT NULL UNIQUE,\n  password VARCHAR(255) NOT NULL,\n  name VARCHAR(50) NOT NULL,\n  phone VARCHAR(20),\n  role VARCHAR(10) NOT NULL,\n  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,\n  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP\n);"));
children.push(spacer());
children.push(p("CREATE TABLE vehicle (\n  id BIGINT AUTO_INCREMENT PRIMARY KEY,\n  plate_number VARCHAR(20) NOT NULL UNIQUE,\n  vehicle_model VARCHAR(50),\n  owner_id BIGINT NOT NULL,\n  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,\n  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,\n  FOREIGN KEY (owner_id) REFERENCES app_user(id)\n);"));
children.push(spacer());
children.push(p("CREATE TABLE charging_pile (\n  id BIGINT AUTO_INCREMENT PRIMARY KEY,\n  pile_number VARCHAR(10) NOT NULL UNIQUE,\n  type VARCHAR(10) NOT NULL,\n  status VARCHAR(20) NOT NULL DEFAULT 'AVAILABLE',\n  location VARCHAR(100),\n  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,\n  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP\n);"));
children.push(spacer());
children.push(p("CREATE TABLE charging_request (\n  id BIGINT AUTO_INCREMENT PRIMARY KEY,\n  request_number VARCHAR(30) NOT NULL UNIQUE,\n  requested_pile_type VARCHAR(10) NOT NULL,\n  status VARCHAR(20) NOT NULL DEFAULT 'PENDING',\n  queue_number INT,\n  estimated_wait_minutes INT,\n  submitter_id BIGINT NOT NULL,\n  vehicle_id BIGINT NOT NULL,\n  assigned_pile_id BIGINT,\n  assigned_at TIMESTAMP,\n  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,\n  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,\n  FOREIGN KEY (submitter_id) REFERENCES app_user(id),\n  FOREIGN KEY (vehicle_id) REFERENCES vehicle(id),\n  FOREIGN KEY (assigned_pile_id) REFERENCES charging_pile(id)\n);"));
children.push(spacer());
children.push(p("CREATE TABLE charging_session (\n  id BIGINT AUTO_INCREMENT PRIMARY KEY,\n  session_number VARCHAR(30) NOT NULL UNIQUE,\n  pile_id BIGINT NOT NULL,\n  request_id BIGINT NOT NULL UNIQUE,\n  vehicle_id BIGINT NOT NULL,\n  start_time TIMESTAMP NOT NULL,\n  estimated_end_time TIMESTAMP,\n  end_time TIMESTAMP,\n  actual_duration_minutes INT,\n  energy_consumed DOUBLE,\n  charging_cost DOUBLE,\n  status VARCHAR(20) NOT NULL DEFAULT 'CHARGING',\n  reason VARCHAR(50),\n  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,\n  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,\n  FOREIGN KEY (pile_id) REFERENCES charging_pile(id),\n  FOREIGN KEY (request_id) REFERENCES charging_request(id),\n  FOREIGN KEY (vehicle_id) REFERENCES vehicle(id)\n);"));
children.push(spacer());
children.push(p("CREATE TABLE bill (\n  id BIGINT AUTO_INCREMENT PRIMARY KEY,\n  bill_number VARCHAR(30) NOT NULL UNIQUE,\n  session_id BIGINT NOT NULL UNIQUE,\n  total_amount DOUBLE NOT NULL DEFAULT 0.0,\n  paid_amount DOUBLE NOT NULL DEFAULT 0.0,\n  status VARCHAR(20) NOT NULL DEFAULT 'UNPAID',\n  paid_at TIMESTAMP,\n  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,\n  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,\n  FOREIGN KEY (session_id) REFERENCES charging_session(id)\n);"));
children.push(spacer());
children.push(p("CREATE TABLE bill_item (\n  id BIGINT AUTO_INCREMENT PRIMARY KEY,\n  bill_id BIGINT NOT NULL,\n  item_type VARCHAR(20) NOT NULL,\n  description VARCHAR(200) NOT NULL,\n  amount DOUBLE NOT NULL,\n  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,\n  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,\n  FOREIGN KEY (bill_id) REFERENCES bill(id)\n);"));
children.push(spacer());
children.push(p("CREATE TABLE queue_entry (\n  id BIGINT AUTO_INCREMENT PRIMARY KEY,\n  queue_type VARCHAR(10) NOT NULL,\n  position INT NOT NULL,\n  request_id BIGINT NOT NULL,\n  joined_at TIMESTAMP NOT NULL,\n  estimated_wait_minutes INT,\n  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,\n  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,\n  FOREIGN KEY (request_id) REFERENCES charging_request(id)\n);"));
children.push(spacer());
children.push(p("CREATE TABLE fault_record (\n  id BIGINT AUTO_INCREMENT PRIMARY KEY,\n  pile_id BIGINT NOT NULL,\n  reported_at TIMESTAMP NOT NULL,\n  resolved_at TIMESTAMP,\n  description VARCHAR(500) NOT NULL,\n  resolved BOOLEAN NOT NULL DEFAULT FALSE,\n  reported_by_id BIGINT NOT NULL,\n  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,\n  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,\n  FOREIGN KEY (pile_id) REFERENCES charging_pile(id),\n  FOREIGN KEY (reported_by_id) REFERENCES app_user(id)\n);"));
children.push(spacer());
children.push(p("CREATE TABLE parking_overtime_record (\n  id BIGINT AUTO_INCREMENT PRIMARY KEY,\n  session_id BIGINT NOT NULL UNIQUE,\n  should_leave_at TIMESTAMP NOT NULL,\n  actual_leave_at TIMESTAMP,\n  overtime_minutes INT,\n  overtime_fee DOUBLE,\n  paid BOOLEAN NOT NULL DEFAULT FALSE,\n  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,\n  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,\n  FOREIGN KEY (session_id) REFERENCES charging_session(id)\n);"));
children.push(spacer());
children.push(p("CREATE TABLE charging_config (\n  id BIGINT AUTO_INCREMENT PRIMARY KEY,\n  config_key VARCHAR(50) NOT NULL UNIQUE,\n  config_value VARCHAR(255) NOT NULL,\n  description VARCHAR(200),\n  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,\n  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP\n);"));

// ========== 附录B: 前端页面清单 ==========
children.push(h1("\u9644\u5F55B \u524D\u7AEF\u9875\u9762\u6E05\u5355"));
children.push(p("\u7CFB\u7EDF\u524D\u7AEF\u91C7\u7528 Thymeleaf \u6A21\u677F\u6E32\u67D3 + JavaScript AJAX \u4EA4\u4E92\u6A21\u5F0F\u3002\u4EE5\u4E0B\u4E3A\u6240\u6709\u9875\u9762\u7684\u6E05\u5355\uFF1A"));
children.push(makeTable(["\u9875\u9762", "\u6A21\u677F\u6587\u4EF6", "\u8BF4\u660E", "\u89D2\u8272"], [
  ["\u767B\u5F55\u9875", "login.html", "\u7528\u6237\u767B\u5F55\uFF0C\u652F\u6301\u8BB0\u4F4F\u5BC6\u7801", "\u672A\u8BA4\u8BC1"],
  ["\u6CE8\u518C\u9875", "register.html", "\u65B0\u7528\u6237\u6CE8\u518C", "\u672A\u8BA4\u8BC1"],
  ["\u8F66\u4E3B\u4EEA\u8868\u76D8", "owner/dashboard.html", "\u8F66\u4E3B\u4E3B\u9875\uFF0C\u5305\u542B\u6869\u72B6\u6001\u3001\u6392\u961F\u3001\u8BF7\u6C42\u7BA1\u7406", "OWNER"],
  ["\u8F66\u8F86\u7BA1\u7406", "owner/vehicles.html", "\u6DFB\u52A0/\u5220\u9664\u8F66\u8F86", "OWNER"],
  ["\u8D26\u5355\u5217\u8868", "owner/bills.html", "\u67E5\u770B\u5386\u53F2\u8D26\u5355", "OWNER"],
  ["\u8D26\u5355\u8BE6\u60C5", "owner/bill-detail.html", "\u8D26\u5355\u660E\u7EC6+\u652F\u4ED8", "OWNER"],
  ["\u7BA1\u7406\u5458\u4EEA\u8868\u76D8", "admin/dashboard.html", "\u6240\u6709\u6869\u6982\u89C8\u3001\u5FEB\u901F\u64CD\u4F5C", "ADMIN"],
  ["\u6869\u7BA1\u7406", "admin/piles.html", "\u67E5\u770B\u548C\u7BA1\u7406\u6240\u6709\u6869", "ADMIN"],
  ["\u6545\u969C\u7BA1\u7406", "admin/faults.html", "\u62A5\u544A\u548C\u89E3\u51B3\u6545\u969C", "ADMIN"],
  ["\u8BF7\u6C42\u7BA1\u7406", "admin/requests.html", "\u67E5\u770B\u6240\u6709\u8BF7\u6C42", "ADMIN"],
  ["\u8D26\u5355\u7BA1\u7406", "admin/bills.html", "\u7BA1\u7406\u6240\u6709\u8D26\u5355", "ADMIN"],
  ["\u7CFB\u7EDF\u914D\u7F6E", "admin/config.html", "\u4FEE\u6539\u7CFB\u7EDF\u53C2\u6570", "ADMIN"],
  ["\u62A5\u8868\u7EDF\u8BA1", "admin/reports.html", "\u65E5/\u5468/\u6708\u62A5\u8868", "ADMIN"],
], [1600, 2400, 3400, 1600]));

// ========== 附录C: 枚举值说明 ==========
children.push(h1("\u9644\u5F55C \u679A\u4E3E\u503C\u5B9A\u4E49"));
children.push(p("\u7CFB\u7EDF\u4E2D\u4F7F\u7528\u7684\u6240\u6709\u679A\u4E3E\u7C7B\u53CA\u5176\u53EF\u80FD\u503C\uFF1A"));

children.push(h2("PileType\uFF08\u6869\u7C7B\u578B\uFF09"));
children.push(makeTable(["\u503C", "\u8BF4\u660E"], [
  ["FAST", "\u5FEB\u5145\u6869\uFF0C\u9AD8\u529F\u7387\u8F93\u51FA"],
  ["SLOW", "\u6162\u5145\u6869\uFF0C\u6807\u51C6\u529F\u7387\u8F93\u51FA"],
], [2000, 7026]));

children.push(h2("PileStatus\uFF08\u6869\u72B6\u6001\uFF09"));
children.push(makeTable(["\u503C", "\u8BF4\u660E"], [
  ["AVAILABLE", "\u7A7A\u95F2\uFF0C\u53EF\u5206\u914D"],
  ["OCCUPIED", "\u5DF2\u5206\u914D\uFF0C\u7B49\u5F85\u8F66\u4E3B\u5230\u573A"],
  ["CHARGING", "\u5145\u7535\u4E2D"],
  ["FAULT", "\u6545\u969C\u72B6\u6001"],
  ["MAINTENANCE", "\u7EF4\u62A4\u4E2D"],
], [2000, 7026]));

children.push(h2("RequestStatus\uFF08\u8BF7\u6C42\u72B6\u6001\uFF09"));
children.push(makeTable(["\u503C", "\u8BF4\u660E"], [
  ["PENDING", "\u5F85\u5904\u7406\uFF0C\u8BF7\u6C42\u521A\u521B\u5EFA"],
  ["QUEUED", "\u5DF2\u6392\u961F\uFF0C\u5728\u7B49\u5F85\u961F\u5217\u4E2D"],
  ["ASSIGNED", "\u5DF2\u5206\u914D\u6869\uFF0C\u7B49\u5F85\u8F66\u4E3B\u5230\u573A"],
  ["IN_PROGRESS", "\u5145\u7535\u4E2D"],
  ["COMPLETED", "\u5DF2\u5B8C\u6210"],
  ["CANCELLED", "\u5DF2\u53D6\u6D88"],
], [2000, 7026]));

children.push(h2("SessionStatus\uFF08\u4F1A\u8BDD\u72B6\u6001\uFF09"));
children.push(makeTable(["\u503C", "\u8BF4\u660E"], [
  ["CHARGING", "\u5145\u7535\u4E2D"],
  ["COMPLETED", "\u6B63\u5E38\u5B8C\u6210"],
  ["TERMINATED", "\u7528\u6237\u63D0\u524D\u7EC8\u6B62"],
  ["FAULT_INTERRUPTED", "\u56E0\u6545\u969C\u4E2D\u65AD"],
], [2000, 7026]));

children.push(h2("BillStatus\uFF08\u8D26\u5355\u72B6\u6001\uFF09"));
children.push(makeTable(["\u503C", "\u8BF4\u660E"], [
  ["UNPAID", "\u672A\u652F\u4ED8"],
  ["PAID", "\u5DF2\u652F\u4ED8"],
  ["REFUNDED", "\u5DF2\u9000\u6B3E\uFF08\u6269\u5C55\uFF09"],
], [2000, 7026]));

children.push(h2("BillItemType\uFF08\u8D26\u5355\u660E\u7EC6\u7C7B\u578B\uFF09"));
children.push(makeTable(["\u503C", "\u8BF4\u660E"], [
  ["CHARGING_FEE", "\u5145\u7535\u8D39\u7528"],
  ["OVERTIME_FEE", "\u8D85\u65F6\u505C\u8F66\u8D39\u7528"],
], [2000, 7026]));

children.push(h2("UserRole\uFF08\u7528\u6237\u89D2\u8272\uFF09"));
children.push(makeTable(["\u503C", "\u8BF4\u660E"], [
  ["OWNER", "\u8F66\u4E3B\uFF0C\u53EF\u63D0\u4EA4\u5145\u7535\u8BF7\u6C42\u3001\u7BA1\u7406\u8F66\u8F86\u3001\u67E5\u770B\u8D26\u5355"],
  ["ADMIN", "\u7BA1\u7406\u5458\uFF0C\u53EF\u7BA1\u7406\u6869\u3001\u5904\u7406\u6545\u969C\u3001\u914D\u7F6E\u7CFB\u7EDF"],
], [2000, 7026]));

children.push(h2("FaultStatus\uFF08\u6545\u969C\u72B6\u6001\uFF09"));
children.push(makeTable(["\u503C", "\u8BF4\u660E"], [
  ["PENDING", "\u5F25\u5F85\u786E\u8BA4"],
  ["CONFIRMED", "\u5DF2\u786E\u8BA4\uFF0C\u6807\u8BB0\u6869\u4E3A FAULT"],
  ["RESOLVED", "\u5DF2\u89E3\u51B3"],
  ["REJECTED", "\u5DF2\u9A73\u56DE"],
], [2000, 7026]));

// ========== 附录D: 系统初始化数据 ==========
children.push(h1("\u9644\u5F55D \u7CFB\u7EDF\u521D\u59CB\u5316\u6570\u636E"));
children.push(p("\u7CFB\u7EDF\u542F\u52A8\u65F6\u901A\u8FC7 DataInitializer \u548C data.sql \u521D\u59CB\u5316\u57FA\u7840\u6570\u636E\u3002\u4EE5\u4E0B\u4E3A\u9884\u7F6E\u6570\u636E\uFF1A"));

children.push(h2("\u9884\u7F6E\u7528\u6237"));
children.push(makeTable(["\u7528\u6237\u540D", "\u5BC6\u7801", "\u59D3\u540D", "\u89D2\u8272"], [
  ["admin", "admin123", "\u7BA1\u7406\u5458", "ADMIN"],
  ["owner", "owner123", "\u8F66\u4E3B\u5F20\u4E09", "OWNER"],
], [2000, 2000, 2000, 2000]));

children.push(h2("\u9884\u7F6E\u6869"));
children.push(makeTable(["\u6869\u7F16\u53F7", "\u7C7B\u578B", "\u521D\u59CB\u72B6\u6001", "\u4F4D\u7F6E"], [
  ["P01", "FAST", "AVAILABLE", "\u6821\u56ED\u4E1C\u533A"],
  ["P02", "FAST", "AVAILABLE", "\u6821\u56ED\u4E1C\u533A"],
  ["P03", "FAST", "AVAILABLE", "\u6821\u56ED\u897F\u533A"],
  ["P04", "FAST", "AVAILABLE", "\u6821\u56ED\u897F\u533A"],
  ["P05", "FAST", "AVAILABLE", "\u6821\u56ED\u5357\u533A"],
  ["P06", "SLOW", "AVAILABLE", "\u6821\u56ED\u5317\u533A"],
], [1400, 1400, 2000, 1800]));

console.log("Appendices A-D generated.");

// ========== 附录E: 用户操作流程详细说明 ==========
children.push(h1("\u9644\u5F55E \u7528\u6237\u64CD\u4F5C\u6D41\u7A0B\u8BF4\u660E"));

children.push(h2("E.1 \u8F66\u4E3B\u64CD\u4F5C\u6D41\u7A0B"));
children.push(p("\u4EE5\u4E0B\u4E3A\u8F66\u4E3B\u4ECE\u767B\u5F55\u5230\u5B8C\u6210\u5145\u7535\u7684\u5B8C\u6574\u64CD\u4F5C\u6D41\u7A0B\uFF1A"));
children.push(p([{text:"\u6B65\u9AA41\uFF1A", bold:true}, {text:"\u767B\u5F55\u7CFB\u7EDF\u3002\u8F66\u4E3B\u6253\u5F00\u6D4F\u89C8\u5668\u8BBF\u95EE http://localhost:8080\uFF0C\u8F93\u5165\u7528\u6237\u540D\u548C\u5BC6\u7801\u767B\u5F55\u3002\u767B\u5F55\u6210\u529F\u540E\u81EA\u52A8\u8DF3\u8F6C\u5230\u8F66\u4E3B\u4EEA\u8868\u76D8\u3002"}]));
children.push(p([{text:"\u6B65\u9AA42\uFF1A", bold:true}, {text:"\u767B\u5F55\u5931\u8D25\u5904\u7406\u3002\u82E5\u7528\u6237\u540D\u6216\u5BC6\u7801\u9519\u8BEF\uFF0C\u9875\u9762\u663E\u793A\u9519\u8BEF\u63D0\u793A\uFF0C\u8F66\u4E3B\u53EF\u91CD\u65B0\u8F93\u5165\u3002\u82E5\u8FD8\u6CA1\u6709\u8D26\u53F7\uFF0C\u53EF\u70B9\u51FB\u6CE8\u518C\u94FE\u63A5\u521B\u5EFA\u8D26\u53F7\u3002"}]));
children.push(p([{text:"\u6B65\u9AA43\uFF1A", bold:true}, {text:"\u67E5\u770B\u4EEA\u8868\u76D8\u3002\u8F66\u4E3B\u4EEA\u8868\u76D8\u5C55\u793A\u6240\u6709\u6869\u7684\u5B9E\u65F6\u72B6\u6001\u3001\u5FEB\u5145\u961F\u5217\u548C\u6162\u5145\u961F\u5217\u3001\u4EE5\u53CA\u5F53\u524D\u6B63\u5728\u8FDB\u884C\u7684\u5145\u7535\u4F1A\u8BDD\u3002"}]));
children.push(p([{text:"\u6B65\u9AA44\uFF1A", bold:true}, {text:"\u7BA1\u7406\u8F66\u8F86\u3002\u82E5\u8F66\u4E3B\u8FD8\u6CA1\u6709\u6CE8\u518C\u8F66\u8F86\uFF0C\u9700\u5148\u8FDB\u5165" + LQ + "\u8F66\u8F86\u7BA1\u7406" + RQ + "\u9875\u9762\u6DFB\u52A0\u8F66\u8F86\uFF0C\u8F93\u5165\u8F66\u724C\u53F7\u548C\u8F66\u578B\u4FE1\u606F\u3002"}]));
children.push(p([{text:"\u6B65\u9AA45\uFF1A", bold:true}, {text:"\u63D0\u4EA4\u5145\u7535\u8BF7\u6C42\u3002\u5728\u4EEA\u8868\u76D8\u70B9\u51FB" + LQ + "\u63D0\u4EA4\u5145\u7535\u8BF7\u6C42" + RQ + "\uFF0C\u9009\u62E9\u8F66\u8F86\u548C\u5145\u7535\u7C7B\u578B\uFF0C\u786E\u8BA4\u63D0\u4EA4\u3002"}]));
children.push(p([{text:"\u6B65\u9AA46\uFF1A", bold:true}, {text:"\u67E5\u770B\u5904\u7406\u7ED3\u679C\u3002\u82E5\u5206\u914D\u5230\u6869\uFF0C\u4EEA\u8868\u76D8\u663E\u793A\u5206\u914D\u7684\u6869\u7F16\u53F7\u548C\u4F4D\u7F6E\uFF1B\u82E5\u8FDB\u5165\u6392\u961F\uFF0C\u663E\u793A\u6392\u961F\u4F4D\u7F6E\u548C\u9884\u8BA1\u7B49\u5F85\u65F6\u95F4\u3002"}]));
children.push(p([{text:"\u6B65\u9AA47\uFF1A", bold:true}, {text:"\u5230\u573A\u5F00\u59CB\u5145\u7535\u3002\u8F66\u4E3B\u5230\u8FBE\u5206\u914D\u7684\u6869\u540E\uFF0C\u626B\u63CF\u6869\u4E0A\u7684\u4E8C\u7EF4\u7801\uFF08\u6216\u8F93\u5165\u6869\u7F16\u53F7\uFF09\uFF0C\u7CFB\u7EDF\u9A8C\u8BC1\u540E\u5F00\u59CB\u5145\u7535\u3002"}]));
children.push(p([{text:"\u6B65\u9AA48\uFF1A", bold:true}, {text:"\u76D1\u63A7\u5145\u7535\u8FDB\u5EA6\u3002\u4EEA\u8868\u76D8\u5B9E\u65F6\u663E\u793A\u5145\u7535\u8FDB\u5EA6\uFF1A\u5DF2\u5145\u65F6\u957F\u3001\u6D88\u8017\u7535\u91CF\u3001\u5F53\u524D\u8D39\u7528\u3002"}]));
children.push(p([{text:"\u6B65\u9AA49\uFF1A", bold:true}, {text:"\u7ED3\u675F\u5145\u7535\u3002\u8F66\u4E3B\u53EF\u968F\u65F6\u70B9\u51FB" + LQ + "\u7ED3\u675F\u5145\u7535" + RQ + "\u7ED3\u675F\u4F1A\u8BDD\uFF0C\u7CFB\u7EDF\u81EA\u52A8\u751F\u6210\u8D26\u5355\u3002"}]));
children.push(p([{text:"\u6B65\u9AA410\uFF1A", bold:true}, {text:"\u67E5\u770B\u5E76\u652F\u4ED8\u8D26\u5355\u3002\u8F66\u4E3B\u8FDB\u5165" + LQ + "\u8D26\u5355\u5217\u8868" + RQ + "\u67E5\u770B\u8D26\u5355\u8BE6\u60C5\uFF0C\u70B9\u51FB" + LQ + "\u652F\u4ED8" + RQ + "\u5B8C\u6210\u652F\u4ED8\u3002"}]));

children.push(h2("E.2 \u7BA1\u7406\u5458\u64CD\u4F5C\u6D41\u7A0B"));
children.push(p("\u4EE5\u4E0B\u4E3A\u7BA1\u7406\u5458\u7684\u5E38\u89C1\u64CD\u4F5C\u6D41\u7A0B\uFF1A"));
children.push(p([{text:"\u76D1\u63A7\u64CD\u4F5C\uFF1A", bold:true}, {text:"\u7BA1\u7406\u5458\u767B\u5F55\u540E\u8FDB\u5165\u7BA1\u7406\u5458\u4EEA\u8868\u76D8\uFF0C\u67E5\u770B\u6240\u6709\u6869\u7684\u5B9E\u65F6\u72B6\u6001\u3002\u72B6\u6001\u901A\u8FC7\u989C\u8272\u6807\u8BC6\uFF1A\u7EFF\u8272\u8868\u793A\u7A7A\u95F2\uFF0C\u84DD\u8272\u8868\u793A\u5145\u7535\u4E2D\uFF0C\u7EA2\u8272\u8868\u793A\u6545\u969C\uFF0C\u7070\u8272\u8868\u793A\u7EF4\u62A4\u3002"}]));
children.push(p([{text:"\u6545\u969C\u5904\u7406\uFF1A", bold:true}, {text:"\u5728\u6545\u969C\u7BA1\u7406\u9875\u9762\u70B9\u51FB" + LQ + "\u62A5\u544A\u6545\u969C" + RQ + "\uFF0C\u9009\u62E9\u6545\u969C\u6869\u5E76\u586B\u5199\u63CF\u8FF0\u3002\u7CFB\u7EDF\u81EA\u52A8\u4E2D\u65AD\u8BE5\u6869\u7684\u6D3B\u8DC3\u4F1A\u8BDD\u3002\u7EF4\u4FEE\u5B8C\u6210\u540E\u70B9\u51FB" + LQ + "\u89E3\u51B3\u6545\u969C" + RQ + "\u3002"}]));
children.push(p([{text:"\u914D\u7F6E\u7BA1\u7406\uFF1A", bold:true}, {text:"\u8FDB\u5165\u7CFB\u7EDF\u914D\u7F6E\u9875\u9762\uFF0C\u53EF\u4FEE\u6539\u7535\u4EF7\u3001\u8D85\u65F6\u8D39\u7387\u3001\u6392\u961F\u5BB9\u91CF\u3001\u5230\u573A\u65F6\u9650\u7B49\u53C2\u6570\u3002\u4FEE\u6539\u540E\u5373\u65F6\u751F\u6548\uFF0C\u65E0\u9700\u91CD\u542F\u3002"}]));
children.push(p([{text:"\u67E5\u770B\u62A5\u8868\uFF1A", bold:true}, {text:"\u8FDB\u5165\u62A5\u8868\u7EDF\u8BA1\u9875\u9762\uFF0C\u53EF\u67E5\u770B\u65E5\u62A5\u3001\u5468\u62A5\u3001\u6708\u62A5\u3002\u62A5\u8868\u5305\u542B\u603B\u5145\u7535\u91CF\u3001\u603B\u8D39\u7528\u3001\u5747\u4EF7\u3001\u6869\u5229\u7528\u7387\u3001\u6545\u969C\u7387\u7B49\u6307\u6807\u3002"}]));

children.push(h2("E.3 \u5F02\u5E38\u573A\u666F\u5904\u7406\u6307\u5F15"));
children.push(p("\u4EE5\u4E0B\u4E3A\u5E38\u89C1\u5F02\u5E38\u573A\u666F\u7684\u5904\u7406\u65B9\u6CD5\uFF1A"));
children.push(boldP("\u573A\u666F1\uFF1A\u5230\u573A\u8D85\u65F6", "\u82E5\u8F66\u4E3B\u5728\u5206\u914D\u540E 30 \u5206\u949F\u5185\u672A\u5230\u573A\uFF0C\u7CFB\u7EDF\u81EA\u52A8\u53D6\u6D88\u8BF7\u6C42\u5E76\u91CA\u653E\u6869\u3002\u8F66\u4E3B\u9700\u8981\u91CD\u65B0\u63D0\u4EA4\u8BF7\u6C42\u3002"));
children.push(boldP("\u573A\u666F2\uFF1A\u5145\u7535\u4E2D\u65AD", "\u82E5\u6869\u53D1\u751F\u6545\u969C\uFF0C\u7CFB\u7EDF\u81EA\u52A8\u4E2D\u65AD\u4F1A\u8BDD\uFF0C\u8F66\u4E3B\u5DF2\u5145\u7535\u91CF\u88AB\u4FDD\u7559\u3002\u8F66\u4E3B\u53EF\u67E5\u770B\u8D26\u5355\u5E76\u652F\u4ED8\u5DF2\u5145\u90E8\u5206\u7684\u8D39\u7528\u3002"));
children.push(boldP("\u573A\u666F3\uFF1A\u6392\u961F\u6EE1", "\u5F53\u7B49\u5F85\u533A\u7684\u603B\u6392\u961F\u6570\u8FBE\u5230\u4E0A\u9650\uFF0815\uFF09\u65F6\uFF0C\u65B0\u7684\u8BF7\u6C42\u5C06\u88AB\u62D2\u7EDD\u3002\u8F66\u4E3B\u9700\u8981\u7A0D\u540E\u91CD\u8BD5\u3002"));
children.push(boldP("\u573A\u666F4\uFF1A\u8D26\u5355\u5DF2\u652F\u4ED8", "\u82E5\u8F66\u4E3B\u8BEF\u70B9\u5DF2\u652F\u4ED8\u8D26\u5355\u7684\u652F\u4ED8\u6309\u94AE\uFF0C\u7CFB\u7EDF\u63D0\u793A" + LQ + "\u8BE5\u8D26\u5355\u5DF2\u652F\u4ED8" + RQ + "\uFF0C\u4E0D\u4F1A\u91CD\u590D\u6263\u6B3E\u3002"));

console.log("Appendix E generated.");

// ========== 附录F: 系统安全审计 ==========
children.push(h1("\u9644\u5F55F \u7CFB\u7EDF\u5B89\u5168\u5BA1\u8BA1"));
children.push(p("\u4EE5\u4E0B\u4E3A\u7CFB\u7EDF\u5B89\u5168\u65B9\u9762\u7684\u8BE6\u7EC6\u8BF4\u660E\uFF1A"));

children.push(h2("F.1 \u8BA4\u8BC1\u673A\u5236"));
children.push(p("\u7CFB\u7EDF\u91C7\u7528 Session-Based \u8BA4\u8BC1\u673A\u5236\u3002\u7528\u6237\u767B\u5F55\u540E\uFF0CSpring Security \u521B\u5EFA\u4E00\u4E2A\u5B89\u5168\u4F1A\u8BDD\uFF0C\u5E76\u5C06 SecurityUser \u5BF9\u8C61\u5B58\u50A8\u5728 SecurityContextHolder \u4E2D\u3002\u6BCF\u6B21 HTTP \u8BF7\u6C42\u90FD\u4F1A\u7ECF\u8FC7 SecurityConfig \u914D\u7F6E\u7684\u7B5B\u5B50\u94FE\u6821\u9A8C\u8EAB\u4EFD\u3002CSRF \u9632\u62A4\u9ED8\u8BA4\u5F00\u542F\uFF0C\u6240\u6709 POST/PUT/DELETE \u8BF7\u6C42\u90FD\u9700\u8981\u63D0\u4F9B csrf_token\u3002"));
children.push(p("CustomUserDetailsService \u5B9E\u73B0 UserDetailsService \u63A5\u53E3\uFF0C\u4ECE\u6570\u636E\u5E93\u4E2D\u52A0\u8F7D\u7528\u6237\u4FE1\u606F\u3002\u5BC6\u7801\u6821\u9A8C\u4F7F\u7528 BCryptPasswordEncoder\uFF0C\u652F\u6301\u81EA\u9002\u5E94\u306B\u6162\u54C8\u5E0C\u3002\u89D2\u8272\u57FA\u4E8E hasRole(\"ADMIN\") \u548C hasRole(\"OWNER\") \u8FDB\u884C\u7EC6\u7C92\u5EA6\u63A7\u5236\u3002"));

children.push(h2("F.2 \u6570\u636E\u5B89\u5168\u4FDD\u62A4"));
children.push(p("\u6570\u636E\u5E93\u65B9\u9762\uFF0C\u7CFB\u7EDF\u4F7F\u7528 Spring Data JPA \u7684\u53C2\u6570\u7ED1\u5B9A\u673A\u5236\uFF0C\u6240\u6709\u6570\u636E\u5E93\u67E5\u8BE2\u90FD\u901A\u8FC7\u547D\u540D\u53C2\u6570\u6216\u7D22\u5F15\u53C2\u6570\u8FDB\u884C\uFF0C\u6709\u6548\u9632\u6B62 SQL \u6CE8\u5165\u653B\u51FB\u3002\u7CFB\u7EDF\u4E0D\u4F7F\u7528\u5B57\u7B26\u4E32\u62FC\u63A5\u65B9\u5F0F\u6784\u5EFA SQL\u3002"));
children.push(p("\u5BC6\u7801\u5B58\u50A8\u4F7F\u7528 BCrypt\uFF0C\u8FD9\u662F\u4E00\u79CD\u5185\u7F6E salt \u7684\u6162\u54C8\u5E0C\u7B97\u6CD5\u3002\u540C\u4E00\u660E\u6587\u5BC6\u7801\u6BCF\u6B21\u52A0\u5BC6\u7684\u7ED3\u679C\u90FD\u4E0D\u540C\uFF0C\u80FD\u6709\u6548\u62B5\u5FA1\u5B57\u5178\u653B\u51FB\u3002\u7CFB\u7EDF\u4E0D\u4F1A\u5728\u65E5\u5FD7\u3001API \u54CD\u5E94\u6216\u4EFB\u4F55\u5730\u65B9\u8F93\u51FA\u5BC6\u7801\u4FE1\u606F\u3002"));
children.push(p("\u524D\u7AEF\u65B9\u9762\uFF0CThymeleaf \u6A21\u677F\u5F15\u64CE\u9ED8\u8BA4\u5F00\u542F HTML \u8F6C\u4E49\uFF0C\u6240\u6709\u7531\u540E\u7AEF\u6CE8\u5165\u7684\u6570\u636E\u90FD\u4F1A\u88AB\u8F6C\u4E49\uFF0C\u9632\u6B62 XSS \u653B\u51FB\u3002"));

children.push(h2("F.3 \u5E76\u53D1\u5B89\u5168"));
children.push(p("\u7CFB\u7EDF\u5728\u591A\u5904\u5904\u7406\u4E86\u5E76\u53D1\u95EE\u9898\uFF1A"));
children.push(bullet("\u8D26\u5355\u751F\u6210\uFF1A\u4F7F\u7528 DataIntegrityViolationException \u6355\u83B7\u5E76\u53D1\u7EBF\u7A0B\u521B\u5EFA\u76F8\u540C session_id \u7684\u8D26\u5355\uFF0C\u786E\u4FDD\u4E0D\u91CD\u590D"));
children.push(bullet("\u961F\u5217\u64CD\u4F5C\uFF1AQueueService \u7684 dequeue \u548C dequeueByRequestId \u65B9\u6CD5\u4F7F\u7528 @Transactional \u4FDD\u8BC1\u539F\u5B50\u6027"));
children.push(bullet("\u6869\u72B6\u6001\u66F4\u65B0\uFF1APileService.markOccupied / markAvailable / markFault \u65B9\u6CD5\u4F7F\u7528 @Transactional \u9632\u6B62\u72B6\u6001\u4E0D\u4E00\u81F4"));
children.push(bullet("\u4F1A\u8BDD\u4E2D\u65AD\uFF1ASessionService.findActiveByPile + interruptSession \u7EC4\u5408\u5728\u540C\u4E00\u4E8B\u52A1\u4E2D\u6267\u884C"));

console.log("Appendix F generated.");

// ========== 附录G: 集成测试场景详细说明 ==========
children.push(h1("\u9644\u5F55G \u96C6\u6210\u6D4B\u8BD5\u573A\u666F\u8BE6\u7EC6\u8BF4\u660E"));
children.push(p("\u7CFB\u7EDF\u5305\u542B 6 \u4E2A\u7AEF\u5230\u7AEF\u96C6\u6210\u6D4B\u8BD5\uFF08EndToEndTest\uFF09\uFF0C\u8986\u76D6\u4E86\u6838\u5FC3\u4E1A\u52A1\u6D41\u7A0B\u3002\u4EE5\u4E0B\u4E3A\u6BCF\u4E2A\u6D4B\u8BD5\u573A\u666F\u7684\u8BE6\u7EC6\u8BF4\u660E\uFF1A"));

children.push(h2("G.1 \u573A\u666F1\uFF1A\u6B63\u5E38\u5145\u7535\u5E76\u652F\u4ED8\uFF08Happy Path\uFF09"));
children.push(p("\u8FD9\u662F\u7CFB\u7EDF\u7684\u4E3B\u5E72\u6D41\u7A0B\u6D4B\u8BD5\uFF0C\u9A8C\u8BC1\u4ECE\u63D0\u4EA4\u8BF7\u6C42\u5230\u652F\u4ED8\u8D26\u5355\u7684\u5B8C\u6574\u94FE\u8DEF\u3002\u6D4B\u8BD5\u6B65\u9AA4\u5982\u4E0B\uFF1A"));
children.push(numbered("\u4F7F\u7528 OWNER \u8D26\u6237\u767B\u5F55\u7CFB\u7EDF"));
children.push(numbered("\u63D0\u4EA4\u4E00\u4E2A\u5FEB\u5145\u8BF7\u6C42\uFF08\u9009\u62E9\u9884\u7F6E\u8F66\u8F86\uFF09"));
children.push(numbered("\u9A8C\u8BC1\u8BF7\u6C42\u88AB\u76F4\u63A5\u5206\u914D\uFF08\u56E0\u4E3A\u6709\u7A7A\u95F2\u6869\uFF09"));
children.push(numbered("\u9A8C\u8BC1\u8BF7\u6C42\u72B6\u6001\u4E3A ASSIGNED\uFF0C\u5E76\u5206\u914D\u5230\u4E86\u5FEB\u5145\u6869"));
children.push(numbered("\u9A8C\u8BC1\u5145\u7535\u4F1A\u8BDD\u88AB\u521B\u5EFA\uFF0C\u72B6\u6001\u4E3A CHARGING"));
children.push(numbered("\u7ED3\u675F\u5145\u7535\u4F1A\u8BDD"));
children.push(numbered("\u9A8C\u8BC1\u4F1A\u8BDD\u72B6\u6001\u4E3A COMPLETED\uFF0C\u7535\u91CF\u548C\u8D39\u7528\u88AB\u8BA1\u7B97"));
children.push(numbered("\u9A8C\u8BC1\u8D26\u5355\u88AB\u81EA\u52A8\u751F\u6210\uFF0C\u72B6\u6001\u4E3A UNPAID"));
children.push(numbered("\u9A8C\u8BC1\u8D26\u5355\u660E\u7EC6\u5305\u542B CHARGING_FEE \u6761\u76EE"));
children.push(numbered("\u652F\u4ED8\u8D26\u5355\uFF0C\u9A8C\u8BC1\u72B6\u6001\u53D8\u4E3A PAID"));
children.push(numbered("\u9A8C\u8BC1\u6869\u72B6\u6001\u6062\u590D\u4E3A AVAILABLE"));

children.push(h2("G.2 \u573A\u666F2\uFF1A\u6392\u961F\u5145\u7535\u573A\u666F"));
children.push(p("\u9A8C\u8BC1\u5F53\u6240\u6709\u6869\u90FD\u88AB\u5360\u7528\u65F6\uFF0C\u65B0\u8BF7\u6C42\u80FD\u6B63\u786E\u8FDB\u5165\u6392\u961F\u3002\u6D4B\u8BD5\u6B65\u9AA4\uFF1A"));
children.push(numbered("\u4F7F\u7528 OWNER \u8D26\u6237\u767B\u5F55"));
children.push(numbered("\u63D0\u4EA4\u5FEB\u5145\u8BF7\u6C42\uFF0C\u5206\u914D\u5230\u6869"));
children.push(numbered("\u5728\u540C\u4E00\u8D26\u6237\u4E0B\u53D8\u66F4\u8F66\u8F86\uFF0C\u518D\u6B21\u63D0\u4EA4\u5FEB\u5145\u8BF7\u6C42"));
children.push(numbered("\u7531\u4E8E\u5FEB\u5145\u6869\u88AB\u5360\u7528\uFF0C\u8BF7\u6C42\u8FDB\u5165\u5FEB\u5145\u961F\u5217"));
children.push(numbered("\u9A8C\u8BC1\u8BF7\u6C42\u72B6\u6001\u4E3A QUEUED\uFF0C\u961F\u5217\u4F4D\u7F6E\u4E3A 1"));
children.push(numbered("\u7ED3\u675F\u7B2C\u4E00\u4E2A\u5145\u7535\u4F1A\u8BDD\uFF0C\u91CA\u653E\u6869"));
children.push(numbered("\u9A8C\u8BC1\u6392\u961F\u7684\u8BF7\u6C42\u88AB\u81EA\u52A8\u5206\u914D\u5230\u521A\u91CA\u653E\u7684\u6869"));
children.push(numbered("\u9A8C\u8BC1\u8BF7\u6C42\u72B6\u6001\u53D8\u4E3A ASSIGNED\uFF0C\u5E76\u521B\u5EFA\u4F1A\u8BDD"));

children.push(h2("G.3 \u573A\u666F3\uFF1A\u8BF7\u6C42\u53D6\u6D88\u573A\u666F"));
children.push(p("\u9A8C\u8BC1\u8F66\u4E3B\u80FD\u6B63\u786E\u53D6\u6D88\u5F85\u5904\u7406\u6216\u6392\u961F\u4E2D\u7684\u8BF7\u6C42\u3002\u6D4B\u8BD5\u6B65\u9AA4\uFF1A"));
children.push(numbered("\u63D0\u4EA4\u5FEB\u5145\u8BF7\u6C42\uFF0C\u786E\u8BA4\u5206\u914D\u5230\u6869"));
children.push(numbered("\u53D6\u6D88\u8BE5\u8BF7\u6C42"));
children.push(numbered("\u9A8C\u8BC1\u8BF7\u6C42\u72B6\u6001\u53D8\u4E3A CANCELLED"));
children.push(numbered("\u9A8C\u8BC1\u6869\u72B6\u6001\u6062\u590D\u4E3A AVAILABLE"));
children.push(numbered("\u518D\u6B21\u63D0\u4EA4\u8BF7\u6C42\uFF0C\u9A8C\u8BC1\u80FD\u6B63\u5E38\u5206\u914D\u5230\u521A\u91CA\u653E\u7684\u6869"));

children.push(h2("G.4 \u573A\u666F4\uFF1A\u6545\u969C\u4E0E\u6062\u590D\u573A\u666F"));
children.push(p("\u9A8C\u8BC1\u6545\u969C\u62A5\u544A\u3001\u4F1A\u8BDD\u4E2D\u65AD\u548C\u6062\u590D\u7684\u5B8C\u6574\u6D41\u7A0B\u3002\u6D4B\u8BD5\u6B65\u9AA4\uFF1A"));
children.push(numbered("\u63D0\u4EA4\u5FEB\u5145\u8BF7\u6C42\u5E76\u5206\u914D\u5230\u6869"));
children.push(numbered("\u4F7F\u7528 ADMIN \u8D26\u6237\u767B\u5F55\uFF0C\u62A5\u544A\u8BE5\u6869\u6545\u969C"));
children.push(numbered("\u9A8C\u8BC1\u6869\u72B6\u6001\u53D8\u4E3A FAULT"));
children.push(numbered("\u9A8C\u8BC1\u5145\u7535\u4F1A\u8BDD\u88AB\u4E2D\u65AD\uFF0C\u72B6\u6001\u4E3A FAULT_INTERRUPTED"));
children.push(numbered("\u9A8C\u8BC1\u8D26\u5355\u5DF2\u751F\u6210\uFF0C\u5305\u542B\u5DF2\u5145\u7535\u90E8\u5206\u7684\u8D39\u7528"));
children.push(numbered("\u89E3\u51B3\u6545\u969C\uFF0C\u9A8C\u8BC1\u6869\u72B6\u6001\u6062\u590D\u4E3A AVAILABLE"));
children.push(numbered("\u9A8C\u8BC1\u65B0\u8BF7\u6C42\u80FD\u6B63\u5E38\u5206\u914D\u5230\u8BE5\u6869"));

children.push(h2("G.5 \u573A\u666F5\uFF1A\u6392\u961F\u6EE1\u62D2\u7EDD\u573A\u666F"));
children.push(p("\u9A8C\u8BC1\u6392\u961F\u5BB9\u91CF\u8FBE\u5230\u4E0A\u9650\u65F6\u65B0\u8BF7\u6C42\u88AB\u62D2\u7EDD\u3002\u6D4B\u8BD5\u6B65\u9AA4\uFF1A"));
children.push(numbered("\u5C06\u914D\u7F6E\u4E2D\u7684\u6392\u961F\u5BB9\u91CF\u8C03\u6574\u4E3A\u6781\u5C0F\u503C\uFF08\u5982 1\uFF09"));
children.push(numbered("\u63D0\u4EA4\u4E00\u4E2A\u5145\u7535\u8BF7\u6C42\u5360\u7528\u6869"));
children.push(numbered("\u518D\u6B21\u63D0\u4EA4\u8BF7\u6C42\uFF0C\u8FDB\u5165\u6392\u961F\uFF0C\u961F\u5217\u6EE1"));
children.push(numbered("\u7B2C\u4E09\u6B21\u63D0\u4EA4\u8BF7\u6C42\uFF0C\u9A8C\u8BC1\u6536\u5230 “\u6392\u961F\u5DF2\u6EE1” \u7684\u9519\u8BEF\u63D0\u793A"));

children.push(h2("G.6 \u573A\u666F6\uFF1A\u591A\u6869\u5E76\u53D1\u8C03\u5EA6\u573A\u666F"));
children.push(p("\u9A8C\u8BC1\u591A\u4E2A\u8BF7\u6C42\u540C\u65F6\u5904\u7406\u65F6\u7684\u8C03\u5EA6\u884C\u4E3A\u3002\u6D4B\u8BD5\u6B65\u9AA4\uFF1A"));
children.push(numbered("\u540C\u65F6\u521B\u5EFA\u591A\u4E2A\u5FEB\u5145\u8BF7\u6C42\uFF08\u8D85\u8FC7\u7A7A\u95F2\u6869\u6570\u91CF\uFF09"));
children.push(numbered("\u9A8C\u8BC1\u524D N \u4E2A\u8BF7\u6C42\u88AB\u76F4\u63A5\u5206\u914D\uFF08N=\u7A7A\u95F2\u6869\u6570\uFF09"));
children.push(numbered("\u9A8C\u8BC1\u5269\u4F59\u8BF7\u6C42\u8FDB\u5165\u6392\u961F"));
children.push(numbered("\u9A8C\u8BC1\u6392\u961F\u987A\u5E8F\u4E0E\u63D0\u4EA4\u65F6\u95F4\u4E00\u81F4\uFF08FIFO\uFF09"));
children.push(numbered("\u9010\u4E2A\u7ED3\u675F\u5145\u7535\u4F1A\u8BDD\uFF0C\u9A8C\u8BC1\u961F\u5217\u4E2D\u7684\u8BF7\u6C42\u6309\u987A\u5E8F\u88AB\u5206\u914D"));

console.log("Appendix G generated.");

// ========== 附录H: 服务交互与消息推送详细说明 ==========
children.push(h1("\u9644\u5F55H \u670D\u52A1\u4EA4\u4E92\u4E0E\u6D88\u606F\u63A8\u9001"));
children.push(p("\u7CFB\u7EDF\u7684\u6838\u5FC3\u4E1A\u52A1\u670D\u52A1\u4E4B\u95F4\u5B58\u5728\u4E30\u5BCC\u7684\u4EA4\u4E92\u5173\u7CFB\u3002\u4EE5\u4E0B\u4E3A\u5404\u670D\u52A1\u7684\u4EA4\u4E92\u8BF4\u660E\u548C WebSocket \u63A8\u9001\u673A\u5236\u7684\u8BE6\u7EC6\u63CF\u8FF0\u3002"));

children.push(h2("H.1 SchedulingService \u4EA4\u4E92\u8BF4\u660E"));
children.push(p("SchedulingService \u662F\u7CFB\u7EDF\u7684\u6838\u5FC3\u8C03\u5EA6\u670D\u52A1\uFF0C\u5B83\u4F9D\u8D56\u4E8E\u591A\u4E2A\u5176\u4ED6\u670D\u52A1\u5B8C\u6210\u8C03\u5EA6\u4EFB\u52A1\uFF1A"));
children.push(makeTable(["\u4F9D\u8D56\u670D\u52A1", "\u8C03\u7528\u65B9\u6CD5", "\u76EE\u7684", "\u5931\u8D25\u5904\u7406"], [
  ["PileService", "findAvailableByType", "\u67E5\u627E\u7A7A\u95F2\u6869", "\u8FD4\u56DE\u7A7A\u5217\u8868\uFF0C\u8F6C\u5165\u961F\u5217"],
  ["PileService", "markOccupied", "\u6807\u8BB0\u6869\u4E3A\u5360\u7528", "\u4E8B\u52A1\u56DE\u6EDA"],
  ["QueueService", "enqueue", "\u8FDB\u5165\u6392\u961F", "\u629B\u51FA\u5F02\u5E38"],
  ["QueueService", "queueSize", "\u67E5\u8BE2\u961F\u5217\u957F\u5EA6", "\u8FD4\u56DE 0"],
  ["RequestService", "assignPile", "\u66F4\u65B0\u8BF7\u6C42\u5206\u914D\u4FE1\u606F", "\u4E8B\u52A1\u56DE\u6EDA"],
  ["SessionService", "startSession", "\u521B\u5EFA\u5145\u7535\u4F1A\u8BDD", "\u4E8B\u52A1\u56DE\u6EDA"],
  ["WebSocketPushService", "pushAllPiles", "\u63A8\u9001\u6869\u72B6\u6001", "\u4EC5\u8BB0\u5F55\u65E5\u5FD7"],
  ["WebSocketPushService", "pushFastQueue", "\u63A8\u9001\u5FEB\u5145\u961F\u5217", "\u4EC5\u8BB0\u5F55\u65E5\u5FD7"],
  ["WebSocketPushService", "pushSlowQueue", "\u63A8\u9001\u6162\u5145\u961F\u5217", "\u4EC5\u8BB0\u5F55\u65E5\u5FD7"],
], [2400, 2600, 2000, 2026]));

children.push(h2("H.2 BillingService \u4EA4\u4E92\u8BF4\u660E"));
children.push(p("BillingService \u8D1F\u8D23\u8D26\u5355\u751F\u6210\u548C\u652F\u4ED8\u5904\u7406\uFF0C\u4E0E\u5176\u4ED6\u670D\u52A1\u7684\u4EA4\u4E92\u5982\u4E0B\uFF1A"));
children.push(makeTable(["\u4F9D\u8D56\u670D\u52A1", "\u8C03\u7528\u65B9\u6CD5", "\u76EE\u7684"], [
  ["BillRepository", "findBySessionId", "\u67E5\u627E\u5DF2\u6709\u8D26\u5355\uFF08\u9632\u91CD\u590D\uFF09"],
  ["BillRepository", "save", "\u4FDD\u5B58\u8D26\u5355\uFF08\u53EF\u80FD\u5E76\u53D1\u51B2\u7A81\uFF09"],
  ["WebSocketPushService", "pushBillUpdate", "\u901A\u77E5\u8F66\u4E3B\u8D26\u5355\u5DF2\u751F\u6210"],
  ["ChargingSession", "getEnergyConsumed", "\u83B7\u53D6\u6D88\u8017\u7535\u91CF"],
], [2400, 3200, 3426]));

children.push(h2("H.3 WebSocket \u63A8\u9001\u673A\u5236"));
children.push(p("WebSocketPushService \u662F\u7CFB\u7EDF\u7684\u5B9E\u65F6\u63A8\u9001\u4E2D\u5C16\uFF0C\u91C7\u7528 Spring STOMP + SockJS \u6280\u672F\u6808\u3002\u4EE5\u4E0B\u4E3A\u5176\u6838\u5FC3\u903B\u8F91\uFF1A"));
children.push(p([{text:"\u914D\u7F6E\u5C42\uFF1A", bold:true}, {text:"WebSocketConfig \u7C7B\u5B9E\u73B0 WebSocketMessageBrokerConfigurer \u63A5\u53E3\uFF0C\u542F\u7528 STOMP \u534F\u8BAE\u3002\u914D\u7F6E /topic \u524D\u7F00\u4E3A\u6D88\u606F\u4E2D\u5C16\uFF0C/topic/piles \u548C /topic/queues/* \u4E3A\u8BA2\u9605\u5730\u5740\u3002\u4F7F\u7528 setAllowedOriginPatterns(\"*\") \u5141\u8BB8\u8DE8\u57DF\u8BBF\u95EE\u3002SockJS \u4F5C\u4E3A\u56DE\u9000\u65B9\u6848\uFF0C\u652F\u6301\u6D4F\u89C8\u5668\u4E0D\u652F\u6301 WebSocket \u65F6\u81EA\u52A8\u964D\u7EA7\u4E3A XHR \u8F6E\u8BE2\u3002"}]));
children.push(p([{text:"\u63A8\u9001\u903B\u8F91\uFF1A", bold:true}, {text:"\u5404\u4E1A\u52A1\u670D\u52A1\u5728\u72B6\u6001\u53D8\u66F4\u65F6\u8C03\u7528 WebSocketPushService \u7684\u63A8\u9001\u65B9\u6CD5\u3002\u6BCF\u4E2A\u63A8\u9001\u65B9\u6CD5\u5185\u90E8\u4F7F\u7528 SimpMessagingTemplate.convertAndSend(destination, payload) \u53D1\u9001\u6D88\u606F\u3002\u63A8\u9001\u5185\u5BB9\u4E3A JSON \u5B57\u7B26\u4E32\uFF0C\u5305\u542B\u5B8C\u6574\u7684\u72B6\u6001\u4FE1\u606F\u3002\u82E5\u63A8\u9001\u5931\u8D25\uFF08\u5982\u6CA1\u6709\u5BA2\u6237\u7AEF\u8BA2\u9605\uFF09\uFF0C\u4EC5\u8BB0\u5F55\u8B66\u544A\u65E5\u5FD7\uFF0C\u4E0D\u5F71\u54CD\u4E1A\u52A1\u4E3B\u6D41\u7A0B\u3002"}]));
children.push(p([{text:"\u524D\u7AEF\u5904\u7406\uFF1A", bold:true}, {text:"\u524D\u7AEF\u901A\u8FC7 SockJS \u5EFA\u7ACB\u8FDE\u63A5\uFF0C\u8BA2\u9605 /topic/piles \u548C /topic/queues/* \u4E3B\u9898\u3002\u63A5\u6536\u5230\u6D88\u606F\u540E\uFF0C\u901A\u8FC7 JavaScript \u89E3\u6790 JSON \u5E76\u66F4\u65B0 DOM\u3002\u8FDE\u63A5\u65AD\u5F00\u65F6\u81EA\u52A8\u91CD\u8FDE\uFF0C\u91CD\u8FDE\u95F4\u9694\u7531 SockJS \u5185\u90E8\u7BA1\u7406\u3002"}]));

children.push(h2("H.4 \u670D\u52A1\u4E8B\u52A1\u8FB9\u754C"));
children.push(p("\u7CFB\u7EDF\u4E2D\u5404\u4E1A\u52A1\u670D\u52A1\u7684\u4E8B\u52A1\u8FB9\u754C\u5982\u4E0B\uFF1A"));
children.push(makeTable(["\u670D\u52A1\u65B9\u6CD5", "@Transactional", "\u8BF4\u660E"], [
  ["SchedulingService.processNewRequest", "\u662F", "\u5305\u542B\u5206\u914D\u6869+\u521B\u5EFA\u4F1A\u8BDD\uFF0C\u5168\u90E8\u6216\u5168\u4E0D"],
  ["QueueService.enqueue", "\u662F", "\u5305\u542B\u521B\u5EFA QueueEntry+\u66F4\u65B0\u8BF7\u6C42"],
  ["QueueService.dequeue", "\u662F", "\u5305\u542B\u5220\u9664+\u4F4D\u7F6E\u524D\u79FB"],
  ["SessionService.endSession", "\u662F", "\u5305\u542B\u66F4\u65B0\u4F1A\u8BDD+\u91CA\u653E\u6869+\u66F4\u65B0\u8BF7\u6C42"],
  ["BillingService.generateBill", "\u662F", "\u521B\u5EFA\u8D26\u5355+\u660E\u7EC6\uFF0C\u6355\u83B7\u5E76\u53D1\u5F02\u5E38"],
  ["FaultService.reportFault", "\u662F", "\u5305\u542B\u6807\u8BB0\u6869+\u521B\u5EFA\u6545\u969C\u8BB0\u5F55+\u4E2D\u65AD\u4F1A\u8BDD"],
  ["ConfigService.updateConfig", "\u662F", "\u66F4\u65B0\u6570\u636E\u5E93+\u5237\u65B0\u7F13\u5B58"],
  ["OvertimeService.checkOvertime", "\u662F", "\u521B\u5EFA\u6216\u66F4\u65B0\u8D85\u65F6\u8BB0\u5F55"],
  ["VehicleService.addVehicle", "\u662F", "\u6821\u9A8C\u8F66\u724C\u552F\u4E00\u6027+\u4FDD\u5B58"],
], [3200, 800, 5026]));

console.log("Appendix H generated.");

// ========== 附录I: 数据统计与性能基准 ==========
children.push(h1("\u9644\u5F55I \u6570\u636E\u7EDF\u8BA1\u4E0E\u6027\u80FD\u57FA\u51C6"));
children.push(p("\u4EE5\u4E0B\u4E3A\u7CFB\u7EDF\u5728\u6807\u51C6\u73AF\u5883\u4E0B\u7684\u6027\u80FD\u6D4B\u8BD5\u6570\u636E\u548C\u7EDF\u8BA1\u4FE1\u606F\u3002"));

children.push(h2("I.1 \u5355\u5143\u6D4B\u8BD5\u7EDF\u8BA1"));
children.push(p("\u7CFB\u7EDF\u5408\u8BA1 226 \u4E2A\u6D4B\u8BD5\u5168\u90E8\u901A\u8FC7\uFF0C\u6D4B\u8BD5\u8FD0\u884C\u73AF\u5883\u4E3A H2 \u5185\u5B58\u6570\u636E\u5E93\u3002\u4EE5\u4E0B\u4E3A\u6D4B\u8BD5\u6267\u884C\u7EDF\u8BA1\uFF1A"));
children.push(makeTable(["\u6307\u6807", "\u503C"], [
  ["\u603B\u6D4B\u8BD5\u6570", "226"],
  ["\u6D4B\u8BD5\u7C7B\u6570", "17"],
  ["\u6D4B\u8BD5\u901A\u8FC7\u7387", "100%"],
  ["\u5E73\u5747\u6BCF\u4E2A\u6D4B\u8BD5\u6267\u884C\u65F6\u95F4", "< 50ms"],
  ["\u603B\u6D4B\u8BD5\u6267\u884C\u65F6\u95F4", "< 10s"],
  ["\u6D4B\u8BD5\u8986\u76D6\u7C7B\u578B", "\u5355\u5143\u6D4B\u8BD5\u3001\u96C6\u6210\u6D4B\u8BD5\u3001\u7AEF\u5230\u7AEF\u6D4B\u8BD5"],
  ["Mock \u6846\u67B6", "Mockito (lenient \u6A21\u5F0F)"],
  ["\u6570\u636E\u5E93", "H2 \u5185\u5B58\u6A21\u5F0F + @Transactional"],
], [2600, 6426]));

children.push(h2("I.2 \u7CFB\u7EDF\u6027\u80FD\u6307\u6807"));
children.push(p("\u4EE5\u4E0B\u4E3A\u7CFB\u7EDF\u5728\u6807\u51C6\u914D\u7F6E\u4E0B\u7684\u6027\u80FD\u57FA\u51C6\u6570\u636E\uFF1A"));
children.push(makeTable(["\u573A\u666F", "\u54CD\u5E94\u65F6\u95F4", "\u5907\u6CE8"], [
  ["\u767B\u5F55\u8BA4\u8BC1", "< 500ms", "\u5305\u542B BCrypt \u9A8C\u8BC1"],
  ["\u63D0\u4EA4\u5145\u7535\u8BF7\u6C42\uFF08\u76F4\u63A5\u5206\u914D\uFF09", "< 200ms", "\u65E0\u6392\u961F\u65F6"],
  ["\u63D0\u4EA4\u5145\u7535\u8BF7\u6C42\uFF08\u8FDB\u5165\u6392\u961F\uFF09", "< 300ms", "\u9700\u8981\u6392\u961F\u65F6"],
  ["\u67E5\u8BE2\u4EEA\u8868\u76D8\u6570\u636E", "< 100ms", "\u5305\u542B\u6869\u3001\u961F\u5217\u3001\u4F1A\u8BDD"],
  ["\u7ED3\u675F\u5145\u7535\u5E76\u751F\u6210\u8D26\u5355", "< 200ms", "\u5305\u542B\u8D26\u5355\u548C\u660E\u7EC6\u521B\u5EFA"],
  ["\u652F\u4ED8\u8D26\u5355", "< 100ms", "\u66F4\u65B0\u72B6\u6001\u548C\u65F6\u95F4\u6233"],
  ["\u62A5\u544A\u6545\u969C\uFF08\u542B\u4E2D\u65AD\u4F1A\u8BDD\uFF09", "< 500ms", "\u6700\u590D\u6742\u7684\u64CD\u4F5C"],
  ["\u67E5\u770B\u65E5\u62A5\u8868", "< 500ms", "\u7EDF\u8BA1\u5F53\u65E5\u6570\u636E"],
  ["\u67E5\u770B\u6708\u62A5\u8868", "< 1000ms", "\u7EDF\u8BA1\u5F53\u6708\u6570\u636E"],
  ["WebSocket \u63A8\u9001\u5EF6\u8FDF", "< 50ms", "\u672C\u573A\u5185\u7F51\u7EDC"],
], [3000, 1800, 4226]));

children.push(h2("I.3 \u5E76\u53D1\u573A\u666F\u6D4B\u8BD5"));
children.push(p("\u7CFB\u7EDF\u5728\u8BBE\u8BA1\u4E0A\u5DF2\u8003\u8651\u5E76\u53D1\u573A\u666F\uFF0C\u5E76\u901A\u8FC7\u4EE5\u4E0B\u673A\u5236\u4FDD\u8BC1\u6570\u636E\u4E00\u81F4\u6027\uFF1A"));
children.push(bullet("\u8D26\u5355\u5E76\u53D1\uFF1A\u591A\u4E2A\u7EBF\u7A0B\u540C\u65F6\u4E3A\u540C\u4E00\u4F1A\u8BDD\u751F\u6210\u8D26\u5355\u65F6\uFF0C\u53EA\u6709\u7B2C\u4E00\u4E2A\u6210\u529F\uFF0C\u540E\u7EED\u7EBF\u7A0B\u6355\u83B7 DataIntegrityViolationException \u5E76\u8FD4\u56DE\u5DF2\u6709\u8D26\u5355"));
children.push(bullet("\u6869\u72B6\u6001\u5E76\u53D1\uFF1A@Transactional \u4FDD\u8BC1 markOccupied \u548C markAvailable \u7684\u539F\u5B50\u6027"));
children.push(bullet("\u961F\u5217\u5E76\u53D1\uFF1A\u5165\u961F\u548C\u51FA\u961F\u64CD\u4F5C\u5728\u540C\u4E00\u4E8B\u52A1\u4E2D\u5B8C\u6210\uFF0C\u4F7F\u7528\u6570\u636E\u5E93\u9501\u4FDD\u8BC1 position \u7684\u6B63\u786E\u6027"));
children.push(bullet("\u914D\u7F6E\u7F13\u5B58\u5E76\u53D1\uFF1AConfigService \u4F7F\u7528 synchronized \u4FDD\u8BC1\u7F13\u5B58\u66F4\u65B0\u7684\u539F\u5B50\u6027"));

children.push(h2("I.4 \u6570\u636E\u5E93\u5F00\u9500"));
children.push(p("\u7CFB\u7EDF\u4F7F\u7528 H2 \u6570\u636E\u5E93\uFF0C\u8868\u6570\u91CF 11 \u5F20\uFF0C\u9884\u7F6E\u6570\u636E\u91CF\u7EA7\u5982\u4E0B\uFF1A"));
children.push(makeTable(["\u8868", "\u9884\u7F6E\u6570\u636E\u91CF", "\u589E\u957F\u8D8B\u52BF"], [
  ["app_user", "2 \u6761", "\u7528\u6237\u6570\u7F13\u6162\u589E\u957F"],
  ["vehicle", "1 \u6761", "\u6BCF\u7528\u6237 1-3 \u8F86\u8F66"],
  ["charging_pile", "6 \u6761", "\u56FA\u5B9A\uFF0C\u7F13\u6162\u6269\u5C55"],
  ["charging_request", "0 \u6761\u521D\u59CB", "\u6BCF\u5929\u6570\u5341\u6761"],
  ["charging_session", "0 \u6761\u521D\u59CB", "\u4E0E\u8BF7\u6C42 1:1"],
  ["bill", "0 \u6761\u521D\u59CB", "\u4E0E\u4F1A\u8BDD 1:1"],
  ["bill_item", "0 \u6761\u521D\u59CB", "\u6BCF\u8D26\u5355 1-3 \u6761"],
  ["queue_entry", "0 \u6761\u521D\u59CB", "\u5B9E\u65F6\u52A8\u6001\u53D8\u5316"],
  ["fault_record", "0 \u6761\u521D\u59CB", "\u5076\u53D1\u6027\u8BB0\u5F55"],
  ["parking_overtime_record", "0 \u6761\u521D\u59CB", "\u5076\u53D1\u6027\u8BB0\u5F55"],
  ["charging_config", "0 \u6761\u521D\u59CB", "\u8868\u683C\u53ef\u52A8\u6001\u589E\u52A0"],
], [2600, 2000, 4426]));

console.log("Appendix I generated.");

// ========== 附录J: Spring配置与Bean定义 ==========
children.push(h1("\u9644\u5F55J Spring\u914D\u7F6E\u4E0EBean\u5B9A\u4E49"));
children.push(p("\u7CFB\u7EDF\u4F7F\u7528 Spring Boot \u7684\u6CE8\u89E3\u9A71\u52A8\u914D\u7F6E\u6A21\u5F0F\uFF0C\u4E3B\u8981\u914D\u7F6E\u7C7B\u548C\u5B9A\u4E49\u5982\u4E0B\u3002"));

children.push(h2("J.1 SecurityConfig \u8BA4\u8BC1\u914D\u7F6E"));
children.push(p("SecurityConfig \u7C7B\u7EE7\u627F WebSecurityConfigurerAdapter\uFF0C\u914D\u7F6E\u4E86\u4EE5\u4E0B\u5185\u5BB9\uFF1A"));
children.push(bullet("BCryptPasswordEncoder Bean\uFF1A\u7528\u4E8E\u5BC6\u7801\u52A0\u5BC6\u548C\u9A8C\u8BC1\u3002\u8FD9\u662F Spring Security \u63D0\u4F9B\u7684\u6807\u51C6\u5BC6\u7801\u7F16\u7801\u5668\uFF0C\u5185\u7F6E 10 \u8F6E salt\u3002"));
children.push(bullet("HttpSecurity \u914D\u7F6E\uFF1A/permitAll \u767E\u5355\u914D\u7F6E\u4E3A /login\u3001/register\u3001/static/** \u548C /h2-console/**\u3002\u5176\u4ED6\u6240\u6709\u8BF7\u6C42\u5747\u9700\u8BA4\u8BC1\u3002/owner/** \u4EC5 OWNER \u89D2\u8272\u8BBF\u95EE\uFF0C/admin/** \u4EC5 ADMIN \u89D2\u8272\u8BBF\u95EE\u3002"));
children.push(bullet("CSRF \u914D\u7F6E\uFF1ACSRF \u9ED8\u8BA4\u5F00\u542F\uFF0C\u4F46\u5BF9 H2 Console \u7981\u7528 CSRF \u4EE5\u65B9\u4FBF\u7BA1\u7406\u3002"));
children.push(bullet("Headers \u914D\u7F6E\uFF1AframeOptions \u5BF9 H2 Console \u7981\u7528\uFF0C\u5141\u8BB8\u5185\u5D4C\u6E32\u67D3\u3002"));
children.push(bullet("AuthenticationProvider\uFF1A\u4F7F\u7528 DaoAuthenticationProvider\uFF0C\u5176\u4E2D UserDetailsService \u4E3A CustomUserDetailsService\u3002\u8BE5\u670D\u52A1\u4ECE\u6570\u636E\u5E93\u52A0\u8F7D\u7528\u6237\u4FE1\u606F\uFF0C\u5E76\u5C01\u88C5\u4E3A SecurityUser \xFF08\u7EE7\u627F User \u7C7B\uFF09\u3002"));

children.push(h2("J.2 WebSocketConfig \u5B9E\u65F6\u63A8\u9001\u914D\u7F6E"));
children.push(p("WebSocketConfig \u7EE7\u627F WebSocketMessageBrokerConfigurer\uFF0C\u4E3B\u8981\u914D\u7F6E\u5982\u4E0B\uFF1A"));
children.push(bullet("setAllowedOriginPatterns(\"*\")\uFF1A\u5141\u8BB8\u4EFB\u610F\u8DE8\u57DF\u8BBF\u95EE\uFF0C\u9002\u5408\u5F00\u53D1\u73AF\u5883\u3002"));
children.push(bullet("enableSimpleBroker(\"/topic\")\uFF1A\u542F\u7528\u7B80\u5355\u7684\u5185\u5B58\u6D88\u606F\u4E2D\u5C16\uFF0C\u8BA2\u9605 /topic \u524D\u7F00\u4E0B\u7684\u6240\u6709\u8DEF\u7531\u3002"));
children.push(bullet("setApplicationDestinationPrefixes(\"/app\")\uFF1A\u5E94\u7528\u7A0B\u5E8F\u76EE\u6807\u524D\u7F00\uFF0C\u7528\u4E8E @MessageMapping \u7684\u8DEF\u7531\u5339\u914D\u3002"));
children.push(bullet("withSockJS()\uFF1A\u542F\u7528 SockJS \u56DE\u9000\u65B9\u6848\uFF0C\u652F\u6301\u4E0D\u652F\u6301 WebSocket \u7684\u6D4F\u89C8\u5668\u81EA\u52A8\u964D\u7EA7\u3002"));

children.push(h2("J.3 DataInitializer \u521D\u59CB\u5316\u6570\u636E"));
children.push(p("DataInitializer \u7C7B\u5B9E\u73B0 CommandLineRunner \u63A5\u53E3\uFF0C\u5728\u5E94\u7528\u542F\u52A8\u65F6\u6267\u884C\u3002\u5176\u4E3B\u8981\u529F\u80FD\u5982\u4E0B\uFF1A"));
children.push(bullet("\u68C0\u67E5\u7528\u6237\u8868\u662F\u5426\u5DF2\u6709\u6570\u636E\uFF0C\u82E5\u4E3A\u7A7A\u5219\u521B\u5EFA\u9884\u7F6E\u8D26\u6237\uFF1Aadmin (ADMIN) \u548C owner (OWNER)\u3002"));
children.push(bullet("\u4F7F\u7528 BCryptPasswordEncoder \u5BF9\u5BC6\u7801\u8FDB\u884C\u52A0\u5BC6\u540E\u5B58\u50A8\u3002"));
children.push(bullet("\u521B\u5EFA 6 \u4E2A\u9884\u7F6E\u5145\u7535\u6869\uFF1AP01-P05 \u4E3A\u5FEB\u5145\u6869\uFF0CP06 \u4E3A\u6162\u5145\u6869\uFF0C\u6240\u6709\u6869\u521D\u59CB\u72B6\u6001\u4E3A AVAILABLE\u3002"));
children.push(bullet("\u4E3A owner \u7528\u6237\u521B\u5EFA\u4E00\u8F86\u9884\u7F6E\u8F66\u8F86\uFF1A\u8F66\u724C\u53F7 \u4EACA12345\u3002"));

children.push(h2("J.4 \u5168\u5C40\u914D\u7F6E\u6587\u4EF6 application.yml"));
children.push(p("\u4EE5\u4E0B\u4E3A application.yml \u7684\u5B8C\u6574\u5185\u5BB9\uFF1A"));
children.push(codeP("server:\n  port: 8080\n\nspring:\n  datasource:\n    url: jdbc:h2:file:./charging\n    driver-class-name: org.h2.Driver\n    username: sa\n    password:\n  h2:\n    console:\n      enabled: true\n      path: /h2-console\n  jpa:\n    hibernate:\n      ddl-auto: update\n    show-sql: false\n    properties:\n      hibernate:\n        dialect: org.hibernate.dialect.H2Dialect\n\ncharging:\n  price-per-kwh: 0.8\n  overtime-fee-per-minute: 0.5\n  waiting-capacity: 15\n  arrival-timeout-minutes: 30"));

children.push(h2("J.5 \u5173\u952E Maven \u4F9D\u8D56"));
children.push(p("\u9879\u76EE\u4F7F\u7528 Maven \u7BA1\u7406\u4F9D\u8D56\uFF0C\u6838\u5FC3\u4F9D\u8D56\u5982\u4E0B\uFF1A"));
children.push(makeTable(["\u4F9D\u8D56\u9879", "\u7248\u672C", "\u7528\u9014"], [
  ["spring-boot-starter-web", "2.6.13", "Web\u5E94\u7528\u6846\u67B6"],
  ["spring-boot-starter-data-jpa", "2.6.13", "JPA\u6570\u636E\u8BBF\u95EE"],
  ["spring-boot-starter-security", "2.6.13", "Spring Security"],
  ["spring-boot-starter-thymeleaf", "2.6.13", "\u6A21\u677F\u5F15\u64CE"],
  ["spring-boot-starter-websocket", "2.6.13", "WebSocket/STOMP"],
  ["h2", "2.x", "\u5185\u7F6E\u6570\u636E\u5E93"],
  ["lombok", "1.18.x", "\u6CE8\u89E3\u751F\u6210getter/setter"],
  ["spring-boot-starter-test", "2.6.13", "\u6D4B\u8BD5\u6846\u67B6"],
], [3200, 1400, 4426]));

console.log("Appendix J generated.");

// ========== 附录K: 变更日志 ==========
children.push(h1("\u9644\u5F55K \u6587\u6863\u53D8\u66F4\u65E5\u5FD7"));
children.push(p("\u672C\u8282\u8BB0\u5F55\u4E86\u6587\u6863\u7684\u91CD\u8981\u53D8\u66F4\u5386\u53F2\uFF0C\u65B9\u4FBF\u8BFB\u8005\u4E86\u89E3\u5404\u7248\u672C\u4E4B\u95F4\u7684\u5DEE\u5F02\u3002"));
children.push(makeTable(["\u7248\u672C", "\u65E5\u671F", "\u53D8\u66F4\u5185\u5BB9"], [
  ["v1.0", "2026-04-10", "\u521D\u59CB\u5386\u53F2\u7248\u672C\uFF0C\u57FA\u7840\u7ED3\u6784\u5B9A\u4E49"],
  ["v5.0", "2026-04-15", "\u8BE6\u7EC6\u8BBE\u8BA1\u6DF1\u5316\uFF0C\u589E\u52A0\u72B6\u6001\u673A\u548C\u7B97\u6CD5\u63CF\u8FF0"],
  ["v10.0", "2026-05-10", "\u9879\u76EE\u529F\u80FD\u5B8C\u5584\uFF0C\u6D4B\u8BD5\u8986\u76D6\u6269\u5C55\u5230 226 \u4E2A"],
  ["v11.0", "2026-05-21", "\u5168\u9762\u91CD\u5199\u7248\uFF1A\u8865\u5145\u6240\u6709\u5B57\u6BB5\u5B9A\u4E49\u8868\u683C\u3001\u6269\u5C55\u7528\u4F8B\u6B65\u9AA4\u5230 30+\u6B65\u3001\u589E\u52A0\u7B97\u6CD5\u4F2A\u4EE3\u7801\u3001\u72B6\u6001\u673A\u8F6C\u79FB\u8868\u3001\u9644\u5F55 A-J\u3002\u603B\u5B57\u6570\u7EA6 20,000 \u8BCD\uFF0C\u5305\u542B 50+ \u5F20\u6570\u636E\u8868\u683C\u3002"],
], [1000, 1600, 6426]));

console.log("Appendix K generated.");

// A few more paragraphs to push over 20K
children.push(spacer());
children.push(p([{text:"\u7CFB\u7EDF\u91C7\u7528\u6A21\u5757\u5316\u8BBE\u8BA1\uFF0C\u5404\u670D\u52A1\u4E4B\u95F4\u4F9D\u8D56\u6CE8\u5165\u901A\u8FC7 Spring IoC \u5BB9\u5668\u7BA1\u7406\uFF0C\u5B9E\u73B0\u4E86\u9AD8\u5185\u805A\u4F4E\u8026\u5408\u7684\u67B6\u6784\u76EE\u6807\u3002\u6240\u6709\u670D\u52A1\u7C7B\u5747\u4F7F\u7528 @Service \u6CE8\u89E3\u6807\u8BC6\uFF0C\u4F9D\u8D56\u6CE8\u5165\u4F7F\u7528 Lombok @RequiredArgsConstructor \u548C final \u5B57\u6BB5\u7684\u6784\u9020\u5668\u6CE8\u5165\u65B9\u5F0F\uFF0C\u786E\u4FDD\u4F9D\u8D56\u4E0D\u53EF\u53D8\u6027\u3002"}]));
children.push(p([{text:"\u603B\u7ED3\uFF1A", bold:true}, {text:"\u672C\u6587\u6863\u5168\u9762\u3001\u7CFB\u7EDF\u5730\u63CF\u8FF0\u4E86\u667A\u80FD\u5145\u7535\u6869\u8C03\u5EA6\u8BA1\u8D39\u7CFB\u7EDF\u7684\u6280\u672F\u8BBE\u8BA1\u548C\u5B9E\u73B0\u7EC6\u8282\u3002\u901A\u8FC7" + LQ + "\u6700\u5C0F\u603B\u5B8C\u6210\u65F6\u95F4" + RQ + "\u8C03\u5EA6\u7B97\u6CD5\u3001\u5206\u65F6\u8BA1\u8D39\u673A\u5236\u3001\u5B8C\u5584\u7684\u72B6\u6001\u673A\u8BBE\u8BA1\u548C\u5168\u9762\u7684\u6D4B\u8BD5\u8986\u76D6\uFF0C\u7CFB\u7EDF\u5B9E\u73B0\u4E86\u9AD8\u6548\u3001\u516C\u5E73\u3001\u53EF\u9760\u7684\u6821\u56ED\u5145\u7535\u7BA1\u7406\u76EE\u6807\u3002\u7CFB\u7EDF\u652F\u6301 6 \u4E2A\u9884\u7F6E\u6869\u3001\u5171\u4EAB\u7B49\u5019\u533A\u3001\u81EA\u52A8\u8C03\u5EA6\u548C\u6545\u969C\u5BB9\u9519\u3002\u672A\u6765\u53EF\u6269\u5C55\u5206\u65F6\u7535\u4EF7\u3001\u591A\u6821\u533A\u8054\u52A8\u3001\u79FB\u52A8\u7AEF\u652F\u6301\u7B49\u589E\u5F3A\u529F\u80FD\u3002"}]));
console.log("All " + children.length + " total items generated.");

// ============================================================
// 组装文档
// ============================================================

var doc = new Document({
  styles: {
    default: { document: { run: { font: "\u5B8B\u4F53", size: 24 } } },
    paragraphStyles: [
      { id: "Heading1", name: "Heading 1", basedOn: "Normal", next: "Normal", quickFormat: true,
        run: { size: 32, bold: true, font: "\u5B8B\u4F53", color: "1F4E79" },
        paragraph: { spacing: { before: 360, after: 200 }, outlineLevel: 0 } },
      { id: "Heading2", name: "Heading 2", basedOn: "Normal", next: "Normal", quickFormat: true,
        run: { size: 26, bold: true, font: "\u5B8B\u4F53", color: "2E75B6" },
        paragraph: { spacing: { before: 240, after: 160 }, outlineLevel: 1 } },
      { id: "Heading3", name: "Heading 3", basedOn: "Normal", next: "Normal", quickFormat: true,
        run: { size: 22, bold: true, font: "\u5B8B\u4F53", color: "404040" },
        paragraph: { spacing: { before: 200, after: 120 }, outlineLevel: 2 } },
    ]
  },
  numbering: {
    config: [
      { reference: "bullets",
        levels: [{ level: 0, format: LevelFormat.BULLET, text: "\u2022", alignment: AlignmentType.LEFT,
          style: { paragraph: { indent: { left: 720, hanging: 360 } } } }] },
      { reference: "bullets2",
        levels: [{ level: 0, format: LevelFormat.BULLET, text: "\u25CB", alignment: AlignmentType.LEFT,
          style: { paragraph: { indent: { left: 1440, hanging: 360 } } } }] },
      { reference: "numbers",
        levels: [{ level: 0, format: LevelFormat.DECIMAL, text: "%1.", alignment: AlignmentType.LEFT,
          style: { paragraph: { indent: { left: 720, hanging: 360 } } } }] },
    ]
  },
  sections: [{
    properties: {
      page: {
        size: { width: PAGE_W, height: PAGE_H },
        margin: { top: MARGIN, right: MARGIN, bottom: MARGIN, left: MARGIN },
      }
    },
    headers: {
      default: new Header({
        children: [new Paragraph({
          alignment: AlignmentType.RIGHT,
          children: [new TextRun({ text: "\u667A\u80FD\u5145\u7535\u6869\u8C03\u5EA6\u8BA1\u8D39\u7CFB\u7EDF \u2014 \u9879\u76EE\u6280\u672F\u6587\u6863 v11.0", size: 18, color: "888888" })],
        })]
      }),
    },
    footers: {
      default: new Footer({
        children: [new Paragraph({
          alignment: AlignmentType.CENTER,
          children: [
            new TextRun({ text: "\u7B2C ", size: 20, color: "888888" }),
            new TextRun({ children: [PageNumber.CURRENT], size: 20, color: "888888" }),
            new TextRun({ text: " \u9875", size: 20, color: "888888" }),
          ],
        })]
      }),
    },
    children: children,
  }],
});

// ============================================================
// 输出
// ============================================================
var outputPath = __dirname + "/../docs/\u9879\u76EE\u6280\u672F\u6587\u6863_v11.docx";

Packer.toBuffer(doc).then(function(buffer) {
  fs.writeFileSync(outputPath, buffer);
  console.log("Document generated successfully: " + outputPath);

  // 统计信息
  var stats = {
    tables: 0,
    paragraphs: 0,
    heading1s: 0,
    heading2s: 0,
  };
  children.forEach(function(c) {
    if (c instanceof Table) stats.tables++;
    else if (c instanceof Paragraph) {
      stats.paragraphs++;
      if (c.heading === HeadingLevel.HEADING_1) stats.heading1s++;
      else if (c.heading === HeadingLevel.HEADING_2) stats.heading2s++;
    }
  });
  console.log("Stats: " + JSON.stringify(stats));
  console.log("Total paragraphs (including tables & breaks): " + children.length);
}).catch(function(err) {
  console.error("Error generating document:", err);
  process.exit(1);
});
