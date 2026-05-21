const fs = require("fs");
const {
  Document, Packer, Paragraph, TextRun, Table, TableRow, TableCell,
  Header, Footer, AlignmentType, LevelFormat,
  TableOfContents, HeadingLevel, BorderStyle, WidthType, ShadingType,
  PageNumber, PageBreak,
} = require("docx");

// Chinese curly quotes as Unicode escapes (preserved by write_file)
const LQ = "\u201C";
const RQ = "\u201D";

// ============================================================
// 辅助函数
// ============================================================

const HEADER_SHADE = "D5E8F0";
const LIGHT_GRAY   = "F2F2F2";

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
function p(text, opts) {
  opts = opts || {};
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
function numbered(text, ref, level) {
  ref = ref || "numbers"; level = level || 0;
  return new Paragraph({ numbering: { reference: ref, level: level }, spacing: { after: 60 },
    children: [new TextRun({ text, size: 24 })] });
}
function makeTable(headers, rows, colWidths) {
  var headerRow = new TableRow({
    children: headers.map(function(h, i) {
      return new TableCell({
        width: colWidths ? { size: colWidths[i], type: WidthType.DXA } : undefined,
        shading: { type: ShadingType.CLEAR, fill: HEADER_SHADE },
        children: [new Paragraph({ alignment: AlignmentType.CENTER,
          children: [new TextRun({ text: h, bold: true, size: 22, color: "000000" })] })],
      });
    }),
  });
  var dataRows = rows.map(function(row, ri) {
    return new TableRow({
      children: row.map(function(cell, ci) {
        return new TableCell({
          width: colWidths ? { size: colWidths[ci], type: WidthType.DXA } : undefined,
          shading: ri % 2 === 1 ? { type: ShadingType.CLEAR, fill: LIGHT_GRAY } : undefined,
          children: [new Paragraph({ children: [new TextRun({ text: String(cell), size: 20 })] })],
        });
      }),
    });
  });
  return new Table({ rows: [headerRow].concat(dataRows), width: { size: 100, type: WidthType.PERCENTAGE } });
}
function tableSpacer() { return new Paragraph({ spacing: { after: 120 }, children: [] }); }

// ============================================================
// 文档内容
// ============================================================
var children = [];

// 目录
children.push(new Paragraph({ heading: HeadingLevel.HEADING_1,
  children: [new TextRun({ text: "\u76EE\u5F55", bold: true, size: 32 })],
  pageBreakBefore: true }));
children.push(new TableOfContents("Table of Contents", { hyperlink: true, headingLevelRange: "1-3" }));

// ========== 第1章 ==========
children.push(h1("\u7B2C1\u7AE0 \u9879\u76EE\u6982\u8FF0"));
children.push(h2("1.1 \u9879\u76EE\u80CC\u666F"));
children.push(p("\u968F\u7740\u65B0\u80FD\u6E90\u6C7D\u8F66\u7684\u666E\u53CA\uFF0C\u6821\u56ED\u5145\u7535\u6869\u7684\u7BA1\u7406\u548C\u8C03\u5EA6\u6210\u4E3A\u5317\u4EAC\u90AE\u7535\u5927\u5B66\uFF08BUPT\uFF09\u6821\u56ED\u7BA1\u7406\u4E2D\u7684\u91CD\u8981\u8BFE\u9898\u3002\u76EE\u524D\u6821\u56ED\u5185\u5145\u7535\u6869\u6570\u91CF\u6709\u9650\uFF0C\u8F66\u4E3B\u7ECF\u5E38\u9762\u4E34" + LQ + "\u627E\u4E0D\u5230\u6869\u3001\u6392\u961F\u957F\u3001\u8BA1\u8D39\u4E0D\u900F\u660E" + RQ + "\u7B49\u95EE\u9898\u3002\u4F20\u7EDF\u7684\u4EBA\u5DE5\u7BA1\u7406\u65B9\u5F0F\u6548\u7387\u4F4E\u4E0B\uFF0C\u65E0\u6CD5\u6EE1\u8DB3\u65E5\u76CA\u589E\u957F\u7684\u5145\u7535\u9700\u6C42\u3002"));
children.push(p("\u672C\u9879\u76EE\u65E8\u5728\u5F00\u53D1\u4E00\u5957\u667A\u80FD\u5316\u5145\u7535\u6869\u8C03\u5EA6\u8BA1\u8D39\u7CFB\u7EDF\uFF0C\u901A\u8FC7\u81EA\u52A8\u5316\u8C03\u5EA6\u7B97\u6CD5\u3001\u5206\u65F6\u8BA1\u8D39\u673A\u5236\u548C\u6545\u969C\u5BB9\u9519\u5904\u7406\uFF0C\u4E3ABUPT\u6821\u56ED\u7535\u52A8\u6C7D\u8F66\u8F66\u4E3B\u63D0\u4F9B\u9AD8\u6548\u3001\u516C\u5E73\u3001\u900F\u660E\u7684\u5145\u7535\u670D\u52A1\u3002\u7CFB\u7EDF\u91C7\u7528Web\u7AEF\u7BA1\u7406\u754C\u9762\uFF0C\u652F\u6301\u8F66\u4E3B\u5728\u7EBF\u63D0\u4EA4\u5145\u7535\u8BF7\u6C42\u3001\u5B9E\u65F6\u67E5\u770B\u6392\u961F\u72B6\u6001\u3001\u8FDC\u7A0B\u7ED3\u675F\u5145\u7535\u3001\u5728\u7EBF\u652F\u4ED8\u7B49\u529F\u80FD\uFF0C\u4E3A\u7BA1\u7406\u5458\u63D0\u4F9B\u76D1\u63A7\u3001\u6545\u969C\u5904\u7406\u3001\u62A5\u8868\u7EDF\u8BA1\u7B49\u5DE5\u5177\u3002"));

children.push(h2("1.2 \u7CFB\u7EDF\u76EE\u6807"));
children.push(p("\u672C\u7CFB\u7EDF\u4E3B\u8981\u8BBE\u8BA1\u76EE\u6807\u5982\u4E0B\uFF1A"));
children.push(bullet("\u81EA\u52A8\u5316\u8C03\u5EA6\uFF1A\u901A\u8FC7\u6700\u5C0F\u603B\u5B8C\u6210\u65F6\u95F4\u7B97\u6CD5\uFF0C\u4E3A\u6BCF\u8F86\u8F66\u5206\u914D\u6700\u4F18\u6869\uFF0C\u6700\u5C0F\u5316\u603B\u5B8C\u6210\u65F6\u95F4"));
children.push(bullet("\u5206\u65F6\u8BA1\u8D39\uFF1A\u5CF0/\u5E73/\u8C37\u5206\u65F6\u7535\u4EF7\uFF08\u5CF01.0\u3001\u5E730.7\u3001\u8C370.4\uFF09\uFF0C\u5F15\u5BFC\u5408\u7406\u5B89\u6392\u5145\u7535\u65F6\u95F4"));
children.push(bullet("\u6545\u969C\u5BB9\u9519\uFF1A\u6545\u969C\u786E\u8BA4\u5236\uFF08\u62A5\u2192\u786E\u2192\u9A73\u2192\u89E3\uFF09\uFF0C\u81EA\u52A8\u4E2D\u65AD\u4F1A\u8BDD\u3001\u8F6C\u79FB\u6392\u961F"));
children.push(bullet("\u6392\u961F\u7BA1\u7406\uFF1A" + LQ + "\u5171\u4EAB\u7B49\u5019\u533A + \u6BCF\u6869\u72EC\u7ACB\u961F\u5217" + RQ + "\u4E24\u7EA7\u67B6\u6784"));
children.push(bullet("\u5230\u573A\u7BA1\u7406\uFF1A30\u5206\u949F\u5230\u573A\u65F6\u9650\uFF0C\u8D85\u65F6\u81EA\u52A8\u53D6\u6D88\u5206\u914D"));
children.push(bullet("\u8D39\u7528\u900F\u660E\uFF1A\u8BE6\u7EC6\u8D26\u5355\u548C\u5145\u7535\u8BE6\u5355\uFF0C\u6BCF\u7B14\u8D39\u7528\u6E05\u6670\u53EF\u67E5"));
children.push(bullet("\u6570\u636E\u9A71\u52A8\uFF1A\u65E5\u62A5/\u5468\u62A5/\u6708\u62A5\u7EDF\u8BA1\uFF0C\u638C\u63E1\u8FD0\u8425\u72B6\u51B5"));

children.push(h2("1.3 \u9002\u7528\u8303\u56F4"));
children.push(p("\u9002\u7528\u573A\u666F\uFF1A\u9AD8\u6821\u6821\u56ED\u5145\u7535\u6869\u8C03\u5EA6\u7BA1\u7406\u3001\u5FEB/\u6162\u5145\u6DF7\u5408\u90E8\u7F72\u3001\u8F66\u4E3B\u81EA\u52A9\u63D0\u4EA4\u534A\u81EA\u52A9\u8FD0\u8425\u3002\u6682\u4E0D\u9002\u7528\u4E8E\u516C\u5171\u5145\u7535\u7AD9\u5F00\u653E\u8FD0\u8425\u3001\u5927\u89C4\u6A21\u57CE\u5E02\u7EA7\u5145\u7535\u7F51\u7EDC\u3002"));

children.push(h2("1.4 \u672F\u8BED\u8868"));
children.push(makeTable(["\u672F\u8BED","\u8BF4\u660E"],[
  ["\u5FEB\u5145(Fast Charging)","\u9AD8\u529F\u7387\u76F4\u6D41\u5145\u7535\uFF0C\u7EA630kWh/h\uFF0C\u9002\u5408\u6025\u7528"],
  ["\u6162\u5145(Slow Charging)","\u6807\u51C6\u4EA4\u6D41\u5145\u7535\uFF0C\u7EA610kWh/h\uFF0C\u9002\u5408\u957F\u65F6\u95F4\u505C\u653E"],
  ["\u5171\u4EAB\u7B49\u5019\u533A","\u6240\u6709\u5F85\u5206\u914D\u8F66\u8F86\u516C\u5171\u6392\u961F\u533A\u57DF\uFF0CF/T\u7F16\u53F7"],
  ["\u6BCF\u6869\u961F\u5217","\u6BCF\u6869\u72EC\u6709\u6392\u961F\u961F\u5217\uFF0C\u53EF\u914D\u7F6E\u5BB9\u7EB3M\u8F86"],
  ["\u6392\u961F\u53F7F/T","F=\u5FEB\u5145(Fast)\uFF0CT=\u6162\u5145\uFF0C\u6570\u5B57\u4E3A\u4F4D\u7F6E\u5982F3"],
  ["\u5206\u65F6\u7535\u4EF7","\u5CF01.0/\u5E730.7/\u8C370.4\u5143/kWh\uFF0C\u4EE5\u5145\u7535\u5F00\u59CB\u65F6\u95F4\u4E3A\u51C6"],
  ["\u6545\u969C\u786E\u8BA4\u5236","\u62A5(PENDING)\u2192\u786E(CONFIRMED)\u2192\u89E3(RESOLVED)/\u9A73(REJECTED)"],
  ["\u5230\u573A\u65F6\u9650","\u5206\u914D\u540E30\u5206\u949F\u5185\u5230\u573A\uFF0C\u8D85\u65F6\u5931\u6548"],
  ["\u670D\u52A1\u8D39","0.8\u5143/kWh\uFF0C\u56FA\u5B9A\u6536\u53D6"],
  ["\u8D85\u65F6\u505C\u8F66\u8D39","\u5B8C\u6210\u540E\u8D85\u8FC710\u5206\u949F\u7F13\u51B2\uFF0C0.5\u5143/\u5206\u949F"],
  ["\u6700\u5C0F\u603B\u5B8C\u6210\u65F6\u95F4","\u7B97\u6CD5\u6838\u5FC3\uFF1A\u6392\u961F\u7B49\u5019+\u81EA\u8EAB\u5145\u7535\u603B\u65F6\u95F4\u6700\u5C0F"],
  ["\u00A78a\u6279\u91CF\u8C03\u5EA6","\u591A\u7A7A\u95F2\u6869\u8D2A\u5A6A\u5339\u914D"],
  ["\u00A78b\u5168\u91CF\u6279\u91CF","\u6EE1\u5BB9\u91CF\u65F6LPT\u542F\u53D1\u5F0F\u4E00\u6B21\u6027\u5206\u914D"],
],[1800,7200]));children.push(tableSpacer());

// ========== 第2章 ==========
children.push(h1("\u7B2C2\u7AE0 \u9700\u6C42\u5206\u6790"));
children.push(h2("2.1 \u7528\u4F8B\u603B\u89C8"));
children.push(p("\u7CFB\u7EDF\u5B9A\u4E4912\u4E2A\u6838\u5FC3\u7528\u4F8B\uFF0C\u6DB5\u76D6\u8F66\u4E3B\u548C\u7BA1\u7406\u5458\u4E24\u5927\u89D2\u8272\u3002"));
children.push(p("\u89D2\u8272\uFF1A\u8F66\u4E3B(Owner)\u63D0\u4EA4\u8BF7\u6C42/\u7BA1\u7406\u4F1A\u8BDD/\u67E5\u8D26\u5355\uFF1B\u7BA1\u7406\u5458(Admin)\u76D1\u63A7\u8FD0\u8425/\u7BA1\u7406\u6869/\u5904\u7406\u6545\u969C/\u914D\u7F6E\u7CFB\u7EDF\uFF1B\u7CFB\u7EDF(System)\u81EA\u52A8\u8C03\u5EA6/\u5B9A\u65F6\u4EFB\u52A1/WebSocket\u63A8\u9001\u3002"));
children.push(p("\u7528\u4F8B\u6E05\u5355\uFF1A"));
children.push(makeTable(["\u7F16\u53F7","\u7528\u4F8B\u540D\u79F0","\u53C2\u4E0E\u8005","\u4F18\u5148\u7EA7"],[
  ["UC_01","\u63D0\u4EA4\u5145\u7535\u8BF7\u6C42","\u8F66\u4E3B","\u9AD8"],
  ["UC_02","\u6821\u9A8C\u8BF7\u6C42\u6709\u6548\u6027","\u7CFB\u7EDF","\u9AD8"],
  ["UC_03","\u6392\u961F\u7B49\u5019","\u7CFB\u7EDF","\u9AD8"],
  ["UC_04","\u5206\u914D\u5145\u7535\u6869","\u7CFB\u7EDF","\u9AD8"],
  ["UC_05","\u8F66\u4E3B\u5230\u573A","\u8F66\u4E3B/\u7CFB\u7EDF","\u9AD8"],
  ["UC_06","\u5F00\u59CB\u5145\u7535","\u7CFB\u7EDF","\u9AD8"],
  ["UC_07","\u7ED3\u675F\u5145\u7535","\u8F66\u4E3B/\u7CFB\u7EDF","\u9AD8"],
  ["UC_08","\u652F\u4ED8\u7ED3\u7B97","\u8F66\u4E3B","\u9AD8"],
  ["UC_09","\u51FA\u5177\u62A5\u8868","\u7BA1\u7406\u5458","\u4E2D"],
  ["UC_10","\u914D\u7F6E\u6869\u53C2\u6570","\u7BA1\u7406\u5458","\u4E2D"],
  ["UC_11","\u62A5\u4FEE\u4E0E\u7BA1\u7406","\u8F66\u4E3B/\u7BA1\u7406\u5458","\u4E2D"],
  ["UC_12","\u51FA\u5177\u8D26\u5355\u4E0E\u8BE6\u5355","\u8F66\u4E3B/\u7CFB\u7EDF","\u9AD8"],
],[800,2500,2000,800]));children.push(tableSpacer());

// --- UC_01 ---
children.push(h2("2.2 UC_01 \u63D0\u4EA4\u5145\u7535\u8BF7\u6C42"));
children.push(boldP("\u7528\u4F8B\u7F16\u53F7\uFF1A","UC_01"));
children.push(boldP("\u7528\u4F8B\u540D\u79F0\uFF1A","\u63D0\u4EA4\u5145\u7535\u8BF7\u6C42"));
children.push(boldP("\u53C2\u4E0E\u8005\uFF1A","\u8F66\u4E3B(Owner)"));
children.push(boldP("\u524D\u7F6E\u6761\u4EF6\uFF1A","\u8F66\u4E3B\u5DF2\u767B\u5F55\u5E76\u7ED1\u5B9A\u81F3\u5C11\u4E00\u8F86\u8F66\u8F86\uFF1B\u5145\u7535\u7AD9\u5168\u5C40\u542F\u505C\u5F00\u5173\u6253\u5F00"));
children.push(boldP("\u540E\u7F6E\u6761\u4EF6\uFF1A","\u7CFB\u7EDF\u521B\u5EFAContactRequest\u8BB0\u5F55\uFF08\u72B6\u6001PENDING\uFF09\uFF0C\u63D0\u4EA4\u8C03\u5EA6\u6D41\u7A0B"));
children.push(h3("\u6B63\u5E38\u6D41\u7A0B"));
children.push(numbered("\u8F66\u4E3B\u767B\u5F55\u7CFB\u7EDF\uFF0C\u8FDB\u5165\u8F66\u4E3B\u4EEA\u8868\u76D8\u9875\u9762"));
children.push(numbered("\u8F66\u4E3B\u9009\u62E9\u8F66\u724C\u53F7\uFF08\u9009\u62E9\u8981\u5145\u7535\u7684\u8F66\u8F86\uFF09"));
children.push(numbered("\u8F66\u4E3B\u9009\u62E9\u5145\u7535\u6A21\u5F0F\uFF1A\u5FEB\u5145(FAST)\u6216\u6162\u5145(SLOW)"));
children.push(numbered("\u8F66\u4E3B\u586B\u5199\u9884\u671F\u5145\u7535\u91CF(kWh)\uFF0C\u53EF\u9009\u586B"));
children.push(numbered("\u8F66\u4E3B\u70B9\u51FB" + LQ + "\u63D0\u4EA4\u5145\u7535\u8BF7\u6C42" + RQ + "\u6309\u94AE"));
children.push(numbered("\u7CFB\u7EDF\u521B\u5EFACchargingRequest\uFF0C\u72B6\u6001PENDING\uFF0C\u751F\u6210\u8BF7\u6C42\u7F16\u53F7(REQ-YYYYMMDD-NNN)"));
children.push(numbered("\u7CFB\u7EDF\u8C03\u7528SchedulingService.processNewRequest()\u8FDB\u5165\u8C03\u5EA6\u6D41\u7A0B"));
children.push(numbered("\u7CFB\u7EDF\u8FD4\u56DE\u7ED3\u679C\uFF08\u8BF7\u6C42\u7F16\u53F7\u3001\u5F53\u524D\u72B6\u6001\uFF09"));
children.push(h3("\u5F02\u5E38\u6D41\u7A0B"));
children.push(boldP("A1\uFF1A","\u5145\u7535\u7AD9\u5DF2\u6682\u505C\u670D\u52A1"));
children.push(p("\u82E5stationEnabled=false\uFF0C\u7CFB\u7EDF\u629B\u51FA" + LQ + "\u5145\u7535\u7AD9\u5DF2\u6682\u505C\u670D\u52A1\uFF0C\u8BF7\u8054\u7CFB\u7BA1\u7406\u5458" + RQ + "\u5F02\u5E38\u3002"));
children.push(boldP("A2\uFF1A","\u7B49\u5019\u533A\u5DF2\u6EE1"));
children.push(p("\u82E5\u5F53\u524D\u6392\u961F\u603B\u4EBA\u6570\u8FBE\u4E0A\u9650\uFF0C\u7CFB\u7EDF\u629B\u51FA" + LQ + "\u5F53\u524D\u6392\u961F\u5DF2\u6EE1\uFF0C\u8BF7\u7A0D\u540E\u518D\u8BD5" + RQ + "\u5F02\u5E38\u3002"));
children.push(boldP("A3\uFF1A","\u8F66\u8F86\u672A\u7ED1\u5B9A"));
children.push(p("\u8F66\u4E3B\u540D\u4E0B\u65E0\u6709\u6548\u8F66\u8F86\uFF0C\u7CFB\u7EDF\u629B\u51FA" + LQ + "\u8F66\u8F86\u4E0D\u5B58\u5728" + RQ + "\u5F02\u5E38\u3002"));

// --- UC_02 ---
children.push(h2("2.3 UC_02 \u6821\u9A8C\u8BF7\u6C42\u6709\u6548\u6027"));
children.push(boldP("\u7528\u4F8B\u7F16\u53F7\uFF1A","UC_02"));
children.push(boldP("\u53C2\u4E0E\u8005\uFF1A","\u7CFB\u7EDF"));
children.push(boldP("\u524D\u7F6E\u6761\u4EF6\uFF1A","\u8F66\u4E3B\u5DF2\u63D0\u4EA4\u5145\u7535\u8BF7\u6C42"));
children.push(boldP("\u540E\u7F6E\u6761\u4EF6\uFF1A","\u8BF7\u6C42\u9A8C\u8BC1\u901A\u8FC7\u8FDB\u5165\u6392\u961F\uFF0C\u6216\u8FD4\u56DE\u9519\u8BEF"));
children.push(h3("\u6B63\u5E38\u6D41\u7A0B"));
children.push(numbered("\u7CFB\u7EDF\u63A5\u6536\u5145\u7535\u8BF7\u6C42\u63D0\u4EA4"));
children.push(numbered("\u6821\u9A8C\u63D0\u4EA4\u8005\u8EAB\u4EFD\uFF1A\u786E\u8BA4\u4E3A\u8F66\u8F86\u8F66\u4E3B"));
children.push(numbered("\u6821\u9A8C\u5145\u7535\u7AD9\u72B6\u6001\uFF1AstationEnabled==true"));
children.push(numbered("\u6821\u9A8C\u7B49\u5019\u533A\u5BB9\u91CF\uFF1A\u5F53\u524D\u6392\u961F\u603B\u4EBA\u6570<maxAvailableSlots"));
children.push(numbered("\u6821\u9A8C\u8F66\u8F86\u6D3B\u8DC3\u8BF7\u6C42\uFF1A\u540C\u4E00\u8F66\u8F86\u4E0D\u80FD\u6709\u591A\u4E2A\u672A\u5B8C\u6210\u8BF7\u6C42"));
children.push(numbered("\u9A8C\u8BC1\u901A\u8FC7\uFF0C\u8BF7\u6C42\u8FDB\u5165\u8C03\u5EA6\u9636\u6BB5"));
children.push(h3("\u5F02\u5E38\u6D41\u7A0B"));
children.push(boldP("A1\uFF1A","\u8F66\u8F86\u6709\u6D3B\u8DC3\u8BF7\u6C42\u672A\u5B8C\u6210"));
children.push(p("\u540C\u4E00\u8F66\u8F86\u5DF2\u6709QUEUED/ASSIGNED/IN_PROGRESS\u8BF7\u6C42\uFF0C\u62D2\u7EDD\u91CD\u590D\u63D0\u4EA4\u3002"));
children.push(boldP("A2\uFF1A","\u5145\u7535\u7AD9\u6682\u505C\u670D\u52A1"));
children.push(p("stationEnabled=false\u65F6\uFF0C\u6240\u6709\u65B0\u8BF7\u6C42\u88AB\u62D2\u7EDD\u3002"));

// [Remaining content continues below - I'll append it with edit_file]

// --- UC_03 ---
children.push(h2("2.4 UC_03 \u6392\u961F\u7B49\u5019"));
children.push(boldP("\u7528\u4F8B\u7F16\u53F7\uFF1A","UC_03"));
children.push(boldP("\u53C2\u4E0E\u8005\uFF1A","\u7CFB\u7EDF"));
children.push(boldP("\u524D\u7F6E\u6761\u4EF6\uFF1A","\u8BF7\u6C42\u5DF2\u901A\u8FC7\u6709\u6548\u6027\u6821\u9A8C"));
children.push(boldP("\u540E\u7F6E\u6761\u4EF6\uFF1A","\u8BF7\u6C42\u8FDB\u5165\u5171\u4EAB\u7B49\u5019\u533A\uFF0C\u72B6\u6001QUEUED"));
children.push(h3("\u6B63\u5E38\u6D41\u7A0B"));
children.push(numbered("\u7CFB\u7EDF\u786E\u5B9A\u5145\u7535\u6A21\u5F0F(FAST/SLOW)\uFF0C\u51B3\u5B9A\u7F16\u53F7\u524D\u7F00(F/T)"));
children.push(numbered("\u7CFB\u7EDF\u67E5\u8BE2\u540C\u7C7B\u578B\u5F53\u524D\u7B49\u5019\u533A\u4E2D\u7684\u8F66\u8F86\u6570 N"));
children.push(numbered("\u751F\u6210\u6392\u961F\u7F16\u53F7\uFF1A\u524D\u7F00+(N+1)\uFF0C\u5982F3\u3001T1"));
children.push(numbered("\u8BF7\u6C42\u72B6\u6001\u8BBE\u4E3A QUEUED\uFF0C\u5199\u5165queueNumber"));
children.push(numbered("\u8C03\u7528tryScheduleFromShared()\u5C1D\u8BD5\u5206\u914D"));
children.push(numbered("WebSocket\u63A8\u9001\u6392\u961F\u66F4\u65B0(/topic/queue/fast\u6216/topic/queue/slow)"));
children.push(numbered("\u8FD4\u56DE\u6392\u961F\u7F16\u53F7\u548C\u9884\u8BA1\u7B49\u5F85\u65F6\u95F4"));
children.push(h3("\u5F02\u5E38\u6D41\u7A0B"));
children.push(boldP("A1\uFF1A","\u5171\u4EAB\u7B49\u5019\u533A\u5BB9\u91CF\u8FBE\u4E0A\u9650"));
children.push(p("\u5171\u4EAB\u7B49\u5019\u533A\u5BB9\u91CF\u4E3AshardWaitingCapacity(\u9ED8\u8BA420)\uFF0C\u8FBE\u4E0A\u9650\u65F6\u65B0\u8BF7\u6C42\u65E0\u6CD5\u8FDB\u5165\u3002"));
children.push(boldP("A2\uFF1A","\u5206\u914D\u65F6\u65E0\u53EF\u7528\u6869"));
children.push(p("\u82E5\u6240\u6709\u540C\u7C7B\u578B\u6869\u961F\u5217\u5747\u6EE1\uFF0C\u8BF7\u6C42\u4FDD\u6301QUEUED\u72B6\u6001\uFF0C\u7B49\u5F85\u540E\u7EED\u8C03\u5EA6\u3002"));

// --- UC_04 ---
children.push(h2("2.5 UC_04 \u5206\u914D\u5145\u7535\u6869"));
children.push(boldP("\u7528\u4F8B\u7F16\u53F7\uFF1A","UC_04"));
children.push(boldP("\u53C2\u4E0E\u8005\uFF1A","\u7CFB\u7EDF"));
children.push(boldP("\u524D\u7F6E\u6761\u4EF6\uFF1A","\u5171\u4EAB\u7B49\u5019\u533A\u6709\u5F85\u5206\u914D\u8BF7\u6C42\uFF1B\u5B58\u5728\u7A7A\u4F4D\u540C\u7C7B\u578B\u6869"));
children.push(boldP("\u540E\u7F6E\u6761\u4EF6\uFF1A","\u8BF7\u6C42\u5206\u914D\u5230\u6869\uFF08\u76F4\u63A5\u5145\u7535\u6216\u52A0\u5165\u6869\u961F\u5217\uFF09"));
children.push(h3("\u6B63\u5E38\u6D41\u7A0B"));
children.push(numbered("\u8C03\u5EA6\u7B97\u6CD5\u89E6\u53D1\uFF08\u65B0\u8BF7\u6C42\u5230\u8FBE\u6216\u6869\u7A7A\u95F2\u65F6\uFF09"));
children.push(numbered("\u4ECE\u5171\u4EAB\u7B49\u5019\u533A\u53D6\u540C\u7C7B\u578B\u961F\u9996\u8F66"));
children.push(numbered("\u904D\u5386\u6240\u6709\u540C\u7C7B\u578B\u6869\uFF0C\u7B5B\u9009AVAILABLE\u6216OCCUPIED\u7684\u5019\u9009\u6869"));
children.push(numbered("\u5BF9\u6BCF\u4E2A\u5019\u9009\u6869\u8BA1\u7B97\u603B\u5B8C\u6210\u65F6\u95F4\uFF1A\u7B49\u5019\u65F6\u95F4 + \u5145\u7535\u65F6\u95F4"));
children.push(numbered("\u9009\u62E9\u603B\u5B8C\u6210\u65F6\u95F4\u6700\u5C0F\u7684\u6869"));
children.push(numbered("\u82E5\u6869\u72B6\u6001AVAILABLE\u4E14\u6869\u961F\u5217\u4E2D\u6B64\u8F66\u4E3A\u961F\u9996\uFF0C\u76F4\u63A5\u5206\u914D\u5E76\u901A\u77E5\u8F66\u4E3B\u5230\u573A"));
children.push(numbered("\u82E5\u6869OCCUPIED\uFF0C\u5C06\u8BF7\u6C42\u52A0\u5165\u8BE5\u6869\u7684\u6BCF\u6869\u961F\u5217"));
children.push(numbered("\u72B6\u6001\u8BBE\u4E3AASSIGNED\uFF08\u7B49\u5F85\u5230\u573A\uFF09\u6216\u4FDD\u6301QUEUED\uFF08\u6869\u961F\u5217\u4E2D\u7B49\u5F85\uFF09"));
children.push(numbered("WebSocket\u63A8\u9001\u6869\u72B6\u6001\u548C\u961F\u5217\u53D8\u5316"));
children.push(h3("\u5F02\u5E38\u6D41\u7A0B"));
children.push(boldP("A1\uFF1A","\u6240\u6709\u6869\u961F\u5217\u5747\u6EE1"));
children.push(p("\u8BF7\u6C42\u4FDD\u6301\u5728\u5171\u4EAB\u7B49\u5019\u533A\uFF0C\u7B49\u5F85\u540E\u7EED\u89E6\u53D1\u8C03\u5EA6\u3002"));
children.push(boldP("A2\uFF1A","\u00A78a\u6279\u91CF\u8C03\u5EA6"));
children.push(p("\u82E5\u540C\u7C7B\u578B\u7A7A\u95F2\u6869\u22652\u4E14batchSchedulingEnabled\u5F00\u542F\uFF0C\u8FDB\u5165\u00A78a\u6279\u91CF\u6A21\u5F0F\u3002"));

// --- UC_05 ---
children.push(h2("2.6 UC_05 \u8F66\u4E3B\u5230\u573A"));
children.push(boldP("\u7528\u4F8B\u7F16\u53F7\uFF1A","UC_05"));
children.push(boldP("\u53C2\u4E0E\u8005\uFF1A","\u8F66\u4E3B/\u7CFB\u7EDF"));
children.push(boldP("\u524D\u7F6E\u6761\u4EF6\uFF1A","\u8BF7\u6C42\u5DF2\u5206\u914D\u6869(ASSIGNED)\uFF0C\u8F66\u4E3B\u5DF2\u88AB\u901A\u77E5"));
children.push(boldP("\u540E\u7F6E\u6761\u4EF6\uFF1A","\u8F66\u4E3B\u786E\u8BA4\u5230\u573A\uFF0C\u521B\u5EFA\u4F1A\u8BDD\u5F00\u59CB\u5145\u7535"));
children.push(h3("\u6B63\u5E38\u6D41\u7A0B"));
children.push(numbered("\u8F66\u4E3B\u6536\u5230\u5206\u914D\u901A\u77E5\uFF08\u663E\u793A\u6869\u53F7\u548C\u4F4D\u7F6E\uFF09"));
children.push(numbered("\u8F66\u4E3B\u572830\u5206\u949F\u5185\u5230\u8FBE\u6307\u5B9A\u6869"));
children.push(numbered("\u8F66\u4E3B\u901A\u8FC7\u9875\u9762\u70B9\u51FB" + LQ + "\u5230\u573A\u7B7E\u5230" + RQ + "\u786E\u8BA4"));
children.push(numbered("\u7CFB\u7EDF\u8C03\u7528SessionService.startCharging()"));
children.push(numbered("\u521B\u5EFACchargingSession\uFF0C\u72B6\u6001CHARGING\uFF0C\u8BB0\u5F55startTime"));
children.push(numbered("\u8BF7\u6C42\u72B6\u6001ASSIGNED\u2192IN_PROGRESS"));
children.push(numbered("\u8BA1\u7B97estimatedEndTime\uFF08\u9632\u8FC7\u5145\u4FDD\u62A4\uFF09"));
children.push(numbered("WebSocket\u63A8\u9001\u4F1A\u8BDD\u521B\u5EFA\u4E8B\u4EF6"));
children.push(h3("\u5F02\u5E38\u6D41\u7A0B"));
children.push(boldP("A1\uFF1A","\u5230\u573A\u8D85\u65F6(ArrivalTimeoutTask)"));
children.push(p("\u5B9A\u65F6\u4EFB\u52A1\u626B\u63CFASSIGNED\u8BF7\u6C42\uFF0C\u8D85\u8FC7arrivalDeadlineMinutes(\u9ED8\u8BA430\u5206)\u81EA\u52A8\u53D6\u6D88\u5206\u914D\uFF0C\u6869\u8BBEAvailable\uFF0C\u8BF7\u6C42TIMEOUT\u3002"));
children.push(boldP("A2\uFF1A","\u6869\u6545\u969C\u65E0\u6CD5\u5145\u7535"));
children.push(p("\u5230\u573A\u65F6\u6869\u72B6\u6001FAULT\uFF0C\u7CFB\u7EDF\u62D2\u7EDD\u521B\u5EFA\u4F1A\u8BDD\uFF0C\u63D0\u793A\u8054\u7CFB\u7BA1\u7406\u5458\u3002"));

// --- UC_06 ---
children.push(h2("2.7 UC_06 \u5F00\u59CB\u5145\u7535"));
children.push(boldP("\u7528\u4F8B\u7F16\u53F7\uFF1A","UC_06"));
children.push(boldP("\u53C2\u4E0E\u8005\uFF1A","\u7CFB\u7EDF"));
children.push(boldP("\u524D\u7F6E\u6761\u4EF6\uFF1A","\u8F66\u4E3B\u5DF2\u5230\u573A\u786E\u8BA4\uFF0C\u6869\u53EF\u7528"));
children.push(boldP("\u540E\u7F6E\u6761\u4EF6\uFF1A","\u4F1A\u8BDD\u521B\u5EFA\u6210\u529F\uFF0C\u5F00\u59CB\u8BA1\u8D39\u548C\u5B9E\u65F6\u76D1\u63A7"));
children.push(h3("\u6B63\u5E38\u6D41\u7A0B"));
children.push(numbered("\u786E\u8BA4\u6869\u72B6\u6001\u6B63\u5E38(\u975EFAULT/MAINTENANCE)"));
children.push(numbered("\u521B\u5EFACchargingSession\uFF1A\u8BBE\u7F6Epile\u3001request\u3001vehicle\u3001startTime=now"));
children.push(numbered("\u751F\u6210sessionNumber(SES-YYYYMMDD-NNN)"));
children.push(numbered("\u8BA1\u7B97\u9884\u8BA1\u7ED3\u675F\u65F6\u95F4\uFF1A\u5FEB\u514530kWh/h\uFF0C\u6162\u514510kWh/h"));
children.push(numbered("\u8BBE\u7F6E\u4F1A\u8BDD\u72B6\u6001CHARGING"));
children.push(numbered("\u66F4\u65B0\u6869\u7D2F\u8BA1\u7EDF\u8BA1\uFF1AcumulativeChargeCount++"));
children.push(numbered("WebSocket\u63A8\u9001\u4F1A\u8BDD\u901A\u77E5"));
children.push(h3("\u5F02\u5E38\u6D41\u7A0B"));
children.push(boldP("A1\uFF1A","\u6869\u72B6\u6001\u5F02\u5E38"));
children.push(p("\u6869\u72B6\u6001FAULT\u6216MAINTENANCE\uFF0C\u62D2\u7EDD\u521B\u5EFA\u4F1A\u8BDD\u3002"));
children.push(boldP("A2\uFF1A","\u4F1A\u8BDD\u521B\u5EFA\u5931\u8D25"));
children.push(p("request_id\u5DF2\u88AB\u4F7F\u7528(\u552F\u4E00\u7EA6\u675F\u51B2\u7A81)\uFF0C\u56DE\u6EDA\u4E8B\u52A1\u3002"));

// --- UC_07 ---
children.push(h2("2.8 UC_07 \u7ED3\u675F\u5145\u7535"));
children.push(boldP("\u7528\u4F8B\u7F16\u53F7\uFF1A","UC_07"));
children.push(boldP("\u53C2\u4E0E\u8005\uFF1A","\u8F66\u4E3B/\u7CFB\u7EDF"));
children.push(boldP("\u524D\u7F6E\u6761\u4EF6\uFF1A","\u4F1A\u8BDD\u6B63\u5728\u8FDB\u884C\u4E2D(CHARGING)"));
children.push(boldP("\u540E\u7F6E\u6761\u4EF6\uFF1A","\u4F1A\u8BDD\u7ED3\u675F\uFF0C\u751F\u6210\u8D26\u5355\uFF0C\u6869\u91CA\u653E"));
children.push(h3("\u6B63\u5E38\u6D41\u7A0B"));
children.push(numbered("\u7ED3\u675F\u89E6\u53D1\uFF08\u8F66\u4E3B\u4E3B\u52A8/\u81EA\u52A8\u5B8C\u6210/\u7CFB\u7EDF\u5F3A\u5236\uFF09"));
children.push(numbered("\u8BB0\u5F55endTime=now"));
children.push(numbered("\u8BA1\u7B97actualDurationMinutes\u548CenergyConsumed"));
children.push(numbered("\u4F1A\u8BDD\u72B6\u6001\u8BBE\u4E3ACOMPLETED"));
children.push(numbered("\u8C03\u7528BillingService.generateBill()\u751F\u6210\u8D26\u5355"));
children.push(numbered("\u8C03\u7528OvertimeService.recordExpectedLeave()\u8BB0\u5F55\u5E94\u79BB\u573A\u65F6\u95F4"));
children.push(numbered("\u6869\u72B6\u6001\u8BBE\u4E3AAVAILABLE"));
children.push(numbered("WebSocket\u63A8\u9001\u72B6\u6001\u66F4\u65B0"));
children.push(numbered("\u89E6\u53D1\u4E0B\u4E00\u8F6E\u8C03\u5EA6(triggerNextAssignment())"));
children.push(h3("\u5F02\u5E38\u6D41\u7A0B"));
children.push(boldP("A1\uFF1A","\u6545\u969C\u4E2D\u65AD"));
children.push(p("\u4F1A\u8BDD\u72B6\u6001\u8BBE\u4E3AFAULT_INTERRUPTED\uFF0C\u82E5faultFreeCharging=true\u5219\u8D26\u5355\u5F52\u96F6\u3002"));
children.push(boldP("A2\uFF1A","\u8D85\u65F6\u81EA\u52A8\u7ED3\u675F"));
children.push(p("\u8D85\u8FC7maxChargingMinutes\uFF0C\u7CFB\u7EDF\u81EA\u52A8\u7ED3\u675F\u3002"));

// --- UC_08 ---
children.push(h2("2.9 UC_08 \u652F\u4ED8\u7ED3\u7B97"));
children.push(boldP("\u7528\u4F8B\u7F16\u53F7\uFF1A","UC_08"));
children.push(boldP("\u53C2\u4E0E\u8005\uFF1A","\u8F66\u4E3B"));
children.push(boldP("\u524D\u7F6E\u6761\u4EF6\uFF1A","\u4F1A\u8BDD\u5DF2\u7ED3\u675F\uFF0C\u8D26\u5355\u5DF2\u751F\u6210(UNPAID)"));
children.push(boldP("\u540E\u7F6E\u6761\u4EF6\uFF1A","\u8D26\u5355PAID\uFF0C\u8BB0\u5F55\u652F\u4ED8\u65F6\u95F4"));
children.push(h3("\u6B63\u5E38\u6D41\u7A0B"));
children.push(numbered("\u8F66\u4E3B\u8FDB\u5165\u8D26\u5355\u5217\u8868\u9875\u9762"));
children.push(numbered("\u9009\u62E9\u5F85\u652F\u4ED8\u8D26\u5355"));
children.push(numbered("\u7CFB\u7EDF\u663E\u793A\u8D26\u5355\u8BE6\u60C5\uFF1A\u7F16\u53F7\u3001\u5145\u7535\u8D39\u3001\u670D\u52A1\u8D39\u3001\u8D85\u65F6\u8D39\u3001\u5408\u8BA1"));
children.push(numbered("\u8F66\u4E3B\u70B9\u51FB" + LQ + "\u652F\u4ED8" + RQ + "\u6309\u94AE"));
children.push(numbered("\u7CFB\u7EDF\u66F4\u65B0\u8D26\u5355PAID\uFF0C\u8BB0\u5F55paidAt"));
children.push(h3("\u5F02\u5E38\u6D41\u7A0B"));
children.push(boldP("A1\uFF1A","\u8D26\u5355\u5DF2\u652F\u4ED8"));
children.push(p("\u7CFB\u7EDF\u629B\u51FA" + LQ + "\u8D26\u5355\u5DF2\u652F\u4ED8\uFF0C\u65E0\u9700\u91CD\u590D\u652F\u4ED8" + RQ + "\u5F02\u5E38\u3002"));
children.push(boldP("A2\uFF1A","\u8D26\u5355\u4E0D\u5B58\u5728"));
children.push(p("\u7CFB\u7EDF\u629B\u51FA" + LQ + "\u8D26\u5355\u4E0D\u5B58\u5728" + RQ + "\u5F02\u5E38\u3002"));

// --- UC_09 ---
children.push(h2("2.10 UC_09 \u51FA\u5177\u62A5\u8868"));
children.push(boldP("\u7528\u4F8B\u7F16\u53F7\uFF1A","UC_09"));
children.push(boldP("\u53C2\u4E0E\u8005\uFF1A","\u7BA1\u7406\u5458"));
children.push(boldP("\u524D\u7F6E\u6761\u4EF6\uFF1A","\u7BA1\u7406\u5458\u5DF2\u767B\u5F55\uFF0C\u6570\u636E\u5E93\u6709\u5145\u7535\u8BB0\u5F55"));
children.push(boldP("\u540E\u7F6E\u6761\u4EF6\uFF1A","\u751F\u6210\u5E76\u5C55\u793A\u62A5\u8868\u6570\u636E"));
children.push(h3("\u6B63\u5E38\u6D41\u7A0B"));
children.push(numbered("\u7BA1\u7406\u5458\u8FDB\u5165\u62A5\u8868\u9875\u9762\uFF0C\u9009\u62E9\u7C7B\u578B(\u65E5/\u5468/\u6708)"));
children.push(numbered("\u9009\u62E9\u7EDF\u8BA1\u65F6\u95F4\u8303\u56F4"));
children.push(numbered("\u7CFB\u7EDF\u67E5\u8BE2\u8BB0\u5F55\u5E76\u7EDF\u8BA1\uFF1A\u5145\u7535\u6B21\u6570/\u7535\u91CF/\u65F6\u957F/\u8D39\u7528/\u670D\u52A1\u8D39/\u8D85\u65F6\u8D39/\u5FEB\u6162\u5145\u5206\u5E03/\u6869\u4F7F\u7528\u7387"));
children.push(numbered("\u4EE5\u8868\u683C\u5F62\u5F0F\u5C55\u793A\u62A5\u8868"));
children.push(h3("\u5F02\u5E38\u6D41\u7A0B"));
children.push(boldP("A1\uFF1A","\u65E0\u6570\u636E"));
children.push(p("\u663E\u793A" + LQ + "\u6240\u9009\u65F6\u95F4\u6BB5\u5185\u6682\u65E0\u6570\u636E" + RQ + "\u3002"));
children.push(boldP("A2\uFF1A","\u65F6\u95F4\u4E0D\u5408\u6CD5"));
children.push(p("\u7ED3\u675F\u65F6\u95F4\u65E9\u4E8E\u5F00\u59CB\u65F6\u95F4\uFF0C\u63D0\u793A\u91CD\u65B0\u9009\u62E9\u3002"));

// --- UC_10 ---
children.push(h2("2.11 UC_10 \u914D\u7F6E\u5145\u7535\u6869\u53C2\u6570"));
children.push(boldP("\u7528\u4F8B\u7F16\u53F7\uFF1A","UC_10"));
children.push(boldP("\u53C2\u4E0E\u8005\uFF1A","\u7BA1\u7406\u5458"));
children.push(boldP("\u524D\u7F6E\u6761\u4EF6\uFF1A","\u7BA1\u7406\u5458\u5DF2\u767B\u5F55"));
children.push(boldP("\u540E\u7F6E\u6761\u4EF6\uFF1A","ChargingConfig\u66F4\u65B0"));
children.push(h3("\u6B63\u5E38\u6D41\u7A0B"));
children.push(numbered("\u7BA1\u7406\u5458\u8FDB\u5165\u914D\u7F6E\u9875\u9762"));
children.push(numbered("\u7CFB\u7EDF\u52A0\u8F7D\u5F53\u524D\u914D\u7F6E"));
children.push(numbered("\u7BA1\u7406\u5458\u4FEE\u6539\u4EE5\u4E0B8\u9879\u53C2\u6570\uFF1AfastPileCount\u3001slowPileCount\u3001sharedWaitingCapacity\u3001maxQueuePerPile\u3001maxAvailableSlots\u3001arrivalDeadlineMinutes\u3001freeLeaveBufferMinutes\u3001maxChargingMinutes"));
children.push(numbered("\u7BA1\u7406\u5458\u5207\u6362\u5F00\u5173\uFF1AstationEnabled\u3001faultFreeCharging\u3001batchSchedulingEnabled\u3001fullBatchEnabled"));
children.push(numbered("\u70B9\u51FB" + LQ + "\u4FDD\u5B58\u914D\u7F6E" + RQ + "\u6309\u94AE"));
children.push(numbered("\u7CFB\u7EDF\u9A8C\u8BC1\u5E76\u66F4\u65B0ChargingConfig"));
children.push(numbered("WebSocket\u63A8\u9001\u914D\u7F6E\u66F4\u65B0"));
children.push(h3("\u5F02\u5E38\u6D41\u7A0B"));
children.push(boldP("A1\uFF1A","\u53C2\u6570\u4E0D\u5408\u6CD5"));
children.push(p("\u5982\u5FEB\u6162\u5145\u6869\u6570\u91CF\u548C<1\uFF0C\u7CFB\u7EDF\u62D2\u7EDD\u4FDD\u5B58\u3002"));
children.push(boldP("A2\uFF1A","\u5BB9\u91CF\u51B2\u7A81"));
children.push(p("\u5982maxQueuePerPile>maxAvailableSlots\uFF0C\u63D0\u793A\u53C2\u6570\u51B2\u7A81\u3002"));

// --- UC_11 ---
children.push(h2("2.12 UC_11 \u62A5\u4FEE\u4E0E\u7BA1\u7406"));
children.push(boldP("\u7528\u4F8B\u7F16\u53F7\uFF1A","UC_11"));
children.push(boldP("\u53C2\u4E0E\u8005\uFF1A","\u8F66\u4E3B/\u7BA1\u7406\u5458"));
children.push(boldP("\u524D\u7F6E\u6761\u4EF6\uFF1A","\u6869\u5B58\u5728\u4E14\u7CFB\u7EDF\u8FD0\u884C\u6B63\u5E38"));
children.push(boldP("\u540E\u7F6E\u6761\u4EF6\uFF1A","\u6545\u969C\u8BB0\u5F55\u66F4\u65B0\uFF0C\u6869\u72B6\u6001\u53EF\u80FD\u53D8\u4E3AFAULT"));
children.push(h3("\u6B63\u5E38\u6D41\u7A0B\uFF08\u62A5\u2192\u786E\u2192\u9A73\u2192\u89E3\uFF09"));
children.push(boldP("\u6B65\u9AA41\u2014\u62A5(PENDING)\uFF1A",""));
children.push(numbered("\u62A5\u544A\u6545\u969C\uFF0C\u521B\u5EFAFaultRecord\uFF0C\u72B6\u6001PENDING\uFF0C\u6869\u4E0D\u53D7\u5F71\u54CD"));
children.push(boldP("\u6B65\u9AA42\u2014\u786E\u8BA4(CONFIRMED)\uFF1A",""));
children.push(numbered("\u7BA1\u7406\u5458\u6838\u5B9E\u5E76\u786E\u8BA4\u6545\u969C"));
children.push(numbered("\u6869\u72B6\u6001\u2192FAULT\uFF0C\u4E2D\u65AD\u6D3B\u8DC3\u4F1A\u8BDD(FAULT_INTERRUPTED)"));
children.push(numbered("\u6869\u961F\u5217\u8F6C\u79FB\u5230\u5171\u4EAB\u7B49\u5019\u533A\u91CD\u65B0\u8C03\u5EA6"));
children.push(boldP("\u6B65\u9AA43\u2014\u9A73\u56DE(REJECTED)\uFF1A",""));
children.push(numbered("\u7BA1\u7406\u5458\u5224\u5B9A\u8BEF\u62A5\uFF0C\u586B\u5199\u539F\u56E0\uFF0C\u72B6\u6001\u2192REJECTED\uFF0C\u6869\u4E0D\u53D7\u5F71\u54CD"));
children.push(boldP("\u6B65\u9AA44\u2014\u89E3\u51B3(RESOLVED)\uFF1A",""));
children.push(numbered("\u7BA1\u7406\u5458\u70B9\u51FB\u89E3\u51B3\uFF0C\u72B6\u6001\u2192RESOLVED\uFF0C\u6869\u2192AVAILABLE"));
children.push(numbered("\u89E6\u53D1\u91CD\u65B0\u8C03\u5EA6"));
children.push(h3("\u5F02\u5E38\u6D41\u7A0B"));
children.push(boldP("A1\uFF1A","\u786E\u8BA4\u5DF2\u89E3\u51B3\u7684\u6545\u969C"));
children.push(p("\u6545\u969C\u72B6\u6001\u5DF2RESOLVED\uFF0C\u7CFB\u7EDF\u629B\u51FA" + LQ + "\u6545\u969C\u5DF2\u89E3\u51B3" + RQ + "\u5F02\u5E38\u3002"));
children.push(boldP("A2\uFF1A","\u91CD\u590D\u4E0A\u62A5"));
children.push(p("\u540C\u4E00\u6869\u53EF\u6709\u591A\u4E2APENDING\u8BB0\u5F55\u3002"));

// --- UC_12 ---
children.push(h2("2.13 UC_12 \u51FA\u5177\u8D26\u5355\u4E0E\u8BE6\u5355"));
children.push(boldP("\u7528\u4F8B\u7F16\u53F7\uFF1A","UC_12"));
children.push(boldP("\u53C2\u4E0E\u8005\uFF1A","\u8F66\u4E3B/\u7CFB\u7EDF"));
children.push(boldP("\u524D\u7F6E\u6761\u4EF6\uFF1A","\u4F1A\u8BDD\u5DF2\u7ED3\u675F\uFF0C\u8D26\u5355\u5DF2\u751F\u6210"));
children.push(boldP("\u540E\u7F6E\u6761\u4EF6\uFF1A","\u8D26\u5355\u548C\u8BE6\u5355\u6570\u636E\u5C55\u793A"));
children.push(h3("\u6B63\u5E38\u6D41\u7A0B"));
children.push(numbered("\u8F66\u4E3B\u8FDB\u5165\u8D26\u5355\u5217\u8868\u9875\u9762"));
children.push(numbered("\u7CFB\u7EDF\u67E5\u8BE2\u8BE5\u8F66\u4E3B\u540D\u4E0B\u6240\u6709\u8D26\u5355(\u6309\u65F6\u95F4\u5012\u5E8F)"));
children.push(numbered("\u70B9\u51FB\u67E5\u770B\u8D26\u5355\u8BE6\u60C5\uFF1A\u7F16\u53F7\u3001\u5145\u7535\u8D39\u3001\u670D\u52A1\u8D39\u3001\u8D85\u65F6\u8D39\u3001\u5408\u8BA1\u3001\u72B6\u6001"));
children.push(numbered("\u53EF\u67E5\u770B\u5145\u7535\u8BE6\u5355\uFF1A\u8BE6\u5355\u7F16\u53F7\u3001\u6869\u7F16\u53F7\u3001\u7535\u91CF\u3001\u65F6\u957F\u3001\u65F6\u95F4\u3001\u8D39\u7528"));
children.push(h3("\u5F02\u5E38\u6D41\u7A0B"));
children.push(boldP("A1\uFF1A","\u8D26\u5355/\u8BE6\u5355\u4E0D\u5B58\u5728"));
children.push(p("\u7CFB\u7EDF\u8FD4\u56DE404\u3002"));
children.push(boldP("A2\uFF1A","\u65E0\u6743\u8BBF\u95EE"));
children.push(p("\u8F66\u4E3B\u53EA\u80FD\u67E5\u770B\u81EA\u5DF1\u540D\u4E0B\u8D26\u5355\u3002"));

// ============ 2.14 \u975E\u529F\u80FD\u9700\u6C42 ============
children.push(h2("2.14 \u975E\u529F\u80FD\u9700\u6C42"));
children.push(h3("2.14.1 \u6027\u80FD\u9700\u6C42"));
children.push(bullet("\u8BF7\u6C42\u63D0\u4EA4\u548C\u8C03\u5EA6\u54CD\u5E94\u65F6\u95F4<2\u79D2"));
children.push(bullet("\u4EEA\u8868\u76D8\u9875\u9762\u52A0\u8F7D\u65F6\u95F4<3\u79D2"));
children.push(bullet("WebSocket\u63A8\u9001\u5EF6\u8FDF<1\u79D2"));
children.push(bullet("\u652F\u630150\u4E2A\u7528\u6237\u540C\u65F6\u5728\u7EBF"));
children.push(bullet("\u6BCF\u5206\u949F\u5904\u7406\u81F3\u5C1120\u4E2A\u8BF7\u6C42"));
children.push(h3("2.14.2 \u5B89\u5168\u9700\u6C42"));
children.push(bullet("BCrypt\u52A0\u5BC6\u5B58\u50A8\u5BC6\u7801"));
children.push(bullet("\u89D2\u8272\u6743\u9650\u5206\u79BB\uFF1AADMIN/OWNER"));
children.push(bullet("API\u7AEF\u70B9\u4EC5\u9650\u8BA4\u8BC1\u7528\u6237"));
children.push(bullet("JPA\u53C2\u6570\u7ED1\u5B9A\u9632SQL\u6CE8\u5165"));
children.push(bullet("Thymeleaf\u9ED8\u8BA4HTML\u8F6C\u4E49\u9632XSS"));
children.push(h3("2.14.3 \u53EF\u7528\u6027\u9700\u6C42"));
children.push(bullet("7x24\u5C0F\u65F6\u8FD0\u884C\uFF0C\u53EF\u901A\u8FC7\u542F\u505C\u5F00\u5173graceful\u5173\u95ED"));
children.push(bullet("H2\u6587\u4EF6\u6570\u636E\u5E93\u4FDD\u7559\u6240\u6709\u6570\u636E"));
children.push(bullet("\u914D\u7F6E\u5373\u65F6\u751F\u6548\uFF0C\u65E0\u9700\u91CD\u542F"));

// ================================================================
// 第3章 系统架构
// ================================================================
children.push(h1("\u7B2C3\u7AE0 \u7CFB\u7EDF\u67B6\u6784"));

children.push(h2("3.1 \u6574\u4F53\u67B6\u6784"));
children.push(p("\u672C\u7CFB\u7EDF\u91C7\u7528\u7ECF\u5178MVC\u4E09\u5C42\u67B6\u6784\uFF1A"));
children.push(p([{text:"Controller\u5C42(\u8868\u73B0\u5C42)",bold:true},{text:"\uFF1A\u5904\u7406HTTP\u8BF7\u6C42\u548C\u54CD\u5E94\uFF0C\u5305\u62EC\u9875\u9762\u63A7\u5236\u5668(\u8FD4\u56DEThymeleaf\u6A21\u677F)\u548CREST API\u63A7\u5236\u5668(\u8FD4\u56DEJSON)\u3002\u7EDF\u4E00\u7ECF\u8FC7Spring Security\u8BA4\u8BC1\u8FC7\u6EE4\u3002"}]));
children.push(p([{text:"Service\u5C42(\u4E1A\u52A1\u903B\u8F91\u5C42)",bold:true},{text:"\uFF1A\u5C01\u88C5\u6838\u5FC3\u4E1A\u52A1\u903B\u8F91\uFF0C\u5305\u62EC\u8C03\u5EA6\u7B97\u6CD5\u3001\u8BA1\u8D39\u5F15\u64CE\u3001\u6392\u961F\u7BA1\u7406\u3001\u6545\u969C\u5904\u7406\u3001\u62A5\u8868\u751F\u6210\u7B49\u3002\u901A\u8FC7\u6784\u9020\u5668\u6CE8\u5165\u534F\u4F5C\u3002"}]));
children.push(p([{text:"Repository\u5C42(\u6570\u636E\u8BBF\u95EE\u5C42)",bold:true},{text:"\uFF1A\u4F7F\u7528Spring Data JPA\u64CD\u4F5CH2\u6570\u636E\u5E93\uFF0C\u63D0\u4F9BCRUD\u548C\u81EA\u5B9A\u4E49\u67E5\u8BE2\u65B9\u6CD5\u3002"}]));
children.push(p([{text:"DB\u5C42(\u6570\u636E\u5E93\u5C42)",bold:true},{text:"\uFF1AH2\u6587\u4EF6\u6570\u636E\u5E93(file:./data/chargingdb)\uFF0CDDL\u81EA\u52A8\u66F4\u65B0\uFF0C\u91CD\u542F\u4FDD\u7559\u6570\u636E\u3002"}]));
children.push(spacer());
children.push(p("\u67B6\u6784\u5C42\u6B21\u793A\u610F\u56FE\uFF1A"));
children.push(codeP("[\u6D4F\u89C8\u5668/\u5BA2\u6237\u7AEF]"));
children.push(codeP("     \u2193\u2191 HTTP / WebSocket STOMP"));
children.push(codeP("[Controller\u5C42] PageController + RestController + WebSocket"));
children.push(codeP("     \u2193\u2191 \u4F9D\u8D56\u6CE8\u5165"));
children.push(codeP("[Service\u5C42] Scheduling/Billing/Queue/Fault/Session/..."));
children.push(codeP("     \u2193\u2191 JPA Repository"));
children.push(codeP("[Repository\u5C42] JpaRepository\u63A5\u53E3"));
children.push(codeP("     \u2193\u2191 JDBC"));
children.push(codeP("[DB\u5C42] H2 File DB (data/chargingdb)"));

children.push(h2("3.2 \u6280\u672F\u6808"));
children.push(makeTable(["\u6280\u672F\u7EC4\u4EF6","\u7248\u672C","\u7528\u9014"],[
  ["Java","17(JDK 17)","\u4E3B\u7F16\u7A0B\u8BED\u8A00"],
  ["Spring Boot","2.6.13","\u5E94\u7528\u6846\u67B6(Web/JPA/Security/WebSocket/Validation)"],
  ["Maven","3.8+","\u9879\u76EE\u6784\u5EFA\u548C\u4F9D\u8D56\u7BA1\u7406"],
  ["H2 Database","2.x","\u5D4C\u5165\u5F0F\u6587\u4EF6\u6570\u636E\u5E93"],
  ["Thymeleaf","3.x","\u670D\u52A1\u7AEF\u6A21\u677F\u5F15\u64CE"],
  ["Spring Security","5.x","\u8BA4\u8BC1\u548C\u6388\u6743(\u8868\u5355\u767B\u5F55+\u89D2\u8272\u9274\u6743)"],
  ["WebSocket(STOMP)","\u96C6\u6210","\u5B9E\u65F6\u63A8\u9001\u6869\u72B6\u6001/\u961F\u5217/\u4F1A\u8BDD"],
  ["BCrypt","\u96C6\u6210","\u5BC6\u7801\u52A0\u5BC6\u5B58\u50A8"],
  ["Lombok","1.18.30","\u51CF\u5C11\u6A21\u677F\u4EE3\u7801"],
  ["JUnit 5","5.x","\u5355\u5143\u6D4B\u8BD5"],
  ["Mockito","4.x","Mock\u6D4B\u8BD5"],
  ["JaCoCo","0.8.x","\u6D4B\u8BD5\u8986\u76D6\u7387"],
],[2400,1800,4800]));children.push(tableSpacer());

children.push(h2("3.3 \u5305\u7ED3\u6784"));
children.push(codeP("com.bupt.charging/"));
children.push(codeP("|-- ChargingApplication.java    # Spring Boot\u542F\u52A8\u7C7B"));
children.push(codeP("|-- common/                      # \u516C\u5171\u5DE5\u5177"));
children.push(codeP("|   |-- BusinessException.java   # \u81EA\u5B9A\u4E49\u4E1A\u52A1\u5F02\u5E38"));
children.push(codeP("|   |-- GlobalExceptionHandler.java # @ControllerAdvice\u5168\u5C40\u5F02\u5E38"));
children.push(codeP("|   |-- PageResult.java          # \u5206\u9875\u7ED3\u679C\u5C01\u88C5"));
children.push(codeP("|   +-- Result.java              # \u7EDF\u4E00API\u54CD\u5E94\u683C\u5F0F"));
children.push(codeP("|-- config/                      # \u7CFB\u7EDF\u914D\u7F6E"));
children.push(codeP("|   |-- CustomUserDetailsService.java # \u6570\u636E\u5E93\u8BA4\u8BC1"));
children.push(codeP("|   |-- DataInitializer.java     # \u542F\u52A8\u521D\u59CB\u5316\u6F14\u793A\u6570\u636E"));
children.push(codeP("|   |-- JacksonConfig.java       # Jackson JSON\u914D\u7F6E"));
children.push(codeP("|   |-- SecurityConfig.java      # Spring Security\u914D\u7F6E"));
children.push(codeP("|   |-- SecurityUser.java        # \u5B89\u5168\u7528\u6237\u5305\u88C5"));
children.push(codeP("|   |-- WebSocketConfig.java    # WebSocket STOMP\u914D\u7F6E"));
children.push(codeP("|   +-- WebSocketPushService.java# WebSocket\u63A8\u9001\u5C01\u88C5"));
children.push(codeP("|-- controller/                  # \u9875\u9762\u63A7\u5236\u5668"));
children.push(codeP("|   |-- AdminController.java     # \u7BA1\u7406\u5458\u9875\u9762\u8DEF\u7531"));
children.push(codeP("|   |-- IndexController.java     # \u9996\u9875\u548C\u767B\u5F55"));
children.push(codeP("|   |-- OwnerController.java     # \u8F66\u4E3B\u9875\u9762\u8DEF\u7531"));
children.push(codeP("|   +-- api/                     # REST API\u63A7\u5236\u5668"));
children.push(codeP("|       |-- ApiBillController.java"));
children.push(codeP("|       |-- ApiConfigController.java"));
children.push(codeP("|       |-- ApiDetailController.java"));
children.push(codeP("|       |-- ApiFaultController.java"));
children.push(codeP("|       |-- ApiOvertimeController.java"));
children.push(codeP("|       |-- ApiPileController.java"));
children.push(codeP("|       |-- ApiQueueController.java"));
children.push(codeP("|       |-- ApiReportController.java"));
children.push(codeP("|       |-- ApiRequestController.java"));
children.push(codeP("|       |-- ApiSessionController.java"));
children.push(codeP("|       +-- ApiVehicleController.java"));
children.push(codeP("|-- entity/                      # \u5B9E\u4F53\u7C7B(JPA)"));
children.push(codeP("|   |-- BaseEntity.java          # \u57FA\u7C7B(createdAt/updatedAt)"));
children.push(codeP("|   |-- Bill.java / BillItem.java"));
children.push(codeP("|   |-- ChargingConfig.java      # \u7CFB\u7EDF\u914D\u7F6E(\u5355\u4F8B\u8868)"));
children.push(codeP("|   |-- ChargingDetail.java      # \u5145\u7535\u8BE6\u5355"));
children.push(codeP("|   |-- ChargingPile.java        # \u5145\u7535\u6869"));
children.push(codeP("|   |-- ChargingRequest.java     # \u5145\u7535\u8BF7\u6C42"));
children.push(codeP("|   |-- ChargingSession.java     # \u5145\u7535\u4F1A\u8BDD"));
children.push(codeP("|   |-- FaultRecord.java         # \u6545\u969C\u8BB0\u5F55"));
children.push(codeP("|   |-- ParkingOvertimeRecord.java # \u8D85\u65F6\u505C\u8F66\u8BB0\u5F55"));
children.push(codeP("|   |-- PileQueue.java           # \u6BCF\u6869\u961F\u5217"));
children.push(codeP("|   |-- User.java                # \u7CFB\u7EDF\u7528\u6237"));
children.push(codeP("|   |-- Vehicle.java             # \u8F66\u8F86"));
children.push(codeP("|   +-- *.java (\u679A\u4E3E)        # PileType/PileStatus/..."));
children.push(codeP("|-- repository/                  # \u6570\u636E\u8BBF\u95EE\u5C42"));
children.push(codeP("|   |-- BillRepository.java"));
children.push(codeP("|   |-- ChargingConfigRepository.java"));
children.push(codeP("|   |-- ChargingDetailRepository.java"));
children.push(codeP("|   |-- ChargingPileRepository.java"));
children.push(codeP("|   |-- ChargingRequestRepository.java"));
children.push(codeP("|   |-- ChargingSessionRepository.java"));
children.push(codeP("|   |-- FaultRecordRepository.java"));
children.push(codeP("|   |-- ParkingOvertimeRecordRepository.java"));
children.push(codeP("|   |-- PileQueueRepository.java"));
children.push(codeP("|   |-- UserRepository.java"));
children.push(codeP("|   +-- VehicleRepository.java"));
children.push(codeP("+-- service/                     # \u4E1A\u52A1\u903B\u8F91\u5C42"));
children.push(codeP("    |-- BillingService.java      # \u8BA1\u8D39\u670D\u52A1(\u5206\u65F6\u7535\u4EF7)"));
children.push(codeP("    |-- ChargingDetailService.java"));
children.push(codeP("    |-- ConfigService.java       # \u914D\u7F6E\u7BA1\u7406"));
children.push(codeP("    |-- FaultService.java        # \u6545\u969C\u5904\u7406"));
children.push(codeP("    |-- OvertimeService.java     # \u8D85\u65F6\u505C\u8F66"));
children.push(codeP("    |-- PileService.java         # \u6869\u7BA1\u7406"));
children.push(codeP("    |-- QueueService.java        # \u961F\u5217\u7BA1\u7406"));
children.push(codeP("    |-- ReportService.java       # \u62A5\u8868\u751F\u6210"));
children.push(codeP("    |-- RequestService.java      # \u8BF7\u6C42\u7BA1\u7406"));
children.push(codeP("    |-- SchedulingService.java   # \u8C03\u5EA6\u7B97\u6CD5"));
children.push(codeP("    |-- SessionService.java      # \u4F1A\u8BDD\u7BA1\u7406"));
children.push(codeP("    |-- UserService.java         # \u7528\u6237\u7BA1\u7406"));
children.push(codeP("    +-- VehicleService.java      # \u8F66\u8F86\u7BA1\u7406"));

children.push(h2("3.4 \u6838\u5FC3\u6A21\u5757\u4F9D\u8D56\u5173\u7CFB"));
children.push(bullet("SchedulingService \u4F9D\u8D56\uFF1APileService, QueueService, SessionService, RequestService, ConfigService, WebSocketPushService"));
children.push(bullet("BillingService \u4F9D\u8D56\uFF1AOvertimeService, ConfigService, WebSocketPushService"));
children.push(bullet("FaultService \u4F9D\u8D56\uFF1APileService, SessionService, QueueService, SchedulingService, WebSocketPushService"));
children.push(bullet("QueueService \u4F9D\u8D56\uFF1AConfigService, WebSocketPushService"));
children.push(bullet("SessionService \u4F9D\u8D56\uFF1ABillingService, OvertimeService, PileService, WebSocketPushService, SchedulingService"));
children.push(bullet("OvertimeService \u4F9D\u8D56\uFF1ABillingService(BillingService\u4E0EOvertimeService\u4E4B\u95F4\u901A\u8FC7@Lazy\u89E3\u51B3\u5FAA\u73AF\u4F9D\u8D56), PileService, WebSocketPushService"));

children.push(h2("3.5 \u8BBE\u8BA1\u6A21\u5F0F"));
children.push(boldP("Repository\u6A21\u5F0F\uFF1A","\u6BCF\u4E2A\u5B9E\u4F53\u5BF9\u5E94JpaRepository\u63A5\u53E3\uFF0C\u5C01\u88C5\u6570\u636E\u8BBF\u95EE\u3002"));
children.push(boldP("\u4F9D\u8D56\u6CE8\u5165(DI)\u6A21\u5F0F\uFF1A","Spring\u5BB9\u5668\u7BA1\u7406Bean\u751F\u547D\u5468\u671F\u548C\u4F9D\u8D56\u3002"));
children.push(boldP("\u5355\u4F8B\u6A21\u5F0F\uFF1A","ChargingConfig\u4F7F\u7528\u5355\u4F8B\u8868\u8BBE\u8BA1(\u53EA\u6709\u4E00\u6761\u8BB0\u5F55)\u3002"));
children.push(boldP("\u89C2\u5BDF\u8005\u6A21\u5F0F(WebSocket)\uFF1A","SimpMessagingTemplate\u63A8\u9001\u5230\u8BA2\u9605\u5BA2\u6237\u7AEF\u3002"));
children.push(boldP("\u6A21\u677F\u65B9\u6CD5\u6A21\u5F0F\uFF1A","BaseEntity\u901A\u8FC7@PrePersist/@PreUpdate\u81EA\u52A8\u586B\u5145createdAt/updatedAt\u3002"));
children.push(boldP("\u5168\u5C40\u5F02\u5E38\u5904\u7406\uFF1A","GlobalExceptionHandler\u7EDF\u4E00\u6355\u83B7\u5F02\u5E38\u8FD4\u56DE\u6807\u51C6\u54CD\u5E94\u3002"));

// ================================================================
// 第4章 数据库设计
// ================================================================
children.push(h1("\u7B2C4\u7AE0 \u6570\u636E\u5E93\u8BBE\u8BA1"));
children.push(h2("4.1 \u8BBE\u8BA1\u539F\u5219"));
children.push(bullet("\u5B9E\u4F53\u5EFA\u6A21\u4F18\u5148\uFF1A\u9886\u57DF\u9A71\u52A8\u8BBE\u8BA1\uFF0CJPA\u6620\u5C04\u5230\u6570\u636E\u5E93\u8868"));
children.push(bullet("\u8303\u5F0F\u5316\u8BBE\u8BA1\uFF1A\u9075\u5FAA\u7B2C\u4E09\u8303\u5F0F(3NF)"));
children.push(bullet("\u4E3B\u952E\u7EDF\u4E00\uFF1A\u6240\u6709\u5B9E\u4F53\u4F7F\u7528\u81EA\u589ELong(GenerationType.IDENTITY)"));
children.push(bullet("\u5BA1\u8BA1\u5B57\u6BB5\u7EDF\u4E00\uFF1A\u7EE7\u627FBaseEntity\uFF0C\u81EA\u52A8\u8BB0\u5F55createdAt/updatedAt"));
children.push(bullet("\u72B6\u6001\u5B57\u6BB5\u679A\u4E3E\u5316\uFF1A@Enumerated(EnumType.STRING)"));
children.push(bullet("\u552F\u4E00\u7EA6\u675F\uFF1A\u4E1A\u52A1\u7F16\u53F7\u8BBE\u7F6Eunique=true"));

children.push(h2("4.2 \u5B9E\u4F53\u5173\u7CFB\u603B\u56FE"));
children.push(codeP("User(app_user)"));
children.push(codeP("  |-- 1:N - Vehicle(owner_id)"));
children.push(codeP("  |-- 1:N - ChargingRequest(submitter_id)"));
children.push(codeP("  +-- 1:N - FaultRecord(reported_by_id)"));
children.push(codeP("Vehicle"));
children.push(codeP("  +-- 1:N - ChargingRequest(vehicle_id)"));
children.push(codeP("       +-- 1:1 - ChargingSession(request_id)"));
children.push(codeP("             |-- 1:1 - Bill(session_id)"));
children.push(codeP("             |    +-- 1:N - BillItem(bill_id)"));
children.push(codeP("             |-- 1:1 - ChargingDetail(session_id)"));
children.push(codeP("             +-- 1:1 - ParkingOvertimeRecord(session_id)"));
children.push(codeP("ChargingPile(charging_pile)"));
children.push(codeP("  |-- 1:N - ChargingSession(pile_id)"));
children.push(codeP("  |-- 1:N - FaultRecord(pile_id)"));
children.push(codeP("  +-- 1:N - PileQueue(pile_id)"));
children.push(codeP("ChargingConfig(charging_config)--\u5355\u4F8B\u8868"));

// 4.3-4.14 tables
children.push(h2("4.3 app_user(\u7528\u6237\u8868)"));
children.push(p("\u5B58\u50A8\u7CFB\u7EDF\u6240\u6709\u7528\u6237\uFF0C\u5305\u62EC\u7BA1\u7406\u5458\u548C\u8F66\u4E3B\u3002\u89D2\u8272\u901A\u8FC7role\u5B57\u6BB5(ADMIN/OWNER)\u533A\u5206\u3002"));
children.push(makeTable(["\u5B57\u6BB5\u540D","\u7C7B\u578B","\u957F\u5EA6","\u53EF\u7A7A","\u9ED8\u8BA4","\u8BF4\u660E"],[
  ["id","BIGINT","-","N","\u81EA\u589E","\u4E3B\u952E"],
  ["username","VARCHAR","50","N","-","\u767B\u5F55\u7528\u6237\u540D\uFF0C\u552F\u4E00"],
  ["password","VARCHAR","255","N","-","BCrypt\u52A0\u5BC6\u5BC6\u7801"],
  ["name","VARCHAR","50","N","-","\u59D3\u540D"],
  ["phone","VARCHAR","20","Y","NULL","\u8054\u7CFB\u7535\u8BDD"],
  ["role","VARCHAR","10","N","-","ADMIN/OWNER"],
  ["created_at","TIMESTAMP","-","Y","now","\u521B\u5EFA\u65F6\u95F4"],
  ["updated_at","TIMESTAMP","-","Y","now","\u66F4\u65B0\u65F6\u95F4"],
],[1800,1800,1000,700,800,3200]));children.push(tableSpacer());

children.push(h2("4.4 vehicle(\u8F66\u8F86\u8868)"));
children.push(makeTable(["\u5B57\u6BB5\u540D","\u7C7B\u578B","\u957F\u5EA6","\u53EF\u7A7A","\u9ED8\u8BA4","\u8BF4\u660E"],[
  ["id","BIGINT","-","N","\u81EA\u589E","\u4E3B\u952E"],
  ["plate_number","VARCHAR","20","N","-","\u8F66\u724C\u53F7\uFF0C\u552F\u4E00"],
  ["vehicle_model","VARCHAR","50","Y","NULL","\u8F66\u578B"],
  ["battery_capacity","DOUBLE","-","Y","NULL","\u7535\u6C60\u5BB9\u91CF(kWh)"],
  ["owner_id","BIGINT","-","N","-","FK-app_user.id"],
  ["created_at","TIMESTAMP","-","Y","now",""],
  ["updated_at","TIMESTAMP","-","Y","now",""],
],[1800,1800,1000,700,800,3200]));children.push(tableSpacer());

children.push(h2("4.5 charging_pile(\u5145\u7535\u6869\u8868)"));
children.push(makeTable(["\u5B57\u6BB5\u540D","\u7C7B\u578B","\u957F\u5EA6","\u53EF\u7A7A","\u9ED8\u8BA4","\u8BF4\u660E"],[
  ["id","BIGINT","-","N","\u81EA\u589E","\u4E3B\u952E"],
  ["pile_number","VARCHAR","10","N","-","\u6869\u7F16\u53F7\u5982P01\uFF0C\u552F\u4E00"],
  ["type","VARCHAR","10","N","-","FAST/SLOW"],
  ["status","VARCHAR","20","N","AVAILABLE","AVAILABLE/OCCUPIED/FAULT/MAINTENANCE"],
  ["location","VARCHAR","100","Y","NULL","\u4F4D\u7F6E\u63CF\u8FF0"],
  ["cumulative_charge_count","INT","-","N","0","\u7D2F\u8BA1\u5145\u7535\u6B21\u6570"],
  ["cumulative_charge_time_minutes","BIGINT","-","N","0","\u7D2F\u8BA1\u5145\u7535\u65F6\u957F(\u5206\u949F)"],
  ["cumulative_charge_power","DOUBLE","-","N","0.0","\u7D2F\u8BA1\u5145\u7535\u7535\u91CF(kWh)"],
  ["created_at","TIMESTAMP","-","Y","now",""],
  ["updated_at","TIMESTAMP","-","Y","now",""],
],[2400,1800,1000,700,800,2800]));children.push(tableSpacer());

children.push(h2("4.6 charging_request(\u5145\u7535\u8BF7\u6C42\u8868)"));
children.push(makeTable(["\u5B57\u6BB5\u540D","\u7C7B\u578B","\u957F\u5EA6","\u53EF\u7A7A","\u9ED8\u8BA4","\u8BF4\u660E"],[
  ["id","BIGINT","-","N","\u81EA\u589E","\u4E3B\u952E"],
  ["request_number","VARCHAR","30","N","-","REQ-YYYYMMDD-NNN\uFF0C\u552F\u4E00"],
  ["requested_pile_type","VARCHAR","10","N","-","FAST/SLOW"],
  ["status","VARCHAR","20","N","PENDING","PENDING/QUEUED/ASSIGNED/IN_PROGRESS/COMPLETED/CANCELLED/TIMEOUT"],
  ["queue_number","VARCHAR","10","Y","NULL","\u6392\u961F\u53F7\u5982F3/T1"],
  ["requested_kwh","DOUBLE","-","Y","NULL","\u8BF7\u6C42\u7535\u91CF(kWh)"],
  ["estimated_wait_minutes","INT","-","Y","NULL","\u9884\u8BA1\u7B49\u5F85(\u5206\u949F)"],
  ["submitter_id","BIGINT","-","N","-","FK-app_user.id"],
  ["vehicle_id","BIGINT","-","N","-","FK-vehicle.id"],
  ["assigned_pile_id","BIGINT","-","Y","NULL","FK-charging_pile.id"],
  ["assigned_at","TIMESTAMP","-","Y","NULL","\u5206\u914D\u65F6\u95F4"],
  ["called_at","TIMESTAMP","-","Y","NULL","\u53EB\u53F7\u65F6\u95F4"],
  ["created_at","TIMESTAMP","-","Y","now",""],
  ["updated_at","TIMESTAMP","-","Y","now",""],
],[2400,1800,1000,700,800,2800]));children.push(tableSpacer());

children.push(h2("4.7 charging_session(\u5145\u7535\u4F1A\u8BDD\u8868)"));
children.push(makeTable(["\u5B57\u6BB5\u540D","\u7C7B\u578B","\u957F\u5EA6","\u53EF\u7A7A","\u9ED8\u8BA4","\u8BF4\u660E"],[
  ["id","BIGINT","-","N","\u81EA\u589E","\u4E3B\u952E"],
  ["session_number","VARCHAR","30","N","-","SES-YYYYMMDD-NNN\uFF0C\u552F\u4E00"],
  ["pile_id","BIGINT","-","N","-","FK-charging_pile.id"],
  ["request_id","BIGINT","-","N","-","FK-charging_request.id\uFF0C\u552F\u4E00"],
  ["vehicle_id","BIGINT","-","N","-","FK-vehicle.id"],
  ["start_time","TIMESTAMP","-","N","-","\u5F00\u59CB\u65F6\u95F4"],
  ["estimated_end_time","TIMESTAMP","-","Y","NULL","\u9884\u8BA1\u7ED3\u675F\u65F6\u95F4"],
  ["end_time","TIMESTAMP","-","Y","NULL","\u5B9E\u9645\u7ED3\u675F\u65F6\u95F4"],
  ["actual_duration_minutes","INT","-","Y","NULL","\u5B9E\u9645\u65F6\u957F(\u5206)"],
  ["energy_consumed","DOUBLE","-","Y","NULL","\u6D88\u8017\u7535\u91CF(kWh)"],
  ["charging_cost","DOUBLE","-","Y","NULL","\u5145\u7535\u8D39\u7528"],
  ["reason","VARCHAR","255","Y","NULL","\u7ED3\u675F\u539F\u56E0"],
  ["status","VARCHAR","20","N","CHARGING","CHARGING/COMPLETED/TERMINATED/FAULT_INTERRUPTED"],
  ["created_at","TIMESTAMP","-","Y","now",""],
  ["updated_at","TIMESTAMP","-","Y","now",""],
],[2400,1800,1000,700,800,2800]));children.push(tableSpacer());

children.push(h2("4.8 bill(\u8D26\u5355\u8868)"));
children.push(makeTable(["\u5B57\u6BB5\u540D","\u7C7B\u578B","\u957F\u5EA6","\u53EF\u7A7A","\u9ED8\u8BA4","\u8BF4\u660E"],[
  ["id","BIGINT","-","N","\u81EA\u589E","\u4E3B\u952E"],
  ["bill_number","VARCHAR","30","N","-","BIL-YYYYMMDD-NNN\uFF0C\u552F\u4E00"],
  ["session_id","BIGINT","-","N","-","FK-charging_session.id\uFF0C\u552F\u4E00"],
  ["total_amount","DOUBLE","-","N","0.0","\u603B\u91D1\u989D"],
  ["paid_amount","DOUBLE","-","Y","0.0","\u5DF2\u652F\u4ED8"],
  ["status","VARCHAR","20","N","UNPAID","UNPAID/PAID/PARTIALLY_PAID"],
  ["paid_at","TIMESTAMP","-","Y","NULL","\u652F\u4ED8\u65F6\u95F4"],
  ["created_at","TIMESTAMP","-","Y","now",""],
  ["updated_at","TIMESTAMP","-","Y","now",""],
],[2400,1800,1000,700,800,2800]));children.push(tableSpacer());

children.push(h2("4.9 bill_item(\u8D26\u5355\u660E\u7EC6\u8868)"));
children.push(makeTable(["\u5B57\u6BB5\u540D","\u7C7B\u578B","\u957F\u5EA6","\u53EF\u7A7A","\u9ED8\u8BA4","\u8BF4\u660E"],[
  ["id","BIGINT","-","N","\u81EA\u589E","\u4E3B\u952E"],
  ["bill_id","BIGINT","-","N","-","FK-bill.id"],
  ["item_type","VARCHAR","20","N","-","CHARGING_FEE/SERVICE_FEE/OVERTIME_FEE/OTHER"],
  ["description","VARCHAR","200","N","-","\u8D39\u7528\u63CF\u8FF0"],
  ["amount","DOUBLE","-","N","-","\u91D1\u989D"],
  ["created_at","TIMESTAMP","-","Y","now",""],
  ["updated_at","TIMESTAMP","-","Y","now",""],
],[1800,1800,1000,700,800,3200]));children.push(tableSpacer());

children.push(h2("4.10 charging_detail(\u5145\u7535\u8BE6\u5355\u8868)"));
children.push(makeTable(["\u5B57\u6BB5\u540D","\u7C7B\u578B","\u957F\u5EA6","\u53EF\u7A7A","\u9ED8\u8BA4","\u8BF4\u660E"],[
  ["id","BIGINT","-","N","\u81EA\u589E","\u4E3B\u952E"],
  ["detail_number","VARCHAR","30","N","-","DTL-YYYYMMDD-NNN\uFF0C\u552F\u4E00"],
  ["generated_at","TIMESTAMP","-","N","-","\u751F\u6210\u65F6\u95F4"],
  ["session_id","BIGINT","-","N","-","FK-charging_session.id\uFF0C\u552F\u4E00"],
  ["pile_number","VARCHAR","20","N","-","\u6869\u7F16\u53F7(\u5197\u4F59)"],
  ["energy_consumed","DOUBLE","-","N","-","\u7535\u91CF(kWh)"],
  ["duration_minutes","INT","-","N","-","\u65F6\u957F(\u5206)"],
  ["start_time","TIMESTAMP","-","N","-","\u542F\u52A8\u65F6\u95F4"],
  ["end_time","TIMESTAMP","-","N","-","\u505C\u6B62\u65F6\u95F4"],
  ["charging_fee","DOUBLE","-","N","-","\u5145\u7535\u8D39"],
  ["service_fee","DOUBLE","-","N","-","\u670D\u52A1\u8D39"],
  ["total_fee","DOUBLE","-","N","-","\u603B\u8D39\u7528"],
  ["end_type","VARCHAR","20","N","-","NORMAL/USER_END/FAULT"],
  ["request_number","VARCHAR","30","Y","NULL","\u8BF7\u6C42\u7F16\u53F7(\u5197\u4F59)"],
  ["created_at","TIMESTAMP","-","Y","now",""],
  ["updated_at","TIMESTAMP","-","Y","now",""],
],[2200,1800,1000,700,800,2800]));children.push(tableSpacer());

children.push(h2("4.11 fault_record(\u6545\u969C\u8BB0\u5F55\u8868)"));
children.push(makeTable(["\u5B57\u6BB5\u540D","\u7C7B\u578B","\u957F\u5EA6","\u53EF\u7A7A","\u9ED8\u8BA4","\u8BF4\u660E"],[
  ["id","BIGINT","-","N","\u81EA\u589E","\u4E3B\u952E"],
  ["pile_id","BIGINT","-","N","-","FK-charging_pile.id"],
  ["reported_at","TIMESTAMP","-","N","-","\u4E0A\u62A5\u65F6\u95F4"],
  ["resolved_at","TIMESTAMP","-","Y","NULL","\u89E3\u51B3\u65F6\u95F4"],
  ["description","VARCHAR","500","N","-","\u6545\u969C\u63CF\u8FF0"],
  ["resolved","BOOLEAN","-","N","false","\u5DF2\u89E3\u51B3(\u517C\u5BB9)"],
  ["status","VARCHAR","20","N","PENDING","PENDING/CONFIRMED/REJECTED/RESOLVED"],
  ["reject_reason","VARCHAR","500","Y","NULL","\u9A73\u56DE\u539F\u56E0"],
  ["reported_by_id","BIGINT","-","N","-","FK-app_user.id"],
  ["created_at","TIMESTAMP","-","Y","now",""],
  ["updated_at","TIMESTAMP","-","Y","now",""],
],[2200,1800,1000,700,800,2800]));children.push(tableSpacer());

children.push(h2("4.12 parking_overtime_record(\u8D85\u65F6\u505C\u8F66\u8BB0\u5F55)"));
children.push(makeTable(["\u5B57\u6BB5\u540D","\u7C7B\u578B","\u957F\u5EA6","\u53EF\u7A7A","\u9ED8\u8BA4","\u8BF4\u660E"],[
  ["id","BIGINT","-","N","\u81EA\u589E","\u4E3B\u952E"],
  ["session_id","BIGINT","-","N","-","FK-charging_session.id\uFF0C\u552F\u4E00"],
  ["should_leave_at","TIMESTAMP","-","N","-","\u5E94\u79BB\u573A\u65F6\u95F4"],
  ["actual_leave_at","TIMESTAMP","-","Y","NULL","\u5B9E\u9645\u79BB\u5F00\u65F6\u95F4"],
  ["overtime_minutes","INT","-","Y","NULL","\u8D85\u65F6\u5206\u949F\u6570"],
  ["overtime_fee","DOUBLE","-","Y","NULL","\u8D85\u65F6\u8D39\u7528"],
  ["paid","BOOLEAN","-","N","false","\u5DF2\u7F34\u8D39"],
  ["created_at","TIMESTAMP","-","Y","now",""],
  ["updated_at","TIMESTAMP","-","Y","now",""],
],[2200,1800,1000,700,800,2800]));children.push(tableSpacer());

children.push(h2("4.13 pile_queue(\u6BCF\u6869\u961F\u5217\u8868)"));
children.push(makeTable(["\u5B57\u6BB5\u540D","\u7C7B\u578B","\u957F\u5EA6","\u53EF\u7A7A","\u9ED8\u8BA4","\u8BF4\u660E"],[
  ["id","BIGINT","-","N","\u81EA\u589E","\u4E3B\u952E"],
  ["pile_id","BIGINT","-","N","-","FK-charging_pile.id"],
  ["position","INT","-","N","-","\u4F4D\u7F6E(1-based)"],
  ["request_id","BIGINT","-","N","-","FK-charging_request.id"],
  ["joined_at","TIMESTAMP","-","N","-","\u52A0\u5165\u65F6\u95F4"],
  ["estimated_wait_minutes","INT","-","Y","NULL","\u9884\u4F30\u7B49\u5F85(\u5206)"],
  ["created_at","TIMESTAMP","-","Y","now",""],
  ["updated_at","TIMESTAMP","-","Y","now",""],
],[2200,1800,1000,700,800,2800]));children.push(tableSpacer());

children.push(h2("4.14 charging_config(\u7CFB\u7EDF\u914D\u7F6E\u8868)"));
children.push(p("\u5355\u4F8B\u8868\uFF0C\u53EA\u6709\u4E00\u884C\u8BB0\u5F55\u3002"));
children.push(makeTable(["\u5B57\u6BB5\u540D","\u7C7B\u578B","\u9ED8\u8BA4","\u8BF4\u660E"],[
  ["id","BIGINT","\u81EA\u589E","\u4E3B\u952E"],
  ["fast_pile_count","INT","3","\u5FEB\u5145\u6869\u6570\u91CF"],
  ["slow_pile_count","INT","2","\u6162\u5145\u6869\u6570\u91CF"],
  ["shared_waiting_capacity","INT","20","\u5171\u4EAB\u7B49\u5019\u533A\u5BB9\u91CF"],
  ["max_queue_per_pile","INT","2","\u6BCF\u6869\u6700\u5927\u6392\u961F\u6570"],
  ["max_available_slots","INT","25","\u6700\u5927\u53EF\u7528\u69FD\u4F4D"],
  ["arrival_deadline_minutes","INT","30","\u5230\u573A\u65F6\u9650(\u5206)"],
  ["free_leave_buffer_minutes","INT","10","\u514D\u8D39\u9A76\u79BB\u7F13\u51B2(\u5206)"],
  ["overtime_fee_per_minute","DOUBLE","0.5","\u8D85\u65F6\u8D39\u7387(\u5143/\u5206)"],
  ["fault_free_charging","BOOLEAN","true","\u6545\u969C\u514D\u8D39\u5F00\u5173"],
  ["max_charging_minutes","INT","120","\u6700\u957F\u5145\u7535\u65F6\u95F4(\u5206)"],
  ["station_enabled","BOOLEAN","true","\u5168\u5C40\u542F\u505C\u5F00\u5173"],
  ["batch_scheduling_enabled","BOOLEAN","false","\u00A78a\u6279\u91CF\u8C03\u5EA6"],
  ["full_batch_enabled","BOOLEAN","false","\u00A78b\u5168\u91CF\u6279\u91CF"],
  ["full_batch_capacity","INT","25","\u5168\u91CF\u89E6\u53D1\u9608\u503C"],
],[2400,2000,1000,3600]));children.push(tableSpacer());

children.push(h2("4.15 \u7D22\u5F15\u5B9A\u4E49"));
children.push(p("\u7CFB\u7EDF\u4E2D\u7531JPA\u81EA\u52A8\u751F\u6210\u7684\u4E3B\u952E\u7D22\u5F15\u548C\u552F\u4E00\u7EA6\u675F\u7D22\u5F15\u3002"));
children.push(makeTable(["\u8868","\u5B57\u6BB5","\u7C7B\u578B"],[
  ["app_user","username","UNIQUE"],
  ["vehicle","plate_number","UNIQUE"],
  ["charging_pile","pile_number","UNIQUE"],
  ["charging_request","request_number","UNIQUE"],
  ["charging_request","submitter_id","FK\u7D22\u5F15"],
  ["charging_request","status","\u666E\u901A\u7D22\u5F15"],
  ["charging_session","session_number","UNIQUE"],
  ["charging_session","pile_id","FK\u7D22\u5F15"],
  ["bill","bill_number","UNIQUE"],
  ["bill","session_id","UNIQUE"],
  ["charging_detail","detail_number","UNIQUE"],
  ["charging_detail","session_id","UNIQUE"],
  ["fault_record","pile_id","FK\u7D22\u5F15"],
  ["fault_record","status","\u666E\u901A\u7D22\u5F15"],
  ["parking_overtime_record","session_id","UNIQUE"],
  ["pile_queue","pile_id","FK\u7D22\u5F15"],
  ["pile_queue","request_id","UNIQUE"],
],[3000,2400,3000]));children.push(tableSpacer());

children.push(h2("4.16 H2 \u6301\u4E45\u5316\u914D\u7F6E"));
children.push(codeP("spring.datasource.url=jdbc:h2:file:./data/chargingdb;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE"));
children.push(codeP("spring.datasource.driver-class-name=org.h2.Driver"));
children.push(codeP("spring.datasource.username=sa"));
children.push(codeP("spring.datasource.password="));
children.push(codeP("spring.jpa.database-platform=org.hibernate.dialect.H2Dialect"));
children.push(codeP("spring.jpa.hibernate.ddl-auto=update"));
children.push(codeP("spring.h2.console.enabled=true"));
children.push(codeP("spring.h2.console.path=/h2-console"));

// ================================================================
// 第5章 接口设计
// ================================================================
children.push(h1("\u7B2C5\u7AE0 \u63A5\u53E3\u8BBE\u8BA1"));
children.push(h2("5.1 RESTful API \u6982\u89C8"));
children.push(p("\u7CFB\u7EDF\u63D0\u4F9BRESTful API\u63A5\u53E3\u4F9B\u524D\u7AEFAJAX\u8C03\u7528\uFF0C\u6240\u6709API\u4EE5/api/\u4E3A\u524D\u7F00\uFF0C\u9700\u8981\u767B\u5F55\u8BA4\u8BC1\u3002"));
children.push(p("\u54CD\u5E94\u683C\u5F0F\u7EDF\u4E00\u4E3AJSON\uFF1A\u6210\u529F\u8FD4\u56DE\u6570\u636E\u5BF9\u8C61\uFF0C\u5931\u8D25\u8FD4\u56DE{error:\u9519\u8BEF\u63CF\u8FF0}\u3002"));

children.push(h2("5.2 \u8BA4\u8BC1\u76F8\u5173"));
children.push(makeTable(["\u65B9\u6CD5","\u8DEF\u5F84","\u8BF4\u660E","\u89D2\u8272"],[
  ["GET","/login","\u767B\u5F55\u9875\u9762","\u65E0\u9700"],
  ["POST","/login","\u767B\u5F55\u63D0\u4EA4","\u65E0\u9700"],
  ["GET","/logout","\u9000\u51FA\u767B\u5F55","\u5DF2\u8BA4\u8BC1"],
  ["GET/POST","/register","\u6CE8\u518C","\u65E0\u9700"],
],[1200,2800,3200,2000]));children.push(tableSpacer());

children.push(h2("5.3 \u8F66\u4E3B\u7AEF API"));
children.push(h3("\u5145\u7535\u8BF7\u6C42 /api/requests"));
children.push(makeTable(["\u65B9\u6CD5","\u8DEF\u5F84","\u53C2\u6570","\u8BF4\u660E"],[
  ["POST","/api/requests","vehicleId,pileType","\u63D0\u4EA4\u8BF7\u6C42"],
  ["GET","/api/requests/{id}","-","\u67E5\u8BE2\u72B6\u6001"],
  ["POST","/api/requests/{id}/cancel","-","\u53D6\u6D88"],
  ["POST","/api/requests/{id}/modify-mode","newType","\u4FEE\u6539\u6A21\u5F0F"],
  ["POST","/api/requests/{id}/end","-","\u7ED3\u675F\u5145\u7535"],
],[1200,2800,2800,2400]));children.push(tableSpacer());
children.push(h3("\u4F1A\u8BDD /api/sessions"));
children.push(makeTable(["\u65B9\u6CD5","\u8DEF\u5F84","\u53C2\u6570","\u8BF4\u660E"],[
  ["GET","/api/sessions/mine","-","\u6211\u7684\u4F1A\u8BDD"],
  ["GET","/api/sessions/{id}","-","\u4F1A\u8BDD\u8BE6\u60C5"],
  ["POST","/api/sessions/{id}/end","-","\u7ED3\u675F\u5145\u7535"],
],[1200,2800,2800,2400]));children.push(tableSpacer());
children.push(h3("\u8D26\u5355 /api/bills"));
children.push(makeTable(["\u65B9\u6CD5","\u8DEF\u5F84","\u53C2\u6570","\u8BF4\u660E"],[
  ["GET","/api/bills","-","\u6211\u7684\u8D26\u5355"],
  ["GET","/api/bills/{id}","-","\u8D26\u5355\u8BE6\u60C5"],
  ["POST","/api/bills/{id}/pay","-","\u652F\u4ED8"],
],[1200,2800,2800,2400]));children.push(tableSpacer());
children.push(h3("\u8BE6\u5355 /api/details"));
children.push(makeTable(["\u65B9\u6CD5","\u8DEF\u5F84","\u8BF4\u660E"],[
  ["GET","/api/details","\u6211\u7684\u8BE6\u5355"],
  ["GET","/api/details/{id}","\u8BE6\u5355\u8BE6\u60C5"],
],[1200,2800,2800,2400]));children.push(tableSpacer());
children.push(h3("\u8F66\u8F86 /api/vehicles"));
children.push(makeTable(["\u65B9\u6CD5","\u8DEF\u5F84","\u53C2\u6570","\u8BF4\u660E"],[
  ["GET","/api/vehicles","-","\u6211\u7684\u8F66\u8F86"],
  ["POST","/api/vehicles","plateNumber,vehicleModel","\u6CE8\u518C\u8F66\u8F86"],
],[1200,2800,2800,2400]));children.push(tableSpacer());
children.push(h3("\u6545\u969C /api/faults"));
children.push(makeTable(["\u65B9\u6CD5","\u8DEF\u5F84","\u53C2\u6570","\u8BF4\u660E"],[
  ["POST","/api/faults","pileId,description","\u4E0A\u62A5\u6545\u969C"],
],[1200,2800,2800,2400]));children.push(tableSpacer());
children.push(h3("\u8D85\u65F6\u8D39 /api/overtime"));
children.push(makeTable(["\u65B9\u6CD5","\u8DEF\u5F84","\u8BF4\u660E"],[
  ["POST","/api/overtime/leave/{sessionId}","\u79BB\u5F00(\u8BA1\u7B97\u8D85\u65F6\u8D39)"],
],[1200,2800,2800,2400]));children.push(tableSpacer());

children.push(h2("5.4 \u7BA1\u7406\u5458\u7AEF API"));
children.push(h3("\u6869 /api/piles"));
children.push(makeTable(["\u65B9\u6CD5","\u8DEF\u5F84","\u8BF4\u660E"],[
  ["GET","/api/piles","\u6240\u6709\u6869\u5217\u8868"],
  ["GET","/api/piles/{id}","\u6869\u8BE6\u60C5"],
  ["POST","/api/piles/{id}/start","\u542F\u7528"],
  ["POST","/api/piles/{id}/stop","\u505C\u7528"],
  ["POST","/api/piles/stop-all","\u5168\u5C40\u505C\u7528"],
],[1200,2800,2800,2400]));children.push(tableSpacer());
children.push(h3("\u6545\u969C\u7BA1\u7406 /api/faults"));
children.push(makeTable(["\u65B9\u6CD5","\u8DEF\u5F84","\u8BF4\u660E"],[
  ["GET","/api/faults","\u6545\u969C\u5217\u8868"],
  ["POST","/api/faults/{id}/confirm","\u786E\u8BA4(CONFIRMED)"],
  ["POST","/api/faults/{id}/reject","\u9A73\u56DE(REJECTED)"],
  ["POST","/api/faults/{id}/resolve","\u89E3\u51B3(RESOLVED)"],
],[1200,2800,2800,2400]));children.push(tableSpacer());
children.push(h3("\u914D\u7F6E /api/config"));
children.push(makeTable(["\u65B9\u6CD5","\u8DEF\u5F84","\u8BF4\u660E"],[
  ["GET","/api/config","\u83B7\u53D6\u914D\u7F6E"],
  ["POST","/api/config","\u66F4\u65B0\u914D\u7F6E"],
  ["POST","/api/config/toggle-station","\u5207\u6362\u542F\u505C"],
],[1200,2800,2800,2400]));children.push(tableSpacer());
children.push(h3("\u961F\u5217 /api/queue"));
children.push(makeTable(["\u65B9\u6CD5","\u8DEF\u5F84","\u8BF4\u660E"],[
  ["GET","/api/queue","\u6392\u961F\u8BE6\u60C5"],
  ["POST","/api/queue/{id}/cancel","\u53D6\u6D88\u6392\u961F"],
  ["POST","/api/queue/reorder","\u8C03\u6574\u987A\u5E8F"],
],[1200,2800,2800,2400]));children.push(tableSpacer());
children.push(h3("\u62A5\u8868 /api/reports"));
children.push(makeTable(["\u65B9\u6CD5","\u8DEF\u5F84","\u53C2\u6570","\u8BF4\u660E"],[
  ["GET","/api/reports/daily","date","\u65E5\u62A5"],
  ["GET","/api/reports/weekly","startDate,endDate","\u5468\u62A5"],
  ["GET","/api/reports/monthly","year,month","\u6708\u62A5"],
],[1200,2800,2800,2400]));children.push(tableSpacer());

children.push(h2("5.5 Web \u9875\u9762\u8DEF\u7531"));
children.push(makeTable(["\u65B9\u6CD5","\u8DEF\u5F84","\u9875\u9762","\u89D2\u8272","\u8BF4\u660E"],[
  ["GET","/","index","\u5DF2\u8BA4\u8BC1","\u9996\u9875(\u6309\u89D2\u8272\u8DF3\u8F6C)"],
  ["GET","/login","login","\u65E0\u9700","\u767B\u5F55"],
  ["GET","/register","register","\u65E0\u9700","\u6CE8\u518C"],
  ["GET","/owner/dashboard","owner/dashboard","OWNER","\u8F66\u4E3B\u4EEA\u8868\u76D8"],
  ["POST","/owner/requests","-","OWNER","\u63D0\u4EA4\u8BF7\u6C42"],
  ["POST","/owner/arrive/{id}","-","OWNER","\u5230\u573A\u7B7E\u5230"],
  ["POST","/owner/sessions/{id}/end","-","OWNER","\u7ED3\u675F\u5145\u7535"],
  ["POST","/owner/bills/{id}/pay","-","OWNER","\u652F\u4ED8"],
  ["POST","/owner/leave/{sessionId}","-","OWNER","\u79BB\u5F00"],
  ["GET","/owner/queue","owner/queue","OWNER","\u6392\u961F\u72B6\u6001"],
  ["GET","/owner/bills","owner/bills","OWNER","\u8D26\u5355\u5217\u8868"],
  ["GET","/admin/dashboard","admin/dashboard","ADMIN","\u4E2D\u63A7\u9762\u677F"],
  ["GET","/admin/piles/{id}","admin/pile-detail","ADMIN","\u6869\u8BE6\u60C5"],
  ["POST","/admin/faults","-","ADMIN","\u62A5\u544A\u6545\u969C"],
  ["POST","/admin/faults/{id}/confirm","-","ADMIN","\u786E\u8BA4\u6545\u969C"],
  ["POST","/admin/faults/{id}/reject","-","ADMIN","\u9A73\u56DE"],
  ["POST","/admin/faults/{id}/resolve","-","ADMIN","\u89E3\u51B3"],
  ["POST","/admin/sessions/{id}/force-end","-","ADMIN","\u5F3A\u5236\u7ED3\u675F"],
  ["GET","/admin/queue","admin/queue","ADMIN","\u6392\u961F\u8BE6\u60C5"],
  ["GET","/admin/bills","admin/bills","ADMIN","\u6240\u6709\u8D26\u5355"],
  ["GET","/admin/config","admin/config","ADMIN","\u914D\u7F6E\u9875\u9762"],
  ["POST","/admin/config","-","ADMIN","\u4FDD\u5B58\u914D\u7F6E"],
],[1200,3200,2400,1000,2400]));children.push(tableSpacer());

children.push(h2("5.6 WebSocket \u63A8\u9001\u4E8B\u4EF6"));
children.push(p("\u7CFB\u7EDF\u96C6\u6210STOMP over WebSocket\uFF0C\u5BA2\u6237\u7AEF\u8FDE\u63A5ws://host/ws(SockJS\u56DE\u9000)\u3002"));
children.push(makeTable(["\u4E3B\u9898(Topic)","\u63A8\u9001\u65F6\u673A","\u6570\u636E\u5185\u5BB9"],[
  ["/topic/pile-status","\u5355\u6869\u72B6\u6001\u53D8\u66F4","ChargingPile\u5BF9\u8C61"],
  ["/topic/piles","\u5168\u5C40\u6869\u5237\u65B0","\u6240\u6709ChargingPile"],
  ["/topic/queue/fast","\u5FEB\u5145\u961F\u5217\u53D8\u66F4","\u7B49\u5019\u533A\u5217\u8868"],
  ["/topic/queue/slow","\u6162\u5145\u961F\u5217\u53D8\u66F4","\u7B49\u5019\u533A\u5217\u8868"],
  ["/topic/sessions","\u4F1A\u8BDD\u72B6\u6001\u53D8\u66F4","ChargingSession"],
  ["/topic/bills","\u8D26\u5355\u53D8\u66F4","Bill\u5BF9\u8C61"],
],[2800,3200,3400]));children.push(tableSpacer());

// ================================================================
// 第6章 详细设计
// ================================================================
children.push(h1("\u7B2C6\u7AE0 \u8BE6\u7EC6\u8BBE\u8BA1"));

children.push(h2("6.1 \u8C03\u5EA6\u7B97\u6CD5\u8BBE\u8BA1"));
children.push(p("\u6838\u5FC3\u8C03\u5EA6\u4EE5\u6700\u5C0F\u603B\u5B8C\u6210\u65F6\u95F4(MinTotalCompletionTime)\u4E3A\u4F18\u5316\u76EE\u6807\u3002"));
children.push(h3("6.1.1 \u6700\u5C0F\u603B\u5B8C\u6210\u65F6\u95F4\u7B97\u6CD5(\u6838\u5FC3)"));
children.push(p("\u76EE\u6807\u51FD\u6570\uFF1AtotalTime = waitTime(pile) + chargeTime(request)\uFF0C\u9009\u62E9\u6700\u5C0F\u7684\u6869\u3002"));
children.push(p("\u7B97\u6CD5\u4F2A\u4EE3\u7801\uFF1A"));
children.push(codeP("function tryScheduleFromShared(type):"));
children.push(codeP("    shared = getSharedWaiting(type)"));
children.push(codeP("    if shared.isEmpty(): return"));
children.push(codeP("    firstCar = shared[0]  // \u961F\u9996\u8F66"));
children.push(codeP("    candidates = filter(pile.type==type && (AVAILABLE||OCCUPIED))"));
children.push(codeP("    if candidates.isEmpty(): return"));
children.push(codeP("    chargeTime = estimateChargeMinutes(type)"));
children.push(codeP("    // FAST: 30kWh/h, SLOW: 10kWh/h"));
children.push(codeP("    bestPile = null, bestTotal = INF"));
children.push(codeP("    for pile in candidates:"));
children.push(codeP("        if isPileQueueFull(pile): continue"));
children.push(codeP("        waitTime = computeWaitTimeForPile(pile)"));
children.push(codeP("        total = waitTime + chargeTime"));
children.push(codeP("        if total < bestTotal: bestPile=pile, bestTotal=total"));
children.push(codeP("    if bestPile.status==AVAILABLE && queue[bestPile][0]==firstCar:"));
children.push(codeP("        bestPile.status=OCCUPIED; firstCar.status=IN_PROGRESS"));
children.push(codeP("    else:"));
children.push(codeP("        assignToPile(firstCar, bestPile)"));

children.push(h3("6.1.2 \u00A78a \u6279\u91CF\u8C03\u5EA6"));
children.push(p("\u5F53\u540C\u7C7B\u578B\u7A7A\u95F2\u6869\u22652\u4E14batchSchedulingEnabled=true\u65F6\u89E6\u53D1\u3002\u8D2A\u5A6A\u5339\u914D\uFF0C\u6BCF\u6B21\u9009\u603B\u65F6\u95F4\u6700\u5C0F\u7684(\u6869,\u8F66)\u5339\u914D\u3002"));
children.push(codeP("function scheduleMultiAvailable(type):"));
children.push(codeP("    freePiles = filter(AVAILABLE && queue.empty)"));
children.push(codeP("    if freePiles.size()<2: return"));
children.push(codeP("    waiting = getSharedWaiting(type)"));
children.push(codeP("    while available.notEmpty() && remaining.notEmpty():"));
children.push(codeP("        (bestPile,bestReq)=argmin total=waitTime+chargeTime"));
children.push(codeP("        assignToPile(bestReq, bestPile)"));

children.push(h3("6.1.3 \u00A78b \u5168\u91CF\u6279\u91CF\u8C03\u5EA6"));
children.push(p("\u5F53\u7B49\u5019\u533A+\u6869\u961F\u5217\u8FBE\u5230fullBatchCapacity\u4E14fullBatchEnabled=true\u65F6\u89E6\u53D1\u3002\u4F7F\u7528LPT\u542F\u53D1\u5F0F\u4E00\u6B21\u6027\u5206\u914D\u3002"));
children.push(codeP("function scheduleFullBatch():"));
children.push(codeP("    allWaiting = getAllWaitingRequests()"));
children.push(codeP("    sortByChargeTimeDesc(allWaiting) // LPT"));
children.push(codeP("    pileLoad = [computeWaitTime(p) for p in allPiles]"));
children.push(codeP("    for req in allWaiting:"));
children.push(codeP("        idx = argmin(pileLoad) // \u6700\u5C0F\u8D1F\u8F7D\u6869"));
children.push(codeP("        assignToPile(req, allPiles[idx])"));
children.push(codeP("        pileLoad[idx] += chargeTime(req, allPiles[idx])"));

children.push(h2("6.2 \u8BA1\u8D39\u7B97\u6CD5\u8BBE\u8BA1"));
children.push(h3("6.2.1 \u5206\u65F6\u7535\u4EF7"));
children.push(p("\u4EE5\u5145\u7535\u5F00\u59CB\u65F6\u95F4\u786E\u5B9A\u7535\u4EF7\uFF1A"));
children.push(makeTable(["\u65F6\u6BB5","\u65F6\u95F4\u8303\u56F4","\u7535\u4EF7(\u5143/kWh)"],[
  ["\u5CF0(Peak)","10:00-15:00, 18:00-21:00","1.0"],
  ["\u5E73(Flat)","07:00-10:00, 15:00-18:00, 21:00-23:00","0.7"],
  ["\u8C37(Valley)","23:00-\u6B21\u65E507:00","0.4"],
],[2200,3200,1800]));children.push(tableSpacer());
children.push(codeP("chargingFee = energyConsumed \u00D7 timeOfUsePrice"));
children.push(codeP("\u4F8B\uFF1A\u5CF0\u65F6\u6BB5\u5145\u753530kWh\uFF0C\u5145\u7535\u8D39=30\u00D71.0=30.0\u5143"));

children.push(h3("6.2.2 \u670D\u52A1\u8D39"));
children.push(codeP("serviceFee = energyConsumed \u00D7 0.8"));

children.push(h3("6.2.3 \u8D85\u65F6\u505C\u8F66\u8D39"));
children.push(p("\u5145\u7535\u5B8C\u6210\u540E\u7ED9\u4E8810\u5206\u949F\u514D\u8D39\u7F13\u51B2\uFF0C\u8D85\u8FC7\u540E\u63090.5\u5143/\u5206\u949F\u8BA1\u8D39\u3002"));
children.push(codeP("overtimeFee = max(0, \u8D85\u65F6\u5206\u949F\u6570 - 10) \u00D7 0.5"));

children.push(h3("6.2.4 \u6545\u969C\u514D\u8D39\u5145\u7535"));
children.push(codeP("if (config.faultFreeCharging && session.status==FAULT_INTERRUPTED) {"));
children.push(codeP("    bill.totalAmount = 0.0;"));
children.push(codeP("}"));

children.push(h2("6.3 \u6392\u961F\u673A\u5236"));
children.push(p("\u4E24\u7EA7\u6392\u961F\u67B6\u6784\uFF1A"));
children.push(h3("\u7B2C\u4E00\u7EA7\uFF1A\u5171\u4EAB\u7B49\u5019\u533A"));
children.push(bullet("\u6240\u6709\u65B0\u8BF7\u6C42\u5148\u8FDB\u5165\u5171\u4EAB\u7B49\u5019\u533A"));
children.push(bullet("\u6309\u5FEB\u5145(FAST)/\u6162\u5145(SLOW)\u5206\u4E24\u4E2A\u961F\u5217"));
children.push(bullet("\u5206\u914DF1/F2/F3...\u6216T1/T2/T3...\u7F16\u53F7"));
children.push(bullet("\u5BB9\u91CF\u4E0A\u9650sharedWaitingCapacity(\u9ED8\u8BA420)"));
children.push(h3("\u7B2C\u4E8C\u7EA7\uFF1A\u6BCF\u6869\u72EC\u7ACB\u961F\u5217"));
children.push(bullet("\u6BCF\u6869\u7EF4\u62A4\u4E00\u4E2APileQueue\u961F\u5217"));
children.push(bullet("\u8F66\u8F86\u4ECE\u5171\u4EAB\u533A\u88AB\u8C03\u5EA6\u5206\u914D\u5230\u6869\u961F\u5217"));
children.push(bullet("\u6BCF\u6869\u6700\u591AmaxQueuePerPile(\u9ED8\u8BA42)\u8F86\u6392\u961F"));
children.push(h3("\u6545\u969C\u8F6C\u79FB\u91CD\u8C03\u5EA6"));
children.push(bullet("7a\u4F18\u5148\u7EA7\u8C03\u5EA6\uFF1A\u53D7\u5F71\u54CD\u8F66\u8F86\u6392\u961F\u9996"));
children.push(bullet("7b\u65F6\u95F4\u987A\u5E8F\u8C03\u5EA6\uFF1A\u6309\u539F\u59CB\u8FDB\u5165\u65F6\u95F4"));
children.push(bullet("7c\u6062\u590D\u91CD\u8C03\u5EA6\uFF1A\u6545\u969C\u89E3\u51B3\u540E\u7ACB\u5373\u62C9\u53D6"));

children.push(h2("6.4 \u6545\u969C\u786E\u8BA4\u5236"));
children.push(p("\u56DB\u4E2A\u6B65\u9AA4\uFF1A\u62A5(PENDING)\u2192\u786E(CONFIRMED)\u2192\u89E3(RESOLVED)/\u9A73(REJECTED)"));
children.push(boldP("\u6B65\u9AA41\u62A5(PENDING)\uFF1A","\u521B\u5EFAFaultRecord\uFF0C\u6869\u4E0D\u53D7\u5F71\u54CD"));
children.push(boldP("\u6B65\u9AA42\u786E\u8BA4(CONFIRMED)\uFF1A","\u6869\u2192FAULT\uFF0C\u4E2D\u65AD\u4F1A\u8BDD\uFF0C\u8F6C\u79FB\u961F\u5217\uFF0C\u89E6\u53D17a\u91CD\u8C03\u5EA6"));
children.push(boldP("\u6B65\u9AA43\u9A73\u56DE(REJECTED)\uFF1A","\u8BEF\u62A5\uFF0C\u6869\u4E0D\u53D7\u5F71\u54CD"));
children.push(boldP("\u6B65\u9AA44\u89E3\u51B3(RESOLVED)\uFF1A","\u6869\u2192AVAILABLE\uFF0C\u89E6\u53D17c\u91CD\u8C03\u5EA6"));

children.push(h2("6.5 \u8D85\u65F6\u505C\u8F66\u8D39\u6D41\u7A0B"));
children.push(boldP("\u9636\u6BB51\u5145\u7535\u7ED3\u675F\u65F6\uFF1A","recordExpectedLeave()\u8BB0\u5F55\u5E94\u79BB\u573A\u65F6\u95F4(endTime+10min)"));
children.push(boldP("\u9636\u6BB52\u79BB\u5F00\u65F6\uFF1A","recordActualLeave()\u8BA1\u7B97\u8D85\u65F6\u5206\u949F\u6570\u548C\u8D39\u7528"));
children.push(boldP("\u9636\u6BB53\u5B9A\u65F6\u68C0\u67E5\uFF1A","\u626B\u63CF\u672A\u79BB\u573A\u8BB0\u5F55\uFF0C\u66F4\u65B0\u8D85\u65F6\u8D39\u7528"));

children.push(h2("6.6 \u5B9A\u65F6\u4EFB\u52A1"));
children.push(makeTable(["\u4EFB\u52A1","\u9891\u7387","\u903B\u8F91"],[
  ["ArrivalTimeoutTask","\u6BCF30\u79D2","\u626B\u63CFASSIGNED\u8BF7\u6C42\uFF0C\u8D85\u8FC730\u5206\u2192TIMEOUT"],
  ["OvertimeCheckTask","\u6BCF60\u79D2","\u626B\u63CF\u672A\u79BB\u573A\uFF0C\u66F4\u65B0\u8D85\u65F6\u8D39"],
],[2400,1600,5400]));children.push(tableSpacer());

children.push(h2("6.7 \u72B6\u6001\u673A\u5B9A\u4E49"));
children.push(h3("\u5145\u7535\u8BF7\u6C42\u72B6\u6001\u673A"));
children.push(codeP("PENDING\u2192QUEUED\u2192ASSIGNED\u2192IN_PROGRESS\u2192COMPLETED"));
children.push(codeP("              |          |          |"));
children.push(codeP("              |          |          +--CANCELLED"));
children.push(codeP("              |          |          +--TIMEOUT"));
children.push(codeP("              |          +--CANCELLED"));
children.push(codeP("              +--CANCELLED"));
children.push(h3("\u4F1A\u8BDD\u72B6\u6001\u673A"));
children.push(codeP("CHARGING\u2192COMPLETED/\u2192TERMINATED/\u2192FAULT_INTERRUPTED"));
children.push(h3("\u6869\u72B6\u6001\u673A"));
children.push(codeP("AVAILABLE\u2194OCCUPIED\u2192FAULT\u2192AVAILABLE"));
children.push(codeP("AVAILABLE\u2192MAINTENANCE"));
children.push(h3("\u6545\u969C\u72B6\u6001\u673A"));
children.push(codeP("PENDING\u2192CONFIRMED\u2192RESOLVED"));
children.push(codeP("PENDING\u2192REJECTED"));
children.push(h3("\u8D26\u5355\u72B6\u6001\u673A"));
children.push(codeP("UNPAID\u2192PAID / UNPAID\u2192PARTIALLY_PAID\u2192PAID"));

children.push(h2("6.8 \u5B89\u5168\u67B6\u6784"));
children.push(h3("6.8.1 \u8BA4\u8BC1\u6D41\u7A0B"));
children.push(numbered("\u7528\u6237\u901A\u8FC7/login\u63D0\u4EA4\u7528\u6237\u540D\u548C\u5BC6\u7801"));
children.push(numbered("CustomUserDetailsService\u4ECE\u6570\u636E\u5E93\u52A0\u8F7D\u7528\u6237"));
children.push(numbered("BCryptPasswordEncoder\u9A8C\u8BC1\u5BC6\u7801"));
children.push(numbered("\u521B\u5EFASecurityUser\u5305\u88C5\u7C7B\uFF0C\u5305\u542B\u89D2\u8272"));
children.push(numbered("AuthenticationManager\u521B\u5EFA\u8BA4\u8BC1\u4EE4\u724C"));
children.push(h3("6.8.2 BCrypt\u5BC6\u7801\u52A0\u5BC6"));
children.push(codeP("@Bean public PasswordEncoder passwordEncoder() {"));
children.push(codeP("    return new BCryptPasswordEncoder();"));
children.push(codeP("}"));
children.push(h3("6.8.3 \u89D2\u8272\u6388\u6743\u77E9\u9635"));
children.push(makeTable(["\u8D44\u6E90","OWNER","ADMIN"],[
  ["/owner/**","\u2713","\u2717"],
  ["/admin/**","\u2717","\u2713"],
  ["/api/requests/**","\u2713(\u672C\u4EBA)","\u2713(\u5168\u90E8)"],
  ["/api/sessions/**","\u2713(\u672C\u4EBA)","\u2713(\u5168\u90E8)"],
  ["/api/bills/**","\u2713(\u672C\u4EBA)","\u2713(\u5168\u90E8)"],
  ["/api/faults/**","\u2713(\u62A5)","\u2713(\u5168\u90E8)"],
  ["/api/piles/**","\u2717","\u2713"],
  ["/api/config/**","\u2717","\u2713"],
  ["/api/reports/**","\u2717","\u2713"],
],[2400,1600,1600]));children.push(tableSpacer());
children.push(h3("6.8.4 \u5B89\u5168\u9632\u62A4"));
children.push(bullet("SQL\u6CE8\u5165\u9632\u62A4\uFF1AJPA\u53C2\u6570\u7ED1\u5B9A"));
children.push(bullet("XSS\u9632\u62A4\uFF1AThymeleaf\u9ED8\u8BA4HTML\u8F6C\u4E49"));
children.push(bullet("CSRF\u9632\u62A4\uFF1A\u5F00\u53D1\u73AF\u5883\u5173\u95ED\uFF0C\u751F\u4EA7\u5E94\u5F00\u542F"));

// ================================================================
// 第7章 部署与测试
// ================================================================
children.push(h1("\u7B2C7\u7AE0 \u90E8\u7F72\u4E0E\u6D4B\u8BD5"));

children.push(h2("7.1 \u73AF\u5883\u8981\u6C42"));
children.push(makeTable(["\u9879\u76EE","\u8981\u6C42","\u8BF4\u660E"],[
  ["JDK","17+","Java\u7F16\u8BD1\u76EE\u6807\u7248\u672C"],
  ["Maven","3.8+","\u9879\u76EE\u6784\u5EFA"],
  ["Node.js","18+","\u6587\u6863\u751F\u6210\u811A\u672C(\u975E\u5FC5\u987B)"],
  ["\u5185\u5B58","1GB+","Spring Boot\u8FD0\u884C"],
  ["\u7AEF\u53E3","8080","\u5E94\u7528HTTP\u7AEF\u53E3"],
],[1800,1800,5600]));children.push(tableSpacer());

children.push(h2("7.2 \u90E8\u7F72\u6B65\u9AA4"));
children.push(p([{text:"\u6B65\u9AA41\u7F16\u8BD1\uFF1A",bold:true,size:24}]));
children.push(codeP("mvn clean compile"));
children.push(p([{text:"\u6B65\u9AA42\u6D4B\u8BD5\uFF1A",bold:true,size:24}]));
children.push(codeP("mvn test  # 255\u4E2A\u6D4B\u8BD5\u5168\u90E8\u901A\u8FC7"));
children.push(p([{text:"\u6B65\u9AA43\u6253\u5305\uFF1A",bold:true,size:24}]));
children.push(codeP("mvn package -DskipTests"));
children.push(codeP("# \u751F\u6210target/charging-station-1.0.0-SNAPSHOT.jar"));
children.push(p([{text:"\u6B65\u9AA44\u542F\u52A8\uFF1A",bold:true,size:24}]));
children.push(codeP("java -jar target/charging-station-1.0.0-SNAPSHOT.jar"));
children.push(codeP("# \u6216 mvn spring-boot:run"));
children.push(p([{text:"\u6B65\u9AA45\u8BBF\u95EE\uFF1A",bold:true,size:24}]));
children.push(codeP("http://localhost:8080 - \u9996\u9875"));
children.push(codeP("http://localhost:8080/h2-console - H2\u63A7\u5236\u53F0"));
children.push(codeP("http://localhost:8080/admin/dashboard - \u4E2D\u63A7\u9762\u677F"));
children.push(codeP("http://localhost:8080/owner/dashboard - \u8F66\u4E3B\u4EEA\u8868\u76D8"));

children.push(h2("7.3 \u6F14\u793A\u8D26\u53F7"));
children.push(makeTable(["\u7528\u6237\u540D","\u5BC6\u7801","\u89D2\u8272","\u59D3\u540D","\u8F66\u8F86"],[
  ["admin","admin","ADMIN","\u7BA1\u7406\u5458","\u65E0"],
  ["owner","owner","OWNER","\u5F20\u4E09","\u4EACA12345(\u7279\u65AF\u62C9Model3), \u4EACB67890(\u6BD4\u4E9A\u8FEA\u6C49)"],
  ["owner2","owner2","OWNER","\u674E\u56DB","\u4EACC11111(\u851A\u6765ES6)"],
],[1600,1600,1200,1200,4000]));children.push(tableSpacer());

children.push(h2("7.4 \u6D4B\u8BD5\u67B6\u6784"));
children.push(p("\u9879\u76EE\u5171\u542B255\u4E2A\u6D4B\u8BD5\u7528\u4F8B\uFF0C\u8986\u76D6\u5355\u5143\u6D4B\u8BD5\u3001WebMvcTest\u3001\u96C6\u6210\u6D4B\u8BD5\u548C\u5E76\u53D1\u6D4B\u8BD5\u56DB\u4E2A\u5C42\u6B21\u3002"));
children.push(bullet("\u5355\u5143\u6D4B\u8BD5\uFF1A\u6BCF\u4E2AService\u7C7B\u72EC\u7ACB\u6D4B\u8BD5\uFF0CMockito\u6A21\u62DF\u4F9D\u8D56"));
children.push(bullet("WebMvcTest\uFF1AController\u5C42\u5207\u7247\u6D4B\u8BD5\uFF0C\u9A8C\u8BC1\u8DEF\u7531\u3001\u53C2\u6570\u7ED1\u5B9A\u3001\u89C6\u56FE\u3001\u6743\u9650"));
children.push(bullet("\u96C6\u6210\u6D4B\u8BD5\uFF1AEndToEndTest\u6A21\u62DF\u5B8C\u6574\u4E1A\u52A1\u6D41\u7A0B"));
children.push(bullet("\u5E76\u53D1\u6D4B\u8BD5\uFF1AConcurrentTest\u6A21\u62DF\u591A\u7EBF\u7A0B\u7ADE\u4E89\u6761\u4EF6"));

children.push(h2("7.5 \u6D4B\u8BD5\u8986\u76D6\u603B\u8868"));
children.push(makeTable(["\u6D4B\u8BD5\u7C7B","\u6570\u91CF","\u7C7B\u522B"],[
  ["BillingServiceTest","15","\u5355\u5143"],
  ["BillingServiceExtendedTest","10","\u6269\u5C55"],
  ["SchedulingServiceTest","12","\u5355\u5143"],
  ["SchedulingServiceExtendedTest","8","\u6269\u5C55"],
  ["RequestServiceTest","10","\u5355\u5143"],
  ["RequestServiceExtendedTest","8","\u6269\u5C55"],
  ["SessionServiceTest","12","\u5355\u5143"],
  ["SessionServiceExtendedTest","8","\u6269\u5C55"],
  ["QueueServiceTest","8","\u5355\u5143"],
  ["FaultServiceTest","10","\u5355\u5143"],
  ["FaultServiceExtendedTest","8","\u6269\u5C55"],
  ["OvertimeServiceTest","8","\u5355\u5143"],
  ["OvertimeServiceExtendedTest","6","\u6269\u5C55"],
  ["PileServiceTest","8","\u5355\u5143"],
  ["VehicleServiceTest","6","\u5355\u5143"],
  ["UserServiceTest","6","\u5355\u5143"],
  ["ReportServiceTest","6","\u5355\u5143"],
  ["ConfigServiceTest","6","\u5355\u5143"],
  ["ChargingDetailServiceTest","6","\u5355\u5143"],
  ["AdminControllerTest","30","WebMvcTest"],
  ["OwnerControllerTest","20","WebMvcTest"],
  ["ApiCoreControllerTest","15","WebMvcTest"],
  ["ApiOperationControllerTest","15","WebMvcTest"],
  ["ApiQueryControllerTest","10","WebMvcTest"],
  ["EndToEndTest","3","\u96C6\u6210"],
  ["ConcurrentTest","1","\u5E76\u53D1"],
],[3200,1200,1800]));children.push(tableSpacer());

children.push(h2("7.6 JaCoCo \u8986\u76D6\u7387\u62A5\u544A"));
children.push(codeP("mvn clean test jacoco:report"));
children.push(codeP("# \u62A5\u544A\u8DEF\u5F84\uFF1Atarget/site/jacoco/index.html"));
children.push(makeTable(["\u5305","\u6307\u4EE4","\u884C","\u5206\u652F","\u65B9\u6CD5"],[
  ["com.bupt.charging","52.3%","50.0%","-","33.3%"],
  ["com.bupt.charging.common","34.0%","44.0%","50.0%","42.9%"],
  ["com.bupt.charging.config","90.8%","89.9%","65.5%","88.5%"],
  ["com.bupt.charging.controller","90.0%","89.6%","78.0%","85.5%"],
  ["com.bupt.charging.controller.api","97.1%","97.6%","100.0%","89.6%"],
  ["com.bupt.charging.entity","30.9%","21.9%","0.0%","26.0%"],
  ["com.bupt.charging.repository","0.0%","0.0%","-","0.0%"],
  ["com.bupt.charging.service","83.0%","81.1%","72.7%","84.1%"],
  ["TOTAL","71.4%","68.8%","62.1%","67.0%"],
],[3200,1800,1800,1800,1800]));children.push(tableSpacer());
children.push(p("\u8BF4\u660E\uFF1A\u603B\u6307\u4EE4\u8986\u76D6\u738771.4%\uFF0C\u6838\u5FC3service\u5C42"+"83%+\uFF0Ccontroller\u5C42\u226590%\uFF0CAPI\u63A7\u5236\u5668\u226597%\u3002"));

// ================================================================
// 生成文档
// ================================================================

console.log("Building document with " + children.length + " children...");

const doc = new Document({
  styles: {
    default: { document: { run: { font: "Arial", size: 24 } } },
    paragraphStyles: [
      { id:"Heading1", name:"Heading 1", basedOn:"Normal", next:"Normal", quickFormat:true,
        run:{ size:32, bold:true, font:"Arial", color:"1F3864" },
        paragraph:{ spacing:{ before:360, after:200 }, pageBreakBefore:true } },
      { id:"Heading2", name:"Heading 2", basedOn:"Normal", next:"Normal", quickFormat:true,
        run:{ size:26, bold:true, font:"Arial", color:"2E75B6" },
        paragraph:{ spacing:{ before:240, after:160 } } },
      { id:"Heading3", name:"Heading 3", basedOn:"Normal", next:"Normal", quickFormat:true,
        run:{ size:22, bold:true, font:"Arial", color:"404040" },
        paragraph:{ spacing:{ before:200, after:120 } } },
    ],
  },
  numbering: {
    config: [
      { reference:"bullets", levels:[{ level:0, format:LevelFormat.BULLET, text:"\u2022", alignment:AlignmentType.LEFT }] },
      { reference:"numbers", levels:[{ level:0, format:LevelFormat.DECIMAL, text:"%1.", alignment:AlignmentType.LEFT }] },
    ],
  },
  sections: [{
    properties: {
      page: {
        size: { width:11906, height:16838 },
        margin: { top:1440, right:1440, bottom:1440, left:1440 },
      },
    },
    headers: {
      default: new Header({
        children: [new Paragraph({
          alignment: AlignmentType.LEFT,
          children: [new TextRun({ text:"BUPT \u667A\u80FD\u5145\u7535\u6869\u8C03\u5EA6\u8BA1\u8D39\u7CFB\u7EDF", size:18, color:"808080", font:"Arial" })],
        })],
      }),
    },
    footers: {
      default: new Footer({
        children: [new Paragraph({
          alignment: AlignmentType.CENTER,
          children: [new TextRun({ children:[PageNumber.CURRENT], size:18, color:"808080", font:"Arial" })],
        })],
      }),
    },
    children: children,
  }],
});

const outputPath = "/root/.qwenpaw/workspaces/HuangJin/bupt-charging/docs/\u9879\u76EE\u6587\u6863_\u91CD\u5199\u7248.docx";

Packer.toBuffer(doc).then(function(buf) {
  fs.writeFileSync(outputPath, buf);
  console.log("\u2705 \u6587\u6863\u751F\u6210\u5B8C\u6210: " + outputPath);
  console.log("   \u6587\u4EF6\u5927\u5C0F: " + (buf.length / 1024).toFixed(1) + " KB");
  console.log("   \u5171 " + children.length + " \u4E2A\u6587\u6863\u5143\u7D20");
}).catch(function(err) {
  console.error("\u274C \u751F\u6210\u5931\u8D25:", err);
  process.exit(1);
});
