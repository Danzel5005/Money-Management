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

test("dompet lain tetap menjadi pilihan walau Beranda sedang menampilkan satu dompet", () => {
  const html = renderHome(view({ homeWalletId: "w1", homeBudget: { ...view().homeBudget, wallets: [wallets[0]], totalBalance: 500_000 } }));

  for (const option of ["all", "w1", "w2", "w3"]) {
    assert.ok(html.includes(`data-name="homeWalletId" data-value="${option}"`), `opsi ${option} hilang`);
  }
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

test("rincian sisa dompet menampilkan saldo, bukan sisa jatah hari itu", () => {
  const html = renderHome(view({ showWalletBalances: true }));
  const detail = html.split('class="wallet-balance-list wallet-balance-detail"')[1].split("</section>")[0];

  assert.ok(detail.includes("Rp500.000"), "saldo dompet tidak tampil");
  assert.ok(!detail.includes("Rp10.000"), "rincian masih memakai sisa jatah harian");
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
