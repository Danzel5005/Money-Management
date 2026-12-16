// Jalankan dari root repo:  node apply-semua-dompet-hari-patch.mjs
// Aman dijalankan ulang: edit yang sudah diterapkan dilewati.
//
// Isi patch:
//  1. Beranda > "Semua Dompet": "Cukup sekitar N hari lagi" = sisa hari Dompet 1 + Dompet 2 + ...
//     (src/budget.js). Satu dompet tetap memakai angkanya sendiri. Tanggal "Perkiraan habis",
//     peringatan "keluar jatah", kalender, dan event pengingat otomatis ikut konsisten.
//  2. Perbaikan alur centang konfirmasi transaksi dari notifikasi (src/controller.js):
//     - saveState() kini melapor berhasil/gagal; sebelumnya gagal simpan tetap dianggap sukses
//       sehingga baris pending ditandai "accepted" padahal tidak tercatat.
//     - Kegagalan SESUDAH transaksi tersimpan (render/muat ulang) tidak lagi mengembalikan baris
//       ke kotak masuk (itu bisa menggandakan catatan).
//     - learnMerchantRule dijalankan berurutan (tidak bersamaan dengan pemuatan ulang kotak masuk),
//       dan tap ganda pada centang yang sama diabaikan selama proses berjalan.
//  3. Tes: src/budget.test.js (aturan baru) dan src/auto-capture.test.js (jumlah provider 8 -> 9,
//     sudah usang sejak myBCA ditambahkan).
import fs from "node:fs";
import path from "node:path";

function read(p) {
  if (!fs.existsSync(p)) { console.error("File tidak ditemukan: " + p + " (jalankan dari root repo)"); process.exit(1); }
  return fs.readFileSync(p, "utf8");
}
function write(p, s) { fs.mkdirSync(path.dirname(p), { recursive: true }); fs.writeFileSync(p, s, "utf8"); }

// Mempertahankan gaya baris file (LF/CRLF) agar tidak merusak diff git di Windows.
function edit(p, transform) {
  let s = read(p);
  const crlf = s.includes("\r\n");
  if (crlf) s = s.replace(/\r\n/g, "\n");
  const result = transform(s);
  if (result === null) { console.log("lewati (sudah ada): " + p); return; }
  s = result;
  if (crlf) s = s.replace(/\n/g, "\r\n");
  write(p, s);
  console.log("ok: " + p);
}

function sub(p, oldS, newS) {
  edit(p, (s) => {
    if (s.includes(newS)) return null;
    if (!s.includes(oldS)) { console.error("GAGAL, teks lama tidak ditemukan di " + p + ":\n" + oldS.slice(0, 80)); process.exit(1); }
    return s.replace(oldS, () => newS);
  });
}

// Mengganti blok dari penanda awal sampai (tanpa) penanda akhir.
function replaceBlock(p, startMarker, endMarker, newBlock, doneMarker) {
  edit(p, (s) => {
    if (s.includes(doneMarker)) return null;
    const a = s.indexOf(startMarker);
    const b = a === -1 ? -1 : s.indexOf(endMarker, a);
    if (a === -1 || b === -1) { console.error("GAGAL, blok tidak ditemukan di " + p + ": " + startMarker); process.exit(1); }
    return s.slice(0, a) + newBlock + s.slice(b);
  });
}

// ---------------------------------------------------------------------------
// 1. Aturan hitung: gabungan semua dompet = jumlah sisa hari tiap dompet
// ---------------------------------------------------------------------------
sub(
  "src/budget.js",
  `  const remainingDays = calculateRemainingDays(totalBalance, dailyAllowance);
  const expectedExhaustionDate = new Date(date);`,
  `  // Gabungan = sisa hari Dompet 1 + Dompet 2 + ... (bukan saldo total dibagi jatah total),
  // supaya angkanya sama dengan yang tampil di kartu tiap dompet.
  const remainingDays = walletBudgets.reduce((sum, wallet) => sum + wallet.remainingDays, 0);
  const expectedExhaustionDate = new Date(date);`,
);

// ---------------------------------------------------------------------------
// 2. Alur centang konfirmasi transaksi
// ---------------------------------------------------------------------------
const C = "src/controller.js";

sub(C, `let undoAction = null;`, `let undoAction = null;
const acceptingCaptures = new Set();`);

replaceBlock(
  C,
  "function saveState() {",
  "function loadTheme() {",
  String.raw`// Mengembalikan true bila data benar-benar tersimpan di perangkat.
function saveState() {
  try {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
  } catch (error) {
    console.error("Data Dompet Jatah tidak dapat disimpan.", error);
    showToast("Penyimpanan gagal. Periksa ruang perangkat.");
    return false;
  }
  try {
    syncNotifications();
  } catch (error) {
    console.error("Jadwal notifikasi tidak dapat diperbarui.", error);
  }
  return true;
}

`,
  "// Mengembalikan true bila data benar-benar tersimpan",
);

replaceBlock(
  C,
  "async function acceptCapture(id) {",
  "/** Category for a capture: merchant rule",
  String.raw`async function acceptCapture(id) {
  // Tap ganda / geser + tap pada baris yang sama tidak boleh berjalan bersamaan.
  if (acceptingCaptures.has(id)) return;
  acceptingCaptures.add(id);
  let saved = false;
  const revert = () => AutoCapture.revertAccept({ id }).catch((error) => console.error("Konfirmasi tidak dapat dikembalikan.", error));
  try {
    const { accepted, transaction } = await AutoCapture.acceptTransaction({ id });
    if (!accepted || !transaction) {
      showToast("Transaksi ini sudah diproses.");
      loadAutoCapture({ silent: true });
      return;
    }
    const walletId = state.wallets[0]?.id;
    if (!walletId) {
      await revert();
      showToast("Buat dompet terlebih dahulu.");
      return;
    }
    const category = resolveAutoCategory(transaction);
    if (!category) {
      await revert();
      showToast("Kategori transaksi tidak tersedia.");
      return;
    }
    const entry = { ...toExpenseEntry(transaction, { walletId, category, now: new Date() }), id: crypto.randomUUID() };

    if (entry.type === "expense") {
      const wallet = state.wallets.find((item) => item.id === walletId);
      const available = getWalletBalance(wallet, state.expenses);
      if (entry.amount > available) {
        await revert();
        showToast("Nominal melebihi saldo " + rupiah(available) + " di " + wallet.name + ". Ubah dulu nominalnya.");
        return;
      }
    }

    const previousExpenses = state.expenses;
    state.expenses = [...state.expenses, entry];
    if (!saveState()) {
      // Gagal menyimpan: batalkan di memori dan kembalikan ke kotak masuk, jangan hilang.
      state.expenses = previousExpenses;
      await revert();
      return;
    }
    saved = true;
    undoAction = { type: "accept", pendingId: id, expenseId: entry.id };

    // Berurutan (bukan bersamaan dengan loadAutoCapture) agar akses database native tidak berebut.
    if (entry.type === "expense") {
      try {
        await AutoCapture.learnMerchantRule({ merchant: entry.note, category });
      } catch (error) {
        console.error("Aturan merchant tidak tersimpan.", error);
      }
    }
    await loadAutoCapture({ silent: true });
    // The toast markup lives inside the re-rendered tree, so render first and
    // show the undo toast afterwards. Showing it first would be wiped by render().
    if (!modalType) render();
    showUndoToast(entry.type === "income" ? "Pemasukan tersimpan." : "Pengeluaran tersimpan.");
  } catch (error) {
    console.error("Transaksi tidak dapat dikonfirmasi.", error);
    if (saved) {
      // Sudah tercatat. Jangan dikembalikan ke kotak masuk (akan terhitung dua kali).
      loadAutoCapture({ silent: true });
      showToast("Transaksi tersimpan.");
    } else {
      await revert();
      showToast("Transaksi gagal disimpan.");
    }
  } finally {
    acceptingCaptures.delete(id);
  }
}

`,
  "acceptingCaptures.has(id)",
);

// ---------------------------------------------------------------------------
// 3. Tes
// ---------------------------------------------------------------------------
const BT = "src/budget.test.js";

sub(
  BT,
  `test("multiple wallets add balances and daily allowances before estimating remaining days", () => {`,
  `test("multiple wallets add balances and daily allowances; remaining days sum each wallet", () => {`,
);
sub(
  BT,
  `  assert.equal(result.remainingDays, 3);
  assert.equal(result.expectedExhaustionDate.toDateString(), new Date(2026, 10, 10).toDateString());`,
  `  assert.equal(result.remainingDays, 6);
  assert.equal(result.expectedExhaustionDate.toDateString(), new Date(2026, 10, 13).toDateString());`,
);

edit(BT, (s) => {
  if (s.includes("Semua Dompet menjumlahkan sisa hari tiap dompet")) return null;
  return s.replace(/\n*$/, "\n") + `
test("Semua Dompet menjumlahkan sisa hari tiap dompet", () => {
  const now = new Date(2026, 10, 7);
  const wallets = [
    { id: "a", amount: 100_000, dailyAllowance: 10_000 },
    { id: "b", amount: 35_000, dailyAllowance: 10_000 },
    { id: "c", amount: 5_000, dailyAllowance: 10_000 },
  ];
  const result = calculateWalletsBudget(wallets, [], now);
  assert.deepEqual(result.wallets.map((wallet) => wallet.remainingDays), [9, 2, 0]);
  assert.equal(result.remainingDays, 11);
  assert.equal(result.expectedExhaustionDate.toDateString(), new Date(2026, 10, 18).toDateString());
  // Satu dompet tetap memakai angkanya sendiri.
  assert.equal(scopeWalletBudget(result, "b", now).remainingDays, 2);
});
`;
});

sub(
  "src/auto-capture.test.js",
  `assert.equal(AUTO_CAPTURE_PROVIDERS.length, 8);`,
  `assert.equal(AUTO_CAPTURE_PROVIDERS.length, 9);`,
);

console.log("\nSelesai. Jalankan: npm test   lalu: npm run android:sync");
