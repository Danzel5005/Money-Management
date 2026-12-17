// Flags identifiers used but never imported/declared in a module — the exact
// failure mode a refactor introduces. Heuristic: collect imported + declared
// names plus known globals, then report calls/refs to unknown bare identifiers.
import { readFileSync } from "node:fs";
import { readdirSync } from "node:fs";

const dir = "src";
const files = readdirSync(dir).filter((f) => f.endsWith(".js") && !f.includes(".test."));
const KEYWORDS = new Set(["if","for","while","switch","catch","return","typeof","function","else","do","try","new","await","async","of","in","delete","void","yield","throw","case","default","break","continue","instanceof","class","extends","super","this"]);
const GLOBALS = new Set(["window","document","console","localStorage","navigator","crypto","URL","Blob","FormData",
  "Notification","Intl","Date","Math","Number","String","Array","Object","Map","Set","JSON","Intl","Promise","Error",
  "setTimeout","clearTimeout","setInterval","requestAnimationFrame","structuredClone","CSS","globalThis","undefined",
  "true","false","null","self","Symbol","Boolean","isNaN","parseInt","parseFloat","fetch","RegExp","HTMLElement",
  "Event","CustomEvent","CanvasRenderingContext2D","Image","location","history","screen","performance","AbortController",
  "Uint8Array","TextEncoder","TextDecoder","Infinity","NaN","BigInt","WeakMap","WeakSet","Proxy","Reflect"]);

let bad = 0;
for (const file of files) {
  const src = readFileSync(`${dir}/${file}`, "utf8")
    .replace(/\/\*[\s\S]*?\*\//g, " ")
    .replace(/(^|[^:])\/\/[^\n]*/g, "$1 ")
    .replace(/`[^`]*`/g, '""');
  const known = new Set(GLOBALS);
  // imports
  for (const m of src.matchAll(/import\s+([\s\S]*?)\s+from\s+["'][^"']+["']/g)) {
    const spec = m[1];
    for (const part of spec.matchAll(/\{([\s\S]*?)\}/g)) {
      for (const name of part[1].split(",")) {
        const clean = name.trim().split(/\s+as\s+/).pop().trim();
        if (clean) known.add(clean);
      }
    }
    const def = spec.replace(/\{[\s\S]*?\}/g, "").replace(/,/g, "").trim();
    if (def && !def.startsWith("*")) known.add(def);
    const ns = spec.match(/\*\s+as\s+(\w+)/);
    if (ns) known.add(ns[1]);
  }
  // declarations
  for (const m of src.matchAll(/(?:^|\s)(?:function|const|let|var|class)\s+([A-Za-z_$][\w$]*)/g)) known.add(m[1]);
  for (const m of src.matchAll(/(?:function\s*[\w$]*\s*)?\(([^)]*)\)\s*(?:=>|\{)/g)) {
    for (const p of m[1].split(",")) {
      const n = p.trim().split(/[=:]/)[0].trim().replace(/^\.\.\./, "");
      if (/^[A-Za-z_$][\w$]*$/.test(n)) known.add(n);
    }
  }
  for (const m of src.matchAll(/catch\s*\(\s*([\w$]+)/g)) known.add(m[1]);
  for (const m of src.matchAll(/(?:const|let|var)\s*\{([^}]*)\}/g)) {
    for (const n of m[1].split(",")) {
      const c = n.trim().split(":").pop().trim();
      if (/^[A-Za-z_$][\w$]*$/.test(c)) known.add(c);
    }
  }

  // Find call sites of bare identifiers followed by "("
  const used = new Set();
  for (const m of src.matchAll(/(?<![.\w$])([A-Za-z_$][\w$]*)\s*\(/g)) used.add(m[1]);
  for (const m of src.matchAll(/(?<![.\w$])([A-Za-z_$][\w$]*)\s*(?=\?\.)/g)) used.add(m[1]);

  const missing = [...used].filter((n) => !known.has(n) && !KEYWORDS.has(n));
  if (missing.length) {
    console.log(`${file}: ${missing.join(", ")}`);
    bad += missing.length;
  }
}
console.log(bad ? `\n${bad} possibly-undefined reference(s)` : "\nno undefined references found");
