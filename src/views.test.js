import test from "node:test";
import assert from "node:assert/strict";
import { renderHome, renderReports } from "./views.js";

const wallet = (id, name, overrides = {}) => ({
  id, name, balance: 500_000, dailyAllowance: 100_000, spentToday: 90_000, remainingToday: 10_000,
  remainingDays: 4, status: "near", expectedExhaustionDate: new Date(2026, 11, 3), ...overrides,
});

const wallets = [wallet("w1", "Dompet 1"), wallet("w2", "Dompet 2"), wallet("w3", "Dompet 3")];

const view = (overrides = {}) => ({
  state: { wallets, expenses: [] },
  today: new Date(2026, 10, 29),
  greeting: { header: "Halo", footer: "Tetap di jalur" },
  homeWalletId: "all",
  selectedWalletId: null,
  showWalletBalances: false,
  allWallets: wallets,
  homeBudget: { wallets, totalBalance: 1_500_000, totalSpent: 0, totalIncome: 0, remainingDays: 15, expectedExhaustionDate: new Date(2026, 11, 14), status: "near" },
  ...overrides,
});

test("kartu dompet menggantikan pemilih Beranda tanpa menghapus pemilih jatah", () => {
  const html = renderHome(view({ homeWalletId: "w1", homeBudget: { ...view().homeBudget, wallets: [wallets[0]], totalBalance: 500_000 } }));

  assert.ok(!html.includes('data-select="homeWalletId"'), "pemilih lama Beranda harus dihapus");
  assert.ok(!html.includes('data-action="toggle-wallet-balances"'), "tombol toggle lama harus dihapus");
  assert.ok(html.includes('data-name="selectedWalletId" data-value="w3"'), "pemilih jatah harian kehilangan dompet lain");
});

test("peringatan semua dompet menyebut setiap dompet yang keluar jatah dan sisa harinya", () => {
  const overWallets = [
    wallet("w1", "Dompet 1", { status: "over", remainingDays: 6 }),
    wallet("w2", "Dompet <2>", { status: "over", remainingDays: 3 }),
    wallets[2],
  ];
  const html = renderHome(view({
    homeBudget: { ...view().homeBudget, wallets: overWallets, status: "over" },
  }));

  assert.ok(html.includes("[Dompet 1]</b> Kamu keluar jatah. Uangmu sekarang cukup untuk sekitar 6 hari lagi."));
  assert.ok(html.includes("[Dompet &lt;2&gt;]</b> Kamu keluar jatah. Uangmu sekarang cukup untuk sekitar 3 hari lagi."));
  assert.ok(!html.includes("[Dompet 3]"), "dompet yang aman tidak muncul di peringatan");
});

test("kartu dompet menampilkan saldo dompet, bukan sisa jatah hari itu", () => {
  const html = renderHome(view({ showWalletBalances: true }));
  const stack = html.split("data-wallet-stack-section")[1].split("</section>")[0];

  // Every dompet gets a card carrying its real balance (Rp500.000).
  assert.equal((stack.match(/class="wallet-card-balance[^"]*">Rp500\.000</g) || []).length, 3, "tiap kartu dompet butuh saldonya");
  // The expanded card body shows days + remaining allowance, never a bare balance label.
  assert.ok(stack.includes("Cukup <b>4 hari</b>"), "sisa hari per dompet hilang");
});

// ---------------------------------------------------------------------------
// "Dompet saya" stack: 1, 3 and 6 dompet, collapsed and expanded.
// ---------------------------------------------------------------------------

const stackWallets = (count) => Array.from({ length: count }, (_, index) => wallet(
  `w${index + 1}`,
  `Dompet ${index + 1}`,
  { balance: 500_000 - index * 100_000, status: index === 0 ? "safe" : "near" },
));

const stackView = (count, overrides = {}) => {
  const list = stackWallets(count);
  return view({ allWallets: list, homeBudget: { ...view().homeBudget, wallets: list }, ...overrides });
};

test("satu dompet: hanya satu kartu dan tidak ada tumpukan", () => {
  const html = renderHome(stackView(1));
  const section = html.split("data-wallet-stack-section")[1].split("</section>")[0];

  assert.ok(section, "seksi Dompet saya tidak dirender");
  assert.ok(!section.includes("wallet-stack-toggle"), "toggle tidak boleh ada untuk satu dompet");
  assert.equal((section.match(/class="wallet-card[ "]/g) || []).length, 1, "hanya satu kartu");
  assert.ok(!section.includes("wallet-peek"), "satu dompet tidak punya lapisan di belakang");
  assert.ok(section.includes("Dompet 1"));
});

test("tiga dompet: kartu depan penuh dan dua kartu mengintip di belakang", () => {
  const html = renderHome(stackView(3));
  const section = html.split("data-wallet-stack-section")[1].split("</section>")[0];

  assert.ok(section.includes('data-action="wallet-stack-open"'), "kartu depan harus membuka tumpukan");
  assert.ok(!section.includes("wallet-stack-toggle"), "kontrol toggle terpisah tidak boleh ada");
  assert.equal((section.match(/is-front/g) || []).length, 1, "tepat satu kartu depan");
  assert.equal((section.match(/is-behind-1/g) || []).length, 1);
  assert.equal((section.match(/is-behind-2/g) || []).length, 1);
  assert.ok(!section.includes("is-behind-3"), "tiga dompet hanya butuh dua lapis di belakang");
  assert.ok(section.includes('aria-expanded="false"'), "kartu depan harus mengumumkan status tumpukan");
  assert.equal((section.match(/data-action="wallet-stack-open"/g) || []).length, 1, "hanya kartu depan yang membuka");
  // Peeks are decorative: no content and not focusable.
  assert.equal((section.match(/tabindex="-1"/g) || []).length, 0, "kartu mengintip tanpa isi tidak dirender");
});

test("kartu terbuka menampilkan semua nama dan saldo, dengan rincian pada kartu terakhir", () => {
  const section = renderHome(stackView(3, { showWalletBalances: true }))
    .split("data-wallet-stack-section")[1].split("</section>")[0];

  assert.equal((section.match(/class="wallet-card is-fan/g) || []).length, 3);
  assert.equal((section.match(/class="wallet-fan-head"/g) || []).length, 3);
  assert.equal((section.match(/class="wallet-fan-body"/g) || []).length, 1);
  assert.ok(section.includes('aria-pressed="true" aria-expanded="true"'), "kartu terpilih harus mengumumkan tumpukan terbuka");
  for (const index of [1, 2, 3]) {
    assert.ok(section.includes(`data-id="w${index}"`), `dompet ${index} hilang dari tumpukan terbuka`);
    assert.ok(section.includes(`Dompet ${index}`), `nama dompet ${index} tidak terlihat`);
  }
});

test("enam dompet: tumpukan dibatasi empat kartu dan jumlah sisanya disebut", () => {
  const html = renderHome(stackView(6));
  const section = html.split("data-wallet-stack-section")[1].split("</section>")[0];

  assert.ok(section.includes("+2"), "dua dompet di luar tumpukan harus disebut");
  assert.ok(section.includes("6 dompet"), "jumlah total dompet tetap tampil");
  assert.equal((section.match(/is-behind-3/g) || []).length, 1, "lapis ketiga dipakai saat dompet banyak");
});

test("dompet terpilih menjadi kartu depan", () => {
  const html = renderHome(stackView(3, { homeWalletId: "w3" }));
  const section = html.split("data-wallet-stack-section")[1].split("</section>")[0];
  const front = section.split('class="wallet-card is-front"')[1];

  assert.ok(front.includes("Dompet 3"), "kartu depan harus dompet yang dipilih");
});

test("Semua Dompet memakai dompet pertama sebagai kartu depan", () => {
  const html = renderHome(stackView(3, { homeWalletId: "all" }));
  const section = html.split("data-wallet-stack-section")[1].split("</section>")[0];
  const front = section.split('class="wallet-card is-front"')[1];

  assert.ok(front.includes("Dompet 1"), "kartu depan jatuh ke dompet pertama");
});

test("nama dompet di-escape di kartu", () => {
  const list = [wallet("w1", "Dompet <script>", { balance: 1_000 })];
  const html = renderHome(view({ allWallets: list, homeBudget: { ...view().homeBudget, wallets: list } }));

  assert.ok(html.includes("Dompet &lt;script&gt;"));
  assert.ok(!html.includes("<script>"));
});

test("saldo negatif tetap dirender sebagai angka negatif", () => {
  const list = [wallet("w1", "Minus", { balance: -250_000 })];
  const html = renderHome(view({ allWallets: list, showWalletBalances: true, homeBudget: { ...view().homeBudget, wallets: list } }));

  assert.ok(html.includes("-Rp250.000"), "saldo negatif harus tampil dengan tanda minus");
});

test("halaman Laporan memisahkan Jatah/Pakai/Sisa menjadi paragraf seperti Beranda", () => {
  const html = renderReports({
    state: { wallets, expenses: [], categories: { expense: ["Makanan"], income: ["Gaji"] } },
    today: new Date(2026, 10, 29),
    reportWalletId: "all",
    allWallets: wallets,
    reportBudget: { wallets, totalBalance: 1_500_000, totalSpent: 0, totalIncome: 0, remainingDays: 15, status: "near" },
    reportRange: "month",
    reportFrom: "2026-11-01",
    reportTo: "2026-11-29",
    listLimit: 30,
  });

  const card = html.split("per-wallet-card")[1].split("</section>")[0];
  assert.equal(card.match(/<p><b>/g)?.length, 9, "tiap dompet butuh 3 paragraf terpisah");
  assert.ok(!card.includes("<span>Jatah"), "masih memakai markup sebaris");
});
