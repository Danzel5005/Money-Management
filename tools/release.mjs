// Dipanggil rilis.bat: periksa, naikkan versi, commit, lalu push main + tag.
// APK dibangun dan diterbitkan GitHub Actions (.github/workflows/release.yml).
import { execFileSync, spawnSync } from "node:child_process";
import { createInterface } from "node:readline";
import { fileURLToPath } from "node:url";
import { changelogSection, readVersion, writeVersion } from "./version.mjs";

const root = fileURLToPath(new URL("..", import.meta.url));
const git = (...args) => execFileSync("git", args, { cwd: root, encoding: "utf8", stdio: ["ignore", "pipe", "pipe"] }).trimEnd();
function stop(message) {
  console.error(`\n[BERHENTI] ${message}`);
  process.exit(1);
}

const lines = createInterface({ input: process.stdin })[Symbol.asyncIterator]();
const ask = async (question) => {
  process.stdout.write(question);
  return ((await lines.next()).value ?? "").trim();
};
const parse = (version) => version.split(".").map(Number);
const newer = (a, b) => {
  const [x, y] = [parse(a), parse(b)];
  const i = x.findIndex((n, k) => n !== y[k]);
  return i >= 0 && x[i] > y[i];
};

async function main() {
  if (git("branch", "--show-current") !== "main") stop("Pindah dulu ke branch main: git switch main");
  console.log("Memeriksa GitHub...");
  git("fetch", "origin", "main");
  if (Number(git("rev-list", "--count", "HEAD..origin/main")) > 0) stop("GitHub punya commit yang belum ada di sini. Jalankan: git pull");

  const published = [...git("ls-remote", "--tags", "origin").matchAll(/refs\/tags\/v(\d+\.\d+\.\d+)$/gm)].map((m) => m[1]);
  const latest = published.reduce((a, b) => (newer(b, a) ? b : a), "0.0.0");
  const current = readVersion();

  let version = current.name;
  if (!newer(version, latest)) {
    const [major, minor, patch] = parse(latest);
    const next = `${major}.${minor}.${patch + 1}`;
    version = (await ask(`Versi terakhir di GitHub: ${latest}\nVersi baru [${next}]: `)).replace(/^v/i, "") || next;
  }
  if (!/^\d+\.\d+\.\d+$/.test(version)) stop(`Format versi "${version}" salah. Contoh: 2.2.1`);
  if (!newer(version, latest)) stop(`Versi ${version} harus lebih tinggi dari ${latest}.`);
  const tag = `v${version}`;
  if (!changelogSection(version)) stop(`CHANGELOG.md belum punya bagian "## ${version} (tanggal)". Tambahkan dulu di paling atas.`);

  // Berkas baru di folder aplikasi yang lupa di-add membuat build GitHub berbeda dari yang diuji di sini.
  const untracked = git("ls-files", "--others", "--exclude-standard", "--directory").split("\n").filter(Boolean);
  const forgotten = untracked.filter((path) => /^"?(android-kotlin|tools|\.github)\//.test(path));
  if (forgotten.length) stop(`Berkas baru ini belum masuk Git:\n${forgotten.join("\n")}\nJalankan git add untuk berkas itu, lalu ulangi.`);

  console.log(`\nMenyiapkan rilis ${tag}`);
  if (version !== current.name) writeVersion({ name: version, code: current.code + 1 });
  const env = { ...process.env, TZ: "Asia/Jakarta" };
  const gradlew = process.platform === "win32" ? ".\\gradlew.bat" : "sh ./gradlew";
  if (spawnSync(`${gradlew} testDebugUnitTest`, { cwd: `${root}/android-kotlin`, stdio: ["ignore", "inherit", "inherit"], shell: true, env }).status !== 0) {
    stop("Tes gagal. Belum ada yang di-commit.");
  }

  const changes = git("status", "--short", "--untracked-files=no");
  console.log(`\nBerkas yang akan di-commit:\n${changes || "(tidak ada, semua sudah di-commit)"}`);
  if (untracked.length) console.log(`\nTidak ikut, karena belum masuk Git:\n${untracked.join("\n")}`);
  console.log(`\nSetelah ini ${tag} terbit otomatis dan ditawarkan ke SEMUA HP versi 2.2.0 ke atas.`);
  if ((await ask(`Ketik ${version} untuk merilis, atau Enter untuk batal: `)) !== version) stop("Dibatalkan. Belum ada yang di-commit atau di-push.");

  if (changes) {
    git("add", "-u");
    git("commit", "-m", `Rilis ${tag}`);
  }
  git("tag", "-f", tag); // -f: sisa tag lokal dari percobaan yang gagal di-push
  console.log("Mengirim ke GitHub...");
  git("push", "--atomic", "origin", "main", `refs/tags/${tag}`);
  console.log(`\n[SELESAI] ${tag} dikirim. GitHub sedang membuat APK; pantau di tab Actions.`);
}

main().then(() => process.exit(0), (err) => stop(err.stderr?.toString().trim() || err.message));
