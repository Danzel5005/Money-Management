import test from "node:test";
import assert from "node:assert/strict";
import { renderCalendar, renderHome, renderReports } from "./views.js";

const wallet = (id, name, overrides = {}) => ({
  id, name, balance: 500_000, dailyAllowance: 100_000, spentToday: 90_000, remainingToday: 10_000,
  totalSpent: 0, totalIncome: 0, remainingDays: 4, status: "near", expectedExhaustionDate: new Date(2026, 11, 3), ...overrides,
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
  calendarBudget: { wallets, totalBalance: 1_500_000, totalSpent: 0, totalIncome: 0, remainingDays: 15, expectedExhaustionDate: new Date(2026, 11, 14), status: "near" },
  ...overrides,
});

test("Beranda menampilkan transaksi terbaru dari seluruh dompet, bukan hanya dompet terpilih", () => {
  const html = renderHome(view({
    homeWalletId: "w1",
    homeBudget: { ...view().homeBudget, wallets: [wallets[0]], totalBalance: 500_000 },
    state: {
      wallets,
      expenses: [
        { id: "a", type: "expense", walletId: "w1", amount: 10_000, category: "Makanan", date: "2026-11-20", time: "10:00", timestamp: "2026-11-20T10:00:00" },
        { id: "b", type: "expense", walletId: "w3", amount: 20_000, category: "Transportasi", date: "2026-11-25", time: "10:00", timestamp: "2026-11-25T10:00:00" },
        { id: "c", type: "income", walletId: "w2", amount: 30_000, category: "Gaji", date: "2026-11-26", time: "10:00", timestamp: "2026-11-26T10:00:00" },
      ],
    },
  }));

  assert.ok(html.includes("Transportasi"), "pengeluaran dompet lain harus tampil");
  assert.ok(html.includes("Gaji"), "pemasukan dompet lain harus tampil");
  assert.ok(html.indexOf("Transportasi") < html.indexOf("Makanan"), "urutan tetap dari yang terbaru");
});

test("kartu terbaru yang kosong langsung membuka jenis transaksi yang disebutnya", () => {
  const html = renderHome(view({ state: { wallets, expenses: [] } }));
  const cards = html.split('<section class="card recent-card">').slice(1);

  assert.equal(cards.length, 2);
  assert.ok(cards[0].includes('data-action="open-expense"'), "kartu pengeluaran membuka form pengeluaran");
  assert.ok(cards[1].includes('data-action="open-income"'), "kartu pemasukan membuka form pemasukan");
  assert.ok(!html.includes('data-action="add-expense"'), "tidak ada lagi tombol yang membuka pemilih jenis");
});

test("kartu dompet menggantikan pemilih jatah Beranda yang sudah tidak diperlukan", () => {
  const html = renderHome(view({ homeWalletId: "w1", homeBudget: { ...view().homeBudget, wallets: [wallets[0]], totalBalance: 500_000 } }));

  assert.ok(!html.includes('data-select="homeWalletId"'), "pemilih lama Beranda harus dihapus");
  assert.ok(!html.includes('data-action="toggle-wallet-balances"'), "tombol toggle lama harus dihapus");
  assert.ok(!html.includes("quota-card"), "kartu jatah duplikat tidak boleh tampil di bawah tumpukan dompet");
  assert.ok(!html.includes('data-select="selectedWalletId"'), "pemilih jatah harian duplikat tidak boleh tertinggal");
});

test("peringatan semua dompet menyebut setiap dompet yang keluar jatah dan sisa harinya", () => {
  const overWallets = [
    wallet("w1", "Dompet 1", { status: "over", remainingDays: 6 }),
    wallet("w2", "Dompet <2>", { status: "over", remainingDays: 3 }),
    wallets[2],
  ];
  const html = renderHome(view({
    allWallets: overWallets,
    homeBudget: { ...view().homeBudget, wallets: [overWallets[2]], status: "safe" },
  }));

  assert.ok(html.includes("[Dompet 1]</b> Kamu keluar jatah. Uangmu sekarang cukup untuk sekitar 6 hari lagi."));
  assert.ok(html.includes("[Dompet &lt;2&gt;]</b> Kamu keluar jatah. Uangmu sekarang cukup untuk sekitar 3 hari lagi."));
  assert.ok(!html.includes("[Dompet 3]"), "dompet yang aman tidak muncul di peringatan");
});

test("kartu saldo selalu memakai total saldo dan estimasi hari semua dompet", () => {
  const html = renderHome(view({
    homeWalletId: "w1",
    homeBudget: { ...view().homeBudget, wallets: [wallets[0]], totalBalance: 500_000, remainingDays: 4 },
    calendarBudget: {
      ...view().calendarBudget,
      totalBalance: 1_500_000,
      remainingDays: 15,
      expectedExhaustionDate: new Date(2026, 11, 14),
    },
  }));
  const balanceCard = html.match(/<section class="card balance-card">[\s\S]*?<\/section>/)?.[0];

  assert.ok(balanceCard, "kartu saldo tidak dirender");
  assert.ok(balanceCard.includes("Rp1.500.000"), "saldo harus mencakup semua dompet");
  assert.ok(balanceCard.includes("15 hari lagi"), "estimasi hari harus mencakup semua dompet");
  assert.ok(balanceCard.includes("3 dompet"), "jumlah dompet di kartu saldo harus selalu total");
});

test("kartu dompet menampilkan saldo dompet, bukan sisa jatah hari itu", () => {
  const html = renderHome(view({ showWalletBalances: true }));
  const stack = html.split("data-wallet-stack-section")[1].split("</section>")[0];

  // Every dompet gets a card carrying its real balance (Rp500.000).
  assert.equal((stack.match(/class="wallet-card-balance[^"]*">Rp500\.000</g) || []).length, 3, "tiap kartu dompet butuh saldonya");
  // The expanded card body shows days + remaining allowance, never a bare balance label.
  assert.ok(stack.includes("Cukup <b>4 hari</b>"), "sisa hari per dompet hilang");
});

test("setiap kartu dompet memuat total pengeluaran dan pemasukan, tanpa kartu ringkasan terpisah", () => {
  const list = [
    wallet("w1", "Dompet 1", { totalSpent: 125_000, totalIncome: 300_000 }),
    wallet("w2", "Dompet 2", { totalSpent: 25_000, totalIncome: 75_000 }),
    wallet("w3", "Dompet 3", { totalSpent: 0, totalIncome: 1_000_000 }),
  ];
  const html = renderHome(view({
    allWallets: list,
    showWalletBalances: true,
    homeBudget: { ...view().homeBudget, wallets: list },
    calendarBudget: { ...view().calendarBudget, wallets: list },
  }));
  const section = html.split("data-wallet-stack-section")[1].split("</section>")[0];

  assert.equal((section.match(/class="wallet-card-totals"/g) || []).length, 3, "tiap kartu terbuka menunjukkan total dompetnya");
  assert.ok(section.includes("Pengeluaran <b>Rp125.000</b>"));
  assert.ok(section.includes("Pemasukan <b>Rp300.000</b>"));
  assert.ok(section.includes("Pengeluaran <b>Rp25.000</b>"));
  assert.ok(section.includes("Pemasukan <b>Rp75.000</b>"));
  assert.ok(section.includes("Pengeluaran <b>Rp0</b>"));
  assert.ok(section.includes("Pemasukan <b>Rp1.000.000</b>"));
  assert.ok(!html.includes("overview-card"), "ringkasan total yang duplikat dihapus");
});

test("status keluar jatah di kartu tetap berupa badge kontras dan totalnya masuk label aksesibel", () => {
  const overWallet = wallet("w1", "Lewat Jatah", {
    spentToday: 125_000,
    remainingToday: -25_000,
    totalSpent: 250_000,
    totalIncome: 50_000,
  });
  const html = renderHome(view({
    allWallets: [overWallet],
    homeBudget: { ...view().homeBudget, wallets: [overWallet] },
    calendarBudget: { ...view().calendarBudget, wallets: [overWallet] },
  }));
  const card = html.match(/<button type="button" class="wallet-card is-front"[\s\S]*?<\/button>/)?.[0];

  assert.ok(card?.includes('class="wallet-card-status"><span class="status status-over">'));
  assert.ok(card?.includes("total pengeluaran Rp250.000, total pemasukan Rp50.000"));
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

test("Laporan memakai periode terpilih untuk total, grafik dan urutan kategori", () => {
  const expenses = [
    { id: "food", type: "expense", walletId: "w1", category: "Makanan", amount: 50_000, date: "2026-11-29", time: "12:00", timestamp: "2026-11-29T12:00:00" },
    { id: "transport", type: "expense", walletId: "w2", category: "Transportasi", amount: 20_000, date: "2026-11-23", time: "12:00", timestamp: "2026-11-23T12:00:00" },
    { id: "old", type: "expense", walletId: "w1", category: "Transportasi", amount: 90_000, date: "2026-10-30", time: "12:00", timestamp: "2026-10-30T12:00:00" },
    { id: "income", type: "income", walletId: "w1", category: "Gaji", amount: 100_000, date: "2026-11-28", time: "12:00", timestamp: "2026-11-28T12:00:00" },
  ];
  const html = renderReports({
    state: { wallets, expenses, categories: { expense: ["Makanan", "Transportasi"] } },
    today: new Date(2026, 10, 29),
    reportWalletId: "all",
    allWallets: wallets,
    reportBudget: { wallets, totalBalance: 1_500_000, totalSpent: 0, totalIncome: 0, remainingDays: 15, status: "near" },
    reportPeriod: "week",
    reportRange: "month",
    reportFrom: "2026-11-01",
    reportTo: "2026-11-29",
    listLimit: 30,
  });

  assert.match(html, /data-period="week" data-id="week" aria-pressed="true"/);
  assert.ok(html.includes("Pengeluaran · 7 hari terakhir"));
  assert.ok(html.includes("Grafik pengeluaran:"));
  assert.ok(html.includes("Rp70.000"));
  assert.ok(html.includes("Rp100.000"));
  assert.ok(html.indexOf("Makanan") < html.indexOf("Transportasi"), "kategori harus diurutkan dari nominal tertinggi");
  assert.equal((html.match(/class="card chart-card report-chart"/g) || []).length, 1, "hanya satu grafik pengeluaran");
  assert.ok(html.includes('data-action="report-period" data-period="month"'));
});

test("kalender memberi aksi berikutnya saat tanggal terpilih masih kosong", () => {
  const home = view();
  const html = renderCalendar({
    state: { ...home.state, categories: { specialExpense: [] } },
    today: home.today,
    calendarDate: new Date(2026, 10, 1),
    calendarBudget: { remaining: 100_000, expectedExhaustionDate: new Date(2026, 11, 15) },
  });
  assert.ok(html.includes('data-action="add-expense">Catat transaksi'));
});

test("kalender tidak memberi titik status pada tanggal tanpa transaksi di masa depan", () => {
  const home = view();
  const html = renderCalendar({
    state: { ...home.state, categories: { specialExpense: [] } },
    today: home.today,
    calendarDate: new Date(2026, 11, 1),
    calendarBudget: { remaining: 100_000, expectedExhaustionDate: new Date(2026, 11, 30) },
  });
  const futureDay = html.match(/<button class="calendar-day[^"]*is-future[^"]*" data-date="2026-12-22"[^>]*>.*?<\/button>/)?.[0];

  assert.ok(futureDay, "tanggal mendatang harus tetap bisa dipilih");
  assert.ok(!futureDay.includes("calendar-status-dot"), "tanggal tanpa transaksi tidak memiliki status dot");
  assert.ok(futureDay.includes("Belum terjadi"), "status tanggal mendatang harus jelas bagi pembaca layar");
});
