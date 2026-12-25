// Membuat ulang docs/readme/*.png dari docs/screenshots/ dan gambar.html.
//
// Usage: node tools/readme/render.mjs
// shortcut: judul sampul memakai font Sitka bawaan Windows, ganti fontnya kalau dirender di OS lain

import { execFileSync } from "node:child_process";
import { mkdtempSync, rmSync, statSync } from "node:fs";
import { tmpdir } from "node:os";
import path from "node:path";
import { pathToFileURL } from "node:url";

const chrome = process.env.CHROME || "C:/Program Files/Google/Chrome/Application/chrome.exe";
const page = pathToFileURL(path.join(import.meta.dirname, "gambar.html")).href;
const outDir = path.resolve(import.meta.dirname, "../../docs/readme");
const profile = mkdtempSync(path.join(tmpdir(), "readme-"));
const heights = { "sampul-terang": 700, "sampul-gelap": 700, "jatah-terang": 390, "jatah-gelap": 390, pantau: 680, rencana: 560, kartu: 680, konfirmasi: 560 };

const started = Date.now();
for (const [name, height] of Object.entries(heights)) {
  const file = path.join(outDir, `${name}.png`);
  execFileSync(chrome, [
    "--headless=new", "--disable-gpu", "--hide-scrollbars", "--allow-file-access-from-files",
    `--user-data-dir=${profile}`, "--default-background-color=00000000", "--force-device-scale-factor=1.5",
    `--window-size=1280,${height}`, "--virtual-time-budget=3000", `--screenshot=${file}`, `${page}#${name}`,
  ], { stdio: "ignore" });
  // Chrome keluar dengan kode 0 walau gagal menulis file.
  if (statSync(file).mtimeMs < started - 2000) throw new Error(`${name}.png tidak diperbarui`);
}
rmSync(profile, { recursive: true, force: true, maxRetries: 5 });
