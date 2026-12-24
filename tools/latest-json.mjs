// Mencetak latest.json untuk sebuah APK. Dibaca aplikasi lewat UpdateManifest.kt.
import { createHash } from "node:crypto";
import { readFileSync } from "node:fs";
import { readVersion } from "./version.mjs";

const apk = readFileSync(process.argv[2]);
const { name, code } = readVersion();
console.log(JSON.stringify({
  versionCode: code,
  versionName: name,
  size: apk.length,
  sha256: createHash("sha256").update(apk).digest("hex"),
}, null, 2));
