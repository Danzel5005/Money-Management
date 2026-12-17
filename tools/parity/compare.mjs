// Diffs two capture runs. Non-zero exit when any captured state differs.

import { readdir, readFile } from "node:fs/promises";
import path from "node:path";

const [before, after] = process.argv.slice(2).map((p) => path.resolve(p));
if (!before || !after) {
  console.error("usage: node tools/parity/compare.mjs <beforeDir> <afterDir>");
  process.exit(2);
}

const htmlFiles = async (dir) =>
  (await readdir(dir)).filter((f) => f.endsWith(".html")).sort();
const textFiles = async (dir) =>
  (await readdir(dir)).filter((f) => f.endsWith(".json") && f !== "_manifest.json").sort();

const normalise = (html) => html.replace(/\s+/g, " ").trim();

let failed = 0;
const a = await htmlFiles(before);
const b = await htmlFiles(after);
const names = [...new Set([...a, ...b])].sort();

for (const name of names) {
  if (!a.includes(name) || !b.includes(name)) {
    console.log(`MISSING ${name} (before=${a.includes(name)} after=${b.includes(name)})`);
    failed += 1;
    continue;
  }
  const left = normalise(await readFile(path.join(before, name), "utf8"));
  const right = normalise(await readFile(path.join(after, name), "utf8"));
  if (left !== right) {
    failed += 1;
    const at = [...left].findIndex((ch, i) => ch !== right[i]);
    console.log(`DIFF ${name} at char ${at}`);
    console.log(`  before: ${left.slice(Math.max(0, at - 90), at + 140)}`);
    console.log(`  after : ${right.slice(Math.max(0, at - 90), at + 140)}`);
  }
}

for (const name of await textFiles(before)) {
  if (!(await textFiles(after)).includes(name)) continue;
  const left = (await readFile(path.join(before, name), "utf8")).replace(/\s+/g, " ").trim();
  const right = (await readFile(path.join(after, name), "utf8")).replace(/\s+/g, " ").trim();
  if (left !== right) {
    failed += 1;
    console.log(`DIFF ${name}`);
    console.log(`  before: ${left}`);
    console.log(`  after : ${right}`);
  }
}

console.log(failed ? `\n${failed} state(s) differ` : `\nall ${names.length} states identical`);
process.exit(failed ? 1 : 0);
