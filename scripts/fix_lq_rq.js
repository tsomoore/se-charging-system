/**
 * fix_lq_rq.js — 修复JS文件中所有 LQ/RQ 模板残留
 * 将字符串中的字面"LQ"/"RQ"替换为中文双引号Unicode转义
 */
const fs = require("fs");

const filePath = __dirname + "/generate_doc_v3.js";
let content = fs.readFileSync(filePath, "utf8");

// Replace literal LQ and RQ text inside JS strings
// Pattern: LQ appears as " LQ " (with spaces) inside string literals
// We need to replace: " LQ " with " \u201C" and " RQ " with "\u201D "
// But only when they're literal text, not part of variable usage

// List of specific replacements - text patterns to find
const replacements = [
  // Use case steps with LQ/RQ as literal text
  [" LQ ", " \u201C"],
  [" RQ ", "\u201D "],
  ["LQ ", "\u201C"],
  [" RQ", "\u201D"],
];

let count = 0;
// We need to be careful: we want to replace LQ/RQ inside JS strings
// but NOT when used as variables in concatenation (+ LQ +)
// Strategy: replace only where LQ/RQ appears after Chinese characters
// or at the start of string content

// Safer approach: replace specific patterns
// Pattern: "× LQ" -> "× \u201C"
// Pattern: "RQ." -> "\u201D."

// Actually, let me count occurrences first
const lqMatches = content.match(/ LQ /g) || [];
const rqMatches = content.match(/ RQ /g) || [];
console.log(`Found ${lqMatches.length} LQ occurrences, ${rqMatches.length} RQ occurrences`);

// Do a line-by-line replacement that only touches literal text
const lines = content.split("\n");
let changedLines = [];

lines.forEach((line, i) => {
  let newLine = line;
  
  // Only process lines that contain "LQ" or "RQ" as literal text
  // Skip lines where LQ/RQ are used as JS variables (+ LQ +)
  if (line.includes(" LQ ") && !line.includes("+ LQ +")) {
    // Replace LQ with \u201C (Chinese left double quote)
    newLine = newLine.replace(/ LQ /g, " \u201C");
  }
  if (line.includes("LQ ") && !line.includes("+ LQ +") && newLine !== line) {
    newLine = newLine.replace(/LQ /g, "\u201C");
  }
  
  if (line.includes(" RQ ") && !line.includes("+ RQ +")) {
    newLine = newLine.replace(/ RQ /g, "\u201D ");
  }
  if (line.includes(" RQ") && !line.includes("+ RQ +") && newLine !== line) {
    // Be more careful: RQ at end of string might be "... RQ"
    newLine = newLine.replace(/ RQ/g, "\u201D");
  }
  
  if (newLine !== line) {
    changedLines.push(i + 1);
  }
  lines[i] = newLine;
});

content = lines.join("\n");
fs.writeFileSync(filePath, content, "utf8");
console.log(`Changed ${changedLines.length} lines: ${changedLines.join(", ")}`);
console.log("Done.");
