// Deletes whole top-level function blocks (including the preceding comment
// banner / JSDoc) by name. Brace-aware, so nested braces, strings, templates and
// regex-ish content never confuse it.

import { readFileSync, writeFileSync } from "node:fs";

const [, , file, ...names] = process.argv;
const targets = new Set(names);
let src = readFileSync(file, "utf8");

const isWord = (c) => /[\w$]/.test(c);

function skipString(s, i) {
  const quote = s[i];
  let j = i + 1;
  while (j < s.length) {
    if (s[j] === "\\") { j += 2; continue; }
    if (s[j] === quote) return j + 1;
    j += 1;
  }
  return s.length;
}

function skipTemplate(s, i) {
  let j = i + 1;
  while (j < s.length) {
    if (s[j] === "\\") { j += 2; continue; }
    if (s[j] === "`") return j + 1;
    if (s[j] === "$" && s[j + 1] === "{") {
      j = skipBraces(s, j + 2) + 1;
      continue;
    }
    j += 1;
  }
  return s.length;
}

// `i` points just after an opening brace; returns the index of its match.
function skipBraces(s, i) {
  let depth = 1;
  while (i < s.length) {
    const c = s[i];
    if (c === "'" || c === '"') { i = skipString(s, i); continue; }
    if (c === "`") { i = skipTemplate(s, i); continue; }
    if (c === "/" && s[i + 1] === "/") { const nl = s.indexOf("\n", i); i = nl === -1 ? s.length : nl; continue; }
    if (c === "/" && s[i + 1] === "*") { const end = s.indexOf("*/", i + 2); i = end === -1 ? s.length : end + 2; continue; }
    if (c === "{") depth += 1;
    else if (c === "}") { depth -= 1; if (depth === 0) return i; }
    i += 1;
  }
  return s.length;
}

function removeBlock(name) {
  const re = new RegExp(`(?:^|\\n)(?:(?:async )?function ${name}\\s*\\()`, "g");
  const match = re.exec(src);
  if (!match) return false;
  const fnStart = match.index + (src[match.index] === "\n" ? 1 : 0);

  // Walk back over an attached comment block (JSDoc, banner, or // lines).
  let start = fnStart;
  const before = src.slice(0, fnStart);
  const lines = before.split("\n");
  let back = lines.length - 1;
  while (back >= 0) {
    const line = lines[back].trim();
    if (line === "" || line.startsWith("//") || line.startsWith("/*") || line.startsWith("*") || line.endsWith("*/")) {
      back -= 1;
      continue;
    }
    break;
  }
  // Only accept the trimmed comment if it actually contains a comment line.
  const candidate = lines.slice(back + 1).join("\n");
  if (candidate.includes("//") || candidate.includes("/*")) start = before.length - candidate.length;

  // Find the body brace, skipping the parameter list (which may destructure).
  let parenAt = src.indexOf("(", fnStart);
  let depth = 1;
  let i = parenAt + 1;
  while (i < src.length && depth > 0) {
    const c = src[i];
    if (c === "'" || c === '"') { i = skipString(src, i); continue; }
    if (c === "`") { i = skipTemplate(src, i); continue; }
    if (c === "(") depth += 1;
    else if (c === ")") depth -= 1;
    i += 1;
  }
  const braceAt = src.indexOf("{", i - 1);
  const fnEnd = skipBraces(src, braceAt + 1);
  let end = fnEnd + 1;
  while (src[end] === "\n") end += 1;

  src = src.slice(0, start) + src.slice(end);
  return true;
}

let removed = 0;
for (const name of targets) {
  if (removeBlock(name)) removed += 1;
  else console.error("not found:", name);
}
writeFileSync(file, src);
console.log(`removed ${removed}/${targets.size} blocks from ${file}`);
