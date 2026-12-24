// Versi aplikasi ada di satu tempat: android-kotlin/app/build.gradle.
import { readFileSync, writeFileSync } from "node:fs";

const gradle = new URL("../android-kotlin/app/build.gradle", import.meta.url);
const NAME = /(versionName\s+")(\d+\.\d+\.\d+)(")/;
const CODE = /(versionCode\s+)(\d+)/;

export function readVersion() {
  const text = readFileSync(gradle, "utf8");
  return { name: text.match(NAME)[2], code: Number(text.match(CODE)[2]) };
}

export function writeVersion({ name, code }) {
  const text = readFileSync(gradle, "utf8");
  writeFileSync(gradle, text.replace(NAME, `$1${name}$3`).replace(CODE, `$1${code}`));
}

/** Bagian CHANGELOG.md milik satu versi, atau undefined. Judulnya "## 2.2.0 (tanggal)". */
export function changelogSection(version) {
  const text = readFileSync(new URL("../CHANGELOG.md", import.meta.url), "utf8").replace(/\r\n/g, "\n");
  return text.split(/^(?=## )/m).find((part) => part.split("\n", 1)[0].split(/\s+/)[1] === version)?.trim();
}
