// Dipanggil rilis.bat: periksa, naikkan versi, commit, lalu push branch + tag.
// Branch main merilis versi stabil, branch beta merilis versi beta.
// APK dibangun dan diterbitkan GitHub Actions (.github/workflows/release.yml).
import { execFileSync, spawnSync } from "node:child_process";
import { createInterface } from "node:readline";
import { fileURLToPath } from "node:url";
import { VERSION, changelogSection, isBeta, newer, readVersion, writeVersion } from "./version.mjs";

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
const highest = (versions) => versions.reduce((a, b) => (newer(b, a) ? b : a), "0.0.0");

/** versionCode di main dan beta jalan sendiri-sendiri, padahal Android butuh satu urutan. */
async function publishedCode() {
  const base = "https://github.com/Danzel5005/Money-Management/releases";
  const codes = await Promise.all(["latest/download", "download/jalur-beta"].map(async (path) => {
    const response = await fetch(`${base}/${path}/latest.json`);
    if (response.status === 404) return 0; // belum pernah ada beta
    if (!response.ok) stop(`latest.json di GitHub tidak terbaca (HTTP ${response.status}). Coba lagi nanti.`);
    return (await response.json()).versionCode;
  }));
  return Math.max(...codes);
}

async function main() {
  const branch = git("branch", "--show-current");
  if (branch !== "main" && branch !== "beta") stop("Pindah dulu ke branch main (rilis stabil) atau beta (rilis beta): git switch main");
  const beta = branch === "beta";
  console.log(`Rilis ${beta ? "BETA" : "STABIL"} dari branch ${branch}. Memeriksa GitHub...`);
  // Branch beta yang baru dibuat belum ada di GitHub.
  if (git("ls-remote", "--heads", "origin", `refs/heads/${branch}`)) {
    git("fetch", "origin", branch);
    if (Number(git("rev-list", "--count", "HEAD..FETCH_HEAD")) > 0) stop("GitHub punya commit yang belum ada di sini. Jalankan: git pull");
  }

  const published = [...git("ls-remote", "--tags", "origin").matchAll(/refs\/tags\/v(\S+)$/gm)].map((m) => m[1]).filter((name) => VERSION.test(name));
  const stable = highest(published.filter((name) => !isBeta(name)));
  // Versi stabil hanya dibandingkan dengan stabil: 2.4.1 boleh terbit walau 2.5.0-beta.1 sudah ada.
  const latest = beta ? highest(published) : stable;
  const current = readVersion();

  let version = current.name;
  if (!newer(version, latest) || isBeta(version) !== beta) {
    const [core, number] = latest.split("-beta.");
    const [major, minor, patch] = core.split(".").map(Number);
    // Setelah branch beta digabung ke main: 2.5.0-beta.3 menjadi 2.5.0.
    const finished = current.name.split("-beta.")[0];
    const next = beta ? (number ? `${core}-beta.${Number(number) + 1}` : `${major}.${minor + 1}.0-beta.1`)
      : newer(finished, latest) ? finished : `${major}.${minor}.${patch + 1}`;
    version = (await ask(`Versi terakhir di GitHub: ${latest}\nVersi baru [${next}]: `)).replace(/^v/i, "") || next;
  }
  if (!VERSION.test(version) || isBeta(version) !== beta) stop(`Format versi "${version}" salah untuk branch ${branch}. Contoh: ${beta ? "2.5.0-beta.1" : "2.4.1"}`);
  if (!newer(version, latest)) stop(`Versi ${version} harus lebih tinggi dari ${latest}.`);
  const tag = `v${version}`;
  if (!changelogSection(version)) stop(`CHANGELOG.md belum punya bagian "## ${version} (tanggal)". Tambahkan dulu di paling atas.`);

  // Berkas baru di folder aplikasi yang lupa di-add membuat build GitHub berbeda dari yang diuji di sini.
  const untracked = git("ls-files", "--others", "--exclude-standard", "--directory", "--no-empty-directory").split("\n").filter(Boolean);
  const forgotten = untracked.filter((path) => /^"?(android-kotlin|tools|\.github)\//.test(path));
  if (forgotten.length) stop(`Berkas baru ini belum masuk Git:\n${forgotten.join("\n")}\nJalankan git add untuk berkas itu, lalu ulangi.`);

  console.log(`\nMenyiapkan rilis ${tag}`);
  const taken = await publishedCode();
  if (version !== current.name || current.code <= taken) writeVersion({ name: version, code: Math.max(current.code, taken) + 1 });
  const env = { ...process.env, TZ: "Asia/Jakarta" };
  const gradlew = process.platform === "win32" ? ".\\gradlew.bat" : "sh ./gradlew";
  if (spawnSync(`${gradlew} testDebugUnitTest`, { cwd: `${root}/android-kotlin`, stdio: ["ignore", "inherit", "inherit"], shell: true, env }).status !== 0) {
    stop("Tes gagal. Belum ada yang di-commit.");
  }

  const changes = git("status", "--short", "--untracked-files=no");
  console.log(`\nBerkas yang akan di-commit:\n${changes || "(tidak ada, semua sudah di-commit)"}`);
  if (untracked.length) console.log(`\nTidak ikut, karena belum masuk Git:\n${untracked.join("\n")}`);
  console.log(`\nSetelah ini ${tag} terbit otomatis dan ditawarkan ke ${beta ? "HP yang ikut versi beta" : "SEMUA HP versi 2.2.0 ke atas"}.`);
  if ((await ask(`Ketik ${version} untuk merilis, atau Enter untuk batal: `)) !== version) stop("Dibatalkan. Belum ada yang di-commit atau di-push.");

  if (changes) {
    git("add", "-u");
    git("commit", "-m", `Rilis ${tag}`);
  }
  git("tag", "-f", tag); // -f: sisa tag lokal dari percobaan yang gagal di-push
  console.log("Mengirim ke GitHub...");
  git("push", "--atomic", "origin", branch, `refs/tags/${tag}`);
  console.log(`\n[SELESAI] ${tag} dikirim. GitHub sedang membuat APK; pantau di tab Actions.`);
}

main().then(() => process.exit(0), (err) => stop(err.stderr?.toString().trim() || err.message));
