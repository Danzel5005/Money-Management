// Moves the controller's session variables onto the shared `ui` object.
// String-, template- and comment-aware so "today" as a value is never renamed.

import { readFileSync, writeFileSync } from "node:fs";

const NAMES = [
  "today", "activeView", "calendarDate", "editingExpenseId", "editingTransferId",
  "transferDraft", "transferDatePickerOpen", "transferDatePickerMonth", "modalType",
  "editingWalletId", "editingCategoryType", "editingCategoryName", "confirmationAction",
  "selectedWalletId", "homeWalletId", "reportWalletId", "showWalletBalances",
  "reportRange", "reportPeriod", "listLimit", "reportType", "reportFrom", "reportTo",
  "notifyPermission", "greetingDraft", "addTimeDraft", "timePicker", "lastRenderedModal",
  "modalDirty", "modalDraft", "sidebarCollapsed", "backupStatus",
  "autoCaptureDebugEnabled", "currentTheme", "currentFont", "undoAction",
];
const SET = new Set(NAMES);

const file = process.argv[2];
const src = readFileSync(file, "utf8");

const isWord = (c) => /[\w$]/.test(c);
const rename = (word) => (SET.has(word) ? `ui.${word}` : word);

// Reads a template literal starting at `i` (pointing at the backtick).
function readTemplate(s, i) {
  let out = "`";
  i += 1;
  while (i < s.length) {
    const c = s[i];
    if (c === "\\") { out += s.slice(i, i + 2); i += 2; continue; }
    if (c === "`") return [out + "`", i + 1];
    if (c === "$" && s[i + 1] === "{") {
      const [expr, next] = readCode(s, i + 2, true);
      out += "${" + expr + "}";
      i = next;
      continue;
    }
    out += c;
    i += 1;
  }
  return [out, i];
}

// Reads code until EOF, or until the unmatched `}` when `stopAtBrace` is set.
function readCode(s, i, stopAtBrace = false) {
  let out = "";
  let depth = 0;
  while (i < s.length) {
    const c = s[i];
    const n = s[i + 1];

    if (c === "/" && n === "/") {
      const end = s.indexOf("\n", i);
      const stop = end === -1 ? s.length : end;
      out += s.slice(i, stop);
      i = stop;
      continue;
    }
    if (c === "/" && n === "*") {
      const end = s.indexOf("*/", i + 2);
      const stop = end === -1 ? s.length : end + 2;
      out += s.slice(i, stop);
      i = stop;
      continue;
    }
    if (c === "'" || c === '"') {
      let j = i + 1;
      while (j < s.length) {
        if (s[j] === "\\") { j += 2; continue; }
        if (s[j] === c) { j += 1; break; }
        j += 1;
      }
      out += s.slice(i, j);
      i = j;
      continue;
    }
    if (c === "`") {
      const [text, next] = readTemplate(s, i);
      out += text;
      i = next;
      continue;
    }
    if (isWord(c)) {
      let j = i;
      while (j < s.length && isWord(s[j])) j += 1;
      const word = s.slice(i, j);
      out += s[i - 1] === "." || s[i - 1] === "'" || s[i - 1] === '"' ? word : rename(word);
      i = j;
      continue;
    }
    if (stopAtBrace) {
      if (c === "{") depth += 1;
      if (c === "}") {
        if (depth === 0) return [out, i + 1];
        depth -= 1;
      }
    }
    out += c;
    i += 1;
  }
  return [out, i];
}

const [rewritten, end] = readCode(src, 0);
if (end !== src.length) {
  console.error("tokenizer stopped early at", end, "of", src.length);
  process.exit(1);
}
writeFileSync(file, rewritten);
console.log("rewrote", file);
