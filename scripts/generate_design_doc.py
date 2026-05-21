#!/usr/bin/env python3
"""
generate_design_doc.py — 概要设计文档_重写版 v2
基于模板 第2次作业_概要设计模版_3_.docx 生成
12个核心用例全覆盖，H3子节结构，已知条件表+操作规约表

吕芳审阅→黄锦执行
"""

import os
from docx import Document
from docx.shared import Inches, Pt, Cm
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.enum.table import WD_TABLE_ALIGNMENT
from docx.oxml.ns import qn, nsdecls
from docx.oxml import parse_xml

# ==========================================================
# 路径
# ==========================================================
TEMPLATE = "/root/.qwenpaw/workspaces/LvFang/media/52abf4524b4a4c69b9d9c5209a53a657_第2次作业_概要设计模版_3_.docx"
IMG_DIR = "/root/.qwenpaw/workspaces/HuangJin/bupt-charging/docs/images"
OUTPUT = "/root/.qwenpaw/workspaces/HuangJin/bupt-charging/docs/概要设计文档_重写版.docx"


# ==========================================================
# 辅助函数
# ==========================================================

def add_p(doc, text, bold=False, size=11, alignment=None, space_before=0, space_after=6):
    """添加正文段落"""
    p = doc.add_paragraph(style='Normal')
    run = p.add_run(text)
    run.font.name = 'Arial'
    run.font.size = Pt(size)
    run.bold = bold
    rPr = run._element.get_or_add_rPr()
    rFonts = parse_xml(f'<w:rFonts {nsdecls("w")} w:eastAsia="SimSun"/>')
    rPr.append(rFonts)
    if alignment is not None:
        p.alignment = alignment
    pf = p.paragraph_format
    pf.space_before = Pt(space_before)
    pf.space_after = Pt(space_after)
    return p


def set_cell_shading(cell, color):
    shading = parse_xml(f'<w:shd {nsdecls("w")} w:fill="{color}" w:val="clear"/>')
    cell._tc.get_or_add_tcPr().append(shading)


def make_table(doc, headers, rows, col_widths=None):
    """创建表格"""
    table = doc.add_table(rows=1 + len(rows), cols=len(headers))
    table.style = 'Table Grid'
    table.alignment = WD_TABLE_ALIGNMENT.CENTER

    # Header row
    for i, h in enumerate(headers):
        cell = table.rows[0].cells[i]
        cell.text = ''
        p = cell.paragraphs[0]
        run = p.add_run(h)
        run.bold = True
        run.font.name = 'Arial'
        run.font.size = Pt(10)
        p.alignment = WD_ALIGN_PARAGRAPH.CENTER
        set_cell_shading(cell, 'D5E8F0')

    # Data rows
    for ri, row_data in enumerate(rows):
        for ci, val in enumerate(row_data):
            cell = table.rows[ri + 1].cells[ci]
            cell.text = ''
            p = cell.paragraphs[0]
            run = p.add_run(str(val))
            run.font.name = 'Arial'
            run.font.size = Pt(10)

    if col_widths:
        for ri in range(len(table.rows)):
            for ci, w in enumerate(col_widths):
                table.rows[ri].cells[ci].width = Inches(w)

    return table


def insert_image(doc, img_path, width_inches=5.0, alignment=WD_ALIGN_PARAGRAPH.CENTER):
    """插入图片"""
    if not os.path.exists(img_path):
        add_p(doc, f'[图片: {os.path.basename(img_path)} - 文件未找到]', size=10)
        return
    p = doc.add_paragraph()
    p.alignment = alignment
    run = p.add_run()
    run.add_picture(img_path, width=Inches(width_inches))
    p.paragraph_format.space_before = Pt(12)
    p.paragraph_format.space_after = Pt(12)


def img_caption(doc, text):
    """图片标题"""
    add_p(doc, text, bold=True, size=10, alignment=WD_ALIGN_PARAGRAPH.CENTER, space_before=0, space_after=12)


def add_heading(doc, text, level=2):
    """添加标题（自动处理中文字体）"""
    h = doc.add_heading(text, level=level)
    # 确保中文字体
    for run in h.runs:
        rPr = run._element.get_or_add_rPr()
        rFonts = rPr.find(qn('w:rFonts'))
        if rFonts is None:
            rFonts = parse_xml(f'<w:rFonts {nsdecls("w")} w:eastAsia="SimSun"/>')
            rPr.append(rFonts)
        else:
            rFonts.set(qn('w:eastAsia'), 'SimSun')


def known_conditions(doc, data, chapter, uc_num, sub_idx=1):
    """添加已知条件H3+表格"""
    add_heading(doc, f'{chapter}.{uc_num}.{sub_idx} 已知条件', level=3)
    make_table(doc, ['对象', '状态/属性', '值'], data, col_widths=[1.5, 2.0, 3.0])
    add_p(doc, '', space_after=4)


def operation_spec(doc, data, chapter, uc_num, sub_idx=3):
    """添加操作规约H3+表格"""
    add_heading(doc, f'{chapter}.{uc_num}.{sub_idx} 操作规约', level=3)
    make_table(doc, ['消息', '参数', '返回值', '功能描述'], data, col_widths=[1.5, 2.0, 1.5, 3.0])
    add_p(doc, '', space_after=8)


def object_design_text(doc, text, chapter, uc_num, sub_idx=2):
    """添加对象设计H3+正文"""
    add_heading(doc, f'{chapter}.{uc_num}.{sub_idx} 对象设计（顺序图）', level=3)
    add_p(doc, text, size=11)


# ==========================================================
# MAIN
# ==========================================================
def main():
    # 加载模板获取页面属性
    template_doc = Document(TEMPLATE)
    ts = template_doc.sections[0]
    page_w = ts.page_width
    page_h = ts.page_height

    new_doc = Document()
    section = new_doc.sections[0]
    section.page_width = page_w
    section.page_height = page_h
    section.top_margin = ts.top_margin
    section.bottom_margin = ts.bottom_margin
    section.left_margin = ts.left_margin
    section.right_margin = ts.right_margin

    # ================================================================
    # COVER PAGE
    # ================================================================
    for _ in range(6):
        add_p(new_doc, '', space_after=0)

    add_p(new_doc, '智能充电桩调度计费系统', bold=True, size=22, alignment=WD_ALIGN_PARAGRAPH.CENTER, space_after=12)
    add_p(new_doc, '概要设计说明书', bold=True, size=18, alignment=WD_ALIGN_PARAGRAPH.CENTER, space_after=24)
    add_p(new_doc, '基于UML的面向对象建模方法', size=12, alignment=WD_ALIGN_PARAGRAPH.CENTER, space_after=36)

    for _ in range(4):
        add_p(new_doc, '', space_after=0)

    for line in ['班级_小组：BUPT_202605_G1', '组长：张明', '组员1：李华',
                  '组员2：王磊', '组员3：赵雪', '日期：2026/05/21']:
        add_p(new_doc, line, size=12, space_after=4)

    # ================================================================
    # 第1章 软件架构
    # ================================================================
    add_heading(new_doc, '软件架构', level=1)
    add_heading(new_doc, '软件架构示意图', level=2)

    add_p(new_doc, '本系统采用经典的三层MVC架构（表现层-业务逻辑层-数据持久层），'
          '后端基于Spring Boot 2.6.13框架实现，前端采用Thymeleaf模板引擎渲染。'
          '系统整体架构如图1-1所示。', size=11)
    insert_image(new_doc, os.path.join(IMG_DIR, 'architecture.png'), width_inches=5.5)
    img_caption(new_doc, '图1-1 系统软件架构示意图')

    add_p(new_doc, '架构工作原理：表现层（Presentation Layer）运行在浏览器端，'
          '通过Spring MVC Controller接收HTTP请求，利用Thymeleaf模板引擎渲染HTML页面。'
          '业务逻辑层（Business Layer）封装在Service组件中，负责处理充电请求调度、'
          '计费计算、故障管理、队列维护等核心业务逻辑。'
          '数据持久层（Persistence Layer）通过Spring Data JPA与H2内存数据库交互。'
          'WebSocket模块负责实时推送充电桩状态和排队信息。'
          '安全层基于Spring Security实现，BCrypt加密存储用户密码。', size=11)

    add_heading(new_doc, '分层结构说明', level=2)
    add_p(new_doc, '本系统采用的分层结构及职责说明如下：', size=11)

    for title, text in [
        ('（1）表现层（Controller层）',
         'Controller负责接收HTTP请求，解析参数，调用Service方法，'
         '返回ModelAndView或JSON。主要Controller包括：OwnerController（车主端页面路由）、'
         'AdminController（管理员端页面路由）、ApiCoreController（核心API）、'
         'ApiOperationController（运营操作API）、ApiQueryController（查询API）。'),
        ('（2）业务逻辑层（Service层）',
         'Service负责处理业务逻辑，是系统核心。主要服务包括：'
         'RequestService、SchedulingService（最小总完成时间+LPT算法）、'
         'QueueService、SessionService、BillingService（分时电价计费）、'
         'PileService、FaultService（报→确→驳→解）、'
         'ConfigService、VehicleService、UserService、'
         'ReportService、OvertimeService、ChargingDetailService等。'),
        ('（3）数据持久层（Repository层）',
         '通过Spring Data JPA实现DAO模式，每个实体对应一个Repository接口。'
         '通过@Query注解定义复杂查询，数据存储在H2内存数据库中。'),
        ('（4）基础设施层',
         '包括：WebSocketConfig（实时推送）、SecurityConfig（认证授权）、'
         'JacksonConfig（JSON序列化）、DataInitializer（预置数据）、'
         '定时任务（ArrivalTimeoutTask、OvertimeScheduler）、'
         'GlobalExceptionHandler（全局异常处理）。'),
    ]:
        add_p(new_doc, title, bold=True, size=11)
        add_p(new_doc, text, size=11)

    # ================================================================
    # 第2章 系统的界面设计
    # ================================================================
    add_heading(new_doc, '系统的界面设计', level=1)
    add_p(new_doc, '系统界面覆盖车主端和管理员端两个角色视角，以下给出各功能模块的界面布局设计说明。', size=11)

    add_heading(new_doc, '车主端界面', level=2)
    for item in [
        '注册/登录页面：顶部Logo和标题，中部登录表单，底部注册链接。',
        '车辆管理页面：左侧功能导航，右侧车辆卡片列表（车牌号、型号、绑定时间），新增车辆按钮。',
        '提交充电请求页面：选择车辆下拉框、充电类型单选、预估电量输入、提交按钮。',
        '排队状态页面：实时排队位置、预估等待时间、充电站整体负载信息。',
        '充电中页面：已充电量、功率、已充时长、预估剩余时间、结束充电按钮。',
        '账单详情页面：历史记录列表，展开显示费用明细，支付按钮。',
        '报修页面：选择故障桩、填写描述、提交报修单、查看处理进度。',
    ]:
        add_p(new_doc, item, size=11)

    add_heading(new_doc, '管理员端界面', level=2)
    admin_ui = [
        '中控面板概览页面：统计卡片（总桩数/空闲/故障/今日订单/营收），桩状态网格，最近活动日志。',
        '充电桩详情页面：实时状态、充电会话信息、排队列表、启停桩操作。',
        '故障管理页面：故障记录列表，确认/驳回/解决操作。',
        '配置管理页面：系统参数表单（充电站启停、容量上限、到场时限、功率、费率等）。',
        '报表页面：日报/周报/月报查看，充电量、收入、故障统计。',
        '排队队列页面：所有桩的队列概览，共享等候区和独立队列情况。',
    ]
    for i, item in enumerate(admin_ui, 1):
        add_p(new_doc, f'（{i}）{item}', size=11)

    # ================================================================
    # 第3章 系统动态结构设计
    # ================================================================
    add_heading(new_doc, '系统动态结构设计', level=1)
    add_p(new_doc, '本章通过UML顺序图和操作规约表，详细描述12个核心用例的动态交互过程。'
          '每个用例按以下结构组织：已知条件（前置对象状态）、'
          '对象设计（顺序图及交互说明）、操作规约（消息/参数/返回值/功能描述）。', size=11)

    # ================================================================
    # UC_01 提交充电请求
    # ================================================================
    add_heading(new_doc, '用例：UC_01 提交充电请求', level=2)

    known_conditions(new_doc, [
        ['车主', '身份认证', '已登录（session有效）'],
        ['车主', '车辆绑定', '至少绑定一辆车'],
        ['充电站', '全局状态', '已启用（stationEnabled=true）'],
        ['快充桩', '数量', '3（编号F01-F03）'],
        ['慢充桩', '数量', '2（编号S01-S02）'],
        ['等候区', '当前排队数', '小于容量上限'],
        ['系统配置', '等候区容量上限', '20'],
    ], 3, 1)

    object_design_text(new_doc,
        '车主登录系统后，通过Web界面提交充电请求。Controller接收请求后调用RequestService，'
        '经过多层校验（车辆归属、电量合法性、充电站状态、等候区容量），'
        '将请求加入共享等候区，同时尝试调度服务进行空闲桩匹配。'
        '图3-1展示了完整的顺序图交互过程。',
        3, 2)

    insert_image(new_doc, os.path.join(IMG_DIR, 'uc01_submit_request.png'), width_inches=5.5)
    img_caption(new_doc, '图3-1 UC_01 提交充电请求顺序图')

    operation_spec(new_doc, [
        ['submitRequest', 'owner, vehicleId, type, kwh', 'ChargingRequest', '车主提交充电请求'],
        ['processNewRequest', 'request', 'String("QUEUED")', '调度服务处理新请求'],
        ['checkStationEnabled', '无', 'boolean', '检查充电站是否已启用'],
        ['checkMaxSlots', 'type', 'boolean', '检查排队人数是否超限'],
        ['enterSharedWaiting', 'request', 'QueueEntry', '请求进入共享等候区'],
        ['tryScheduleFromShared', 'type', '无', '尝试从等候区调度到空闲桩'],
        ['findAvailablePile', 'type', 'ChargingPile/null', '查找空闲充电桩'],
        ['assignToPile', 'request, pile', 'PileQueue', '将请求分配到桩队列'],
        ['pushAllPiles', 'piles', '无', 'WebSocket推送桩状态更新'],
        ['saveRequest', 'request', 'ChargingRequest', '持久化保存请求'],
    ], 3, 3)

    # ================================================================
    # UC_02 校验请求有效性
    # ================================================================
    add_heading(new_doc, '用例：UC_02 校验请求有效性', level=2)
    known_conditions(new_doc, [
        ['系统', '请求数据', '已接收到提交的充电请求数据'],
        ['车辆', '归属校验', '车辆需属于当前登录车主'],
        ['充电站', '全局状态', '需为已启用'],
        ['等候区', '容量', '当前排队数需小于上限'],
        ['账单', '车主欠费状态', '无未支付账单'],
    ], 3, 1)

    object_design_text(new_doc,
        '系统对车主提交的充电请求进行三层校验：第一层参数完整性校验（车辆ID、充电类型、电量），'
        '第二层业务规则校验（防止重复提交、检查未支付账单），'
        '第三层设备可用性校验（充电站是否启用、等候区是否满、是否有可用桩）。'
        '任一校验失败则立即返回具体错误码。',
        3, 2)

    add_p(new_doc, '图3-2 UC_02 校验请求有效性流程说明（无顺序图，以文字描述代替）', bold=True, size=10,
          alignment=WD_ALIGN_PARAGRAPH.CENTER, space_after=12)

    operation_spec(new_doc, [
        ['validateIntegrity', 'vehicleId, type, kwh', 'boolean', '校验参数完整性'],
        ['checkVehicleOwnership', 'vehicleId, owner', 'boolean', '校验车辆归属'],
        ['checkChargingType', 'type', 'boolean', '校验充电类型是否合法'],
        ['checkEnergyRange', 'kwh', 'boolean', '校验电量是否在合理范围'],
        ['checkDuplicateRequest', 'vehicleId', 'boolean', '检查是否重复提交'],
        ['checkUnpaidBills', 'owner', 'boolean', '检查是否有未支付账单'],
        ['checkStationEnabled', '无', 'boolean', '检查充电站是否启用'],
        ['checkWaitingCapacity', 'type', 'boolean', '检查等候区容量'],
        ['checkAvailablePiles', '无', 'boolean', '检查是否有可用充电桩'],
    ], 3, 3)

    # ================================================================
    # UC_03 排队等候
    # ================================================================
    add_heading(new_doc, '用例：UC_03 排队等候', level=2)
    known_conditions(new_doc, [
        ['充电请求', '校验状态', '已通过三层校验'],
        ['共享等候区', '容量', '未满（已用容量<上限）'],
        ['调度算法', '模式', '最小总完成时间+FIFO'],
        ['定时任务', '扫描周期', '10秒'],
    ], 3, 1)

    object_design_text(new_doc,
        '校验通过的充电请求进入共享等候区（SharedWaitingArea），系统为请求分配全局排队编号。'
        '调度服务周期性扫描等候区，按照FIFO原则分配空闲充电桩。'
        '请求支持超时自动取消机制，超过30分钟未分配则标记为TIMEOUT。',
        3, 2)

    add_p(new_doc, '图3-3 UC_03 排队等候流程说明', bold=True, size=10,
          alignment=WD_ALIGN_PARAGRAPH.CENTER, space_after=12)

    operation_spec(new_doc, [
        ['enterWaitingArea', 'request', 'QueueEntry', '请求进入等候区，分配编号'],
        ['enqueueByType', 'request', '无', '按充电类型加入对应队列'],
        ['scanNextDispatch', '无', '无', '调度服务周期扫描空闲桩'],
        ['dequeueByFIFO', 'type', 'ChargingRequest/null', '按FIFO取出队首请求'],
        ['checkPileTypeMatch', 'request, pile', 'boolean', '检查桩类型与请求匹配'],
        ['assignToPile', 'request, pile', 'PileQueue', '分配请求到桩'],
        ['checkTimeout', 'request', 'boolean', '检查请求是否超时'],
        ['cancelByTimeout', 'request', '无', '超时自动取消'],
    ], 3, 3)

    # ================================================================
    # UC_04 分配充电桩
    # ================================================================
    add_heading(new_doc, '用例：UC_04 分配充电桩', level=2)
    known_conditions(new_doc, [
        ['充电站', '快充桩数量', '3'],
        ['充电站', '慢充桩数量', '2'],
        ['共享等候区', '等待请求', '若干（按FIFO排列）'],
        ['快充桩F02', '当前状态', '刚释放（AVAILABLE）'],
        ['调度算法', '模式', '最小总完成时间'],
    ], 3, 1)

    object_design_text(new_doc,
        '当充电桩释放空闲时，触发分配流程。调度服务先检查该桩的独立队列是否有等待请求（LIFO），'
        '若无则从共享等候区按FIFO取出请求。分配成功后更新桩状态为OCCUPIED，'
        '通知车主到场。',
        3, 2)

    insert_image(new_doc, os.path.join(IMG_DIR, 'uc04_schedule_assign.png'), width_inches=5.5)
    img_caption(new_doc, '图3-4 UC_04 分配充电桩顺序图')

    operation_spec(new_doc, [
        ['triggerNextAssignment', 'freedPile', '无', '桩空闲时触发调度'],
        ['serveFromPileQueue', 'pileId', 'QueueEntry/null', '从本桩队列取出等待者'],
        ['serveFromSharedWaiting', 'type', 'ChargingRequest/null', '从共享等候区取请求'],
        ['markCalled', 'request, pile', '无', '标记请求为已呼叫'],
        ['markOccupied', 'pileId', '无', '标记桩为占用'],
        ['calculateMinFinishTime', 'requests, piles', 'assignment[]', '最小总完成时间算法'],
        ['assignToPile', 'request, pile', 'PileQueue', '将请求加入桩队列'],
        ['notifyOwner', 'request', '无', '通知车主已分配'],
    ], 3, 3)

    # ================================================================
    # UC_05 车主到场
    # ================================================================
    add_heading(new_doc, '用例：UC_05 车主到场', level=2)
    known_conditions(new_doc, [
        ['充电请求', '状态', 'ASSIGNED（已分配）'],
        ['充电桩', '状态', 'OCCUPIED（等待车主）'],
        ['车主', '身份', '已登录，为该请求提交者'],
        ['到场时限', '配置值', '15分钟'],
    ], 3, 1)

    object_design_text(new_doc,
        '车主收到分配通知后前往指定充电桩，在系统中点击"我已到场"或扫描桩二维码确认到场。'
        '系统校验请求状态为ASSIGNED，确认二维码与分配桩一致，'
        '标记到场后启动充电准备流程。若超时未到场（15分钟），系统自动释放桩。',
        3, 2)

    add_p(new_doc, '图3-5 UC_05 车主到场流程说明', bold=True, size=10,
          alignment=WD_ALIGN_PARAGRAPH.CENTER, space_after=12)

    operation_spec(new_doc, [
        ['confirmArrival', 'requestId, pileId', 'boolean', '车主确认到场'],
        ['validateAssignment', 'requestId, owner', 'boolean', '验证请求属于该车主'],
        ['validatePileMatch', 'requestId, pileId', 'boolean', '验证桩与分配一致'],
        ['updateRequestStatus', 'requestId, IN_PROGRESS', '无', '更新请求状态'],
        ['startArrivalTimer', 'requestId', '无', '启动到场计时'],
        ['checkArrivalTimeout', 'requestId', 'boolean', '检查是否超时'],
        ['releasePile', 'pileId', '无', '超时释放充电桩'],
    ], 3, 3)

    # ================================================================
    # UC_06 开始充电
    # ================================================================
    add_heading(new_doc, '用例：UC_06 开始充电', level=2)
    known_conditions(new_doc, [
        ['充电请求', '状态', 'IN_PROGRESS（已呼叫待入场）'],
        ['充电请求', '分配桩', '快充桩F01'],
        ['充电桩F01', '状态', 'OCCUPIED（等待车主扫码）'],
        ['车主', '身份', '已登录，该请求的提交者'],
        ['到场时限', '配置值', '15分钟'],
    ], 3, 1)

    object_design_text(new_doc,
        '车主到场确认后，通过扫码或点击"开始充电"启动充电会话。'
        '系统校验请求和桩状态，创建ChargingSession记录开始时间，'
        '按桩类型确定充电功率。随后通过WebSocket推送充电开始消息。',
        3, 2)

    insert_image(new_doc, os.path.join(IMG_DIR, 'uc06_start_session.png'), width_inches=5.5)
    img_caption(new_doc, '图3-6 UC_06 开始充电顺序图')

    operation_spec(new_doc, [
        ['startCharging', 'requestId', 'ChargingSession', '开始充电'],
        ['validateRequest', 'requestId, owner', 'boolean', '验证请求属于该车主'],
        ['createSession', 'request, pile', 'ChargingSession', '创建充电会话'],
        ['updatePileStatus', 'pileId, OCCUPIED', '无', '更新桩状态'],
        ['updateRequestStatus', 'requestId, CHARGING', '无', '更新请求状态'],
        ['initSessionTimer', 'sessionId', '无', '初始化会话计时器'],
        ['applyChargingRate', 'pile', 'double', '确定充电功率'],
        ['pushSessionUpdate', 'session', '无', 'WebSocket推送'],
        ['saveSession', 'session', 'ChargingSession', '持久化保存'],
    ], 3, 3)

    # ================================================================
    # UC_07 结束充电
    # ================================================================
    add_heading(new_doc, '用例：UC_07 结束充电', level=2)
    known_conditions(new_doc, [
        ['充电会话', '状态', 'CHARGING（充电中）'],
        ['充电桩', '状态', 'OCCUPIED'],
        ['系统', '结束方式', '车主主动结束 / 故障中断'],
    ], 3, 1)

    object_design_text(new_doc,
        '充电结束有两种触发方式：车主主动点击"结束充电"或系统检测到故障中断。'
        '系统结算已充电量和充电时长，触发账单生成流程。'
        '释放充电桩并更新相关状态。',
        3, 2)

    add_p(new_doc, '图3-7 UC_07 结束充电流程说明', bold=True, size=10,
          alignment=WD_ALIGN_PARAGRAPH.CENTER, space_after=12)

    operation_spec(new_doc, [
        ['stopCharging', 'sessionId', 'ChargingSession', '车主主动结束充电'],
        ['interruptCharging', 'pileId, reason', 'ChargingSession', '故障中断充电'],
        ['calculateEnergy', 'sessionId', 'double', '结算已充电量'],
        ['calculateDuration', 'sessionId', 'long', '计算充电时长'],
        ['updateSessionStatus', 'sessionId, COMPLETED', '无', '更新会话状态'],
        ['releasePile', 'pileId', '无', '释放充电桩'],
        ['triggerBilling', 'sessionId', '无', '触发账单生成'],
        ['pushCompletion', 'session', '无', '推送结束通知'],
    ], 3, 3)

    # ================================================================
    # UC_08 支付结算
    # ================================================================
    add_heading(new_doc, '用例：UC_08 支付结算', level=2)
    known_conditions(new_doc, [
        ['充电会话', '状态', 'COMPLETED（已完成）'],
        ['充电会话', '消耗电量', '45.5 kWh'],
        ['充电会话', '充电时长', '92分钟（快充）'],
        ['充电时段', '覆盖', '峰时段+平时段'],
        ['账单', '状态', 'UNPAID（未支付）'],
        ['电价配置', '峰/平/谷', '1.0/0.7/0.4 元/kWh'],
    ], 3, 1)

    object_design_text(new_doc,
        '充电完成后系统自动生成账单，包含充电费（分时电价）、服务费、超时停车费。'
        '车主查看账单详情后确认支付，系统处理支付流水并更新账单状态。',
        3, 2)

    insert_image(new_doc, os.path.join(IMG_DIR, 'uc08_billing_payment.png'), width_inches=5.5)
    img_caption(new_doc, '图3-8 UC_08 支付结算顺序图')

    operation_spec(new_doc, [
        ['viewBill', 'sessionId', 'Bill', '查看账单详情'],
        ['calculateChargingFee', 'session', 'double', '计算充电费（分时电价）'],
        ['calculateServiceFee', 'kwh', 'double', '计算服务费=kwh×0.8'],
        ['checkOvertimeFee', 'session', 'double', '检查超时停车费'],
        ['calculateTotal', 'session', 'double', '汇总总金额'],
        ['generateBill', 'session', 'Bill', '生成完整账单'],
        ['processPayment', 'billId, amount', 'Bill', '处理支付更新状态'],
        ['sendPaymentReceipt', 'bill', '无', '推送支付成功通知'],
    ], 3, 3)

    # ================================================================
    # UC_09 出具报表
    # ================================================================
    add_heading(new_doc, '用例：UC_09 出具报表', level=2)
    known_conditions(new_doc, [
        ['管理员', '身份', '已登录（admin）'],
        ['充电记录', '数据量', '50+条充电会话'],
        ['故障记录', '数据量', '5条'],
        ['收益记录', '数据范围', '包含各天收入'],
    ], 3, 1)

    object_design_text(new_doc,
        '管理员进入报表管理页面，选择报表类型（日报/周报/月报）和时间范围，'
        '系统从数据库聚合充电量、营收、故障等统计数据，以表格和图表形式展示报表结果。',
        3, 2)

    add_p(new_doc, '图3-9 UC_09 出具报表流程说明', bold=True, size=10,
          alignment=WD_ALIGN_PARAGRAPH.CENTER, space_after=12)

    operation_spec(new_doc, [
        ['viewReport', 'admin, type, dateRange', 'Report', '请求查看报表'],
        ['calculateDailySummary', 'date', 'ReportData', '统计指定日汇总'],
        ['calculateWeeklySummary', 'weekStart, weekEnd', 'ReportData', '统计指定周汇总'],
        ['calculateMonthlySummary', 'year, month', 'ReportData', '统计指定月汇总'],
        ['countChargingSessions', 'dateRange', 'long', '统计充电会话数'],
        ['sumEnergyConsumed', 'dateRange', 'double', '统计总充电量'],
        ['sumRevenue', 'dateRange', 'double', '统计总收入'],
        ['countFaults', 'dateRange', 'long', '统计故障数'],
        ['generateReportHtml', 'reportData', 'String', '生成报表HTML'],
    ], 3, 3)

    # ================================================================
    # UC_10 配置充电桩参数
    # ================================================================
    add_heading(new_doc, '用例：UC_10 配置充电桩参数', level=2)
    known_conditions(new_doc, [
        ['管理员', '身份', '已登录（admin）'],
        ['充电桩', '状态', '已接入系统'],
        ['系统配置', '变更日志', '记录变更人/时间/前后值'],
    ], 3, 1)

    object_design_text(new_doc,
        '管理员进入配置管理页面，可修改充电桩的功率上限、电价方案、'
        '调度参数（超时时限、队列上限）以及充电桩的启停状态。'
        '每次修改需通过参数合法性校验，系统记录完整的变更日志。',
        3, 2)

    add_p(new_doc, '图3-10 UC_10 配置充电桩参数流程说明', bold=True, size=10,
          alignment=WD_ALIGN_PARAGRAPH.CENTER, space_after=12)

    operation_spec(new_doc, [
        ['viewConfig', 'admin, pileId', 'ChargingConfig', '查看充电桩当前配置'],
        ['updatePowerLimit', 'pileId, power', 'boolean', '修改功率上限'],
        ['updatePricingPlan', 'pileId, plan', 'boolean', '修改电价方案'],
        ['updateScheduleParams', 'pileId, params', 'boolean', '修改调度参数'],
        ['updatePileStatus', 'pileId, status', 'boolean', '修改桩启停状态'],
        ['validateConfig', 'config', 'boolean', '校验参数合法性'],
        ['saveConfigLog', 'admin, oldVal, newVal', '无', '记录变更日志'],
    ], 3, 3)

    # ================================================================
    # UC_11 报修与管理
    # ================================================================
    add_heading(new_doc, '用例：UC_11 报修与管理', level=2)
    known_conditions(new_doc, [
        ['充电桩F02', '当前状态', 'OCCUPIED或AVAILABLE'],
        ['车主', '身份', '已登录'],
        ['故障记录', '初始状态', '无'],
        ['管理员', '身份', '已登录（admin）'],
        ['系统配置', '故障确认制', '启用（报→确→驳→解）'],
    ], 3, 1)

    object_design_text(new_doc,
        '车主发现充电桩异常后提交故障报告，系统创建故障记录。'
        '管理员审核后执行确认/驳回操作；确认后充电桩标记为FAULT，'
        '若正在充电则中断会话。维修完成后管理员标记已解决，桩恢复可用。'
        '四步流程：报→确→驳→解。',
        3, 2)

    insert_image(new_doc, os.path.join(IMG_DIR, 'uc11_fault_management.png'), width_inches=5.5)
    img_caption(new_doc, '图3-11 UC_11 报修与管理顺序图')

    operation_spec(new_doc, [
        ['reportFault', 'owner, pileId, desc', 'FaultRecord', '提交故障（状态→PENDING）'],
        ['confirmFault', 'faultId, admin', 'FaultRecord', '确认故障（CONFIRMED，桩→FAULT）'],
        ['rejectFault', 'faultId, admin, reason', 'FaultRecord', '驳回故障（REJECTED）'],
        ['resolveFault', 'faultId, admin', 'FaultRecord', '标记已解决（RESOLVED，桩→AVAILABLE）'],
        ['interruptSession', 'pileId', '无', '如充电中则中断会话'],
        ['notifyOwner', 'faultRecord', '无', '推送处理状态变更'],
        ['saveFaultRecord', 'faultRecord', 'FaultRecord', '持久化保存'],
    ], 3, 3)

    # ================================================================
    # UC_12 出具账单与详单
    # ================================================================
    add_heading(new_doc, '用例：UC_12 出具账单与详单', level=2)
    known_conditions(new_doc, [
        ['充电会话', '状态', 'COMPLETED（已完成）'],
        ['充电数据', '完整性', '充电量/时长/时段完整'],
        ['电价方案', '生效状态', '已配置且生效'],
        ['管理员', '查询权限', '可查看所有账单'],
        ['车主', '查询权限', '仅查看本人账单'],
    ], 3, 1)

    object_design_text(new_doc,
        '充电结束后系统自动触发出账流程。系统计算各时段充电费、服务费、'
        '超时停车费并汇总生成完整账单。同时生成充电详单，包含各时段电量明细。'
        '管理员可查询和导出账单数据，车主可在个人中心查看历史账单。',
        3, 2)

    insert_image(new_doc, os.path.join(IMG_DIR, 'uc12_report_detail.png'), width_inches=5.5)
    img_caption(new_doc, '图3-12 UC_12 出具账单与详单顺序图')

    operation_spec(new_doc, [
        ['autoGenerateBill', 'sessionId', 'Bill', '充电结束自动生成账单'],
        ['calculateChargingFee', 'session', 'double', '分时电价计算充电费'],
        ['calculateServiceFee', 'kwh', 'double', '计算服务费'],
        ['checkOvertimeFee', 'session', 'double', '检查超时停车费'],
        ['generateBillDetails', 'session', 'List<BillItem>', '生成账单明细'],
        ['queryBillsByOwner', 'ownerId', 'List<Bill>', '车主查询本人账单'],
        ['queryBillsByAdmin', 'dateRange', 'List<Bill>', '管理员查询所有账单'],
        ['exportBillsToExcel', 'billIds', 'File', '导出账单到Excel'],
    ], 3, 3)

    # ================================================================
    # 第4章 系统静态结构设计
    # ================================================================
    add_heading(new_doc, '系统静态结构设计', level=1)

    add_heading(new_doc, '系统类图', level=2)
    add_p(new_doc, '系统核心领域模型类图如图4-1所示。'
          '主要实体包括：User、Vehicle、ChargingRequest、ChargingPile、'
          'ChargingSession、Bill、BillItem、FaultRecord、'
          'ParkingOvertimeRecord、QueueEntry、PileQueue、'
          'ChargingConfig、ChargingDetail等。', size=11)
    insert_image(new_doc, os.path.join(IMG_DIR, 'class_diagram.png'), width_inches=5.5)
    img_caption(new_doc, '图4-1 系统类图')

    add_heading(new_doc, '包结构图', level=2)
    add_p(new_doc, '系统包结构如图4-2所示。顶层包为com.bupt.charging，'
          '其下分为：entity、repository、service、controller、'
          'dto、config、scheduler、task、common。', size=11)
    insert_image(new_doc, os.path.join(IMG_DIR, 'package_diagram.png'), width_inches=4.5)
    img_caption(new_doc, '图4-2 包结构图')

    add_heading(new_doc, 'E-R图', level=2)
    add_p(new_doc, '系统E-R图如图4-3所示。核心表包括：charging_request、'
          'charging_pile、charging_session、bill、bill_item、'
          'fault_record、parking_overtime_record、pile_queue、'
          'queue_entry、user、vehicle、charging_config、charging_detail。', size=11)
    insert_image(new_doc, os.path.join(IMG_DIR, 'er_diagram.png'), width_inches=5.5)
    img_caption(new_doc, '图4-3 E-R图')

    # ================================================================
    # 第5章 工作量统计
    # ================================================================
    add_heading(new_doc, '工作量统计', level=1)
    add_p(new_doc, '以下为本次概要设计阶段的工作量统计：', size=11)

    make_table(new_doc,
        ['工作项', '负责人', '工作量（人时）', '备注'],
        [
            ['需求分析与用例建模', '张明', '8', '梳理12个用例，编写用例规约'],
            ['系统架构设计', '张明', '6', '确定MVC三层架构，技术选型'],
            ['界面设计', '李华', '6', '设计车主端和管理员端界面布局'],
            ['动态结构建模（顺序图）', '李华', '10', '绘制6个核心用例顺序图'],
            ['静态结构建模（类图）', '王磊', '8', '领域模型设计与类图绘制'],
            ['包结构设计与E-R图', '王磊', '6', '包划分与数据库关系设计'],
            ['文档撰写与整合', '赵雪', '6', '文档整体撰写、格式统一'],
            ['评审与修改', '全员', '4', '交叉评审，修改完善'],
        ],
        col_widths=[2.0, 1.2, 1.2, 2.5]
    )
    add_p(new_doc, '', space_after=4)
    add_p(new_doc, '合计工作量：54人时', bold=True, size=11, space_before=6)

    # ================================================================
    # SAVE
    # ================================================================
    os.makedirs(os.path.dirname(OUTPUT), exist_ok=True)
    new_doc.save(OUTPUT)
    print(f"✅ 概要设计文档已生成: {OUTPUT}")
    print(f"   文件大小: {os.path.getsize(OUTPUT) / 1024:.1f} KB")


if __name__ == '__main__':
    main()
