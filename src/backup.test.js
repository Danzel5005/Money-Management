import test from "node:test";
import assert from "node:assert/strict";
import { backupFilename, backupSummary, createBackup, parseBackup, serializeBackup } from "./backup.js";

const sample = {
  wallets: [
    { id: "bank", name: "Bank", amount: 2_000_000, periods: 30, mode: "daily" },
    { id: "cash", name: "Tunai", amount: 300_000, periods: 30, mode: "daily" },
  ],
  expenses: [
    { id: "makan", type: "expense", walletId: "bank", amount: 35_000, category: "Makanan", date: "2026-12-02", time: "12:30", timestamp: 1_765_000_000_000, createdAt: "2026-12-02T05:30:00.000Z", note: "makan siang" },
    { id: "gaji", type: "income", walletId: "bank", amount: 500_000, category: "Bonus", date: "2026-12-05", time: "08:15" },
    { id: "transfer", type: "transfer", fromWalletId: "bank", toWalletId: "cash", amount: 100_000, fee: 2_500, date: "2026-12-07", time: "19:05", linkedTransferId: "transfer", note: "isi dompet" },
  ],
  categories: { expense: ["Makanan", "Biaya Admin"], income: ["Bonus"], specialExpense: [] },
  notifications: { enabled: true, times: ["10:00", "15:00"] },
  greeting: { header: "Halo", footer: "Semangat" },
  homeWalletId: "bank",
  reportWalletId: "all",
  sidebarCollapsed: false,
};

test("backup round-trip keeps every transaction type with its date and time", () => {
  const restored = parseBackup(serializeBackup(createBackup(sample, new Date(2026, 11, 17))));
  assert.equal(restored.ok, true);
  const byId = Object.fromEntries(restored.state.expenses.map((entry) => [entry.id, entry]));

  assert.deepEqual(byId.makan, sample.expenses[0]);
  assert.equal(byId.gaji.type, "income");
  assert.equal(byId.gaji.date, "2026-12-05");
  assert.equal(byId.gaji.time, "08:15");
  assert.equal(byId.transfer.fee, 2_500);
  assert.equal(byId.transfer.linkedTransferId, "transfer");
  assert.equal(byId.transfer.time, "19:05");
  assert.equal(restored.state.wallets.length, 2);
  assert.equal(restored.state.homeWalletId, "bank");
});

test("backupSummary counts each type and reports the date range", () => {
  const summary = backupSummary(sample);
  assert.equal(summary.total, 3);
  assert.equal(summary.expense, 1);
  assert.equal(summary.income, 1);
  assert.equal(summary.transfer, 1);
  assert.equal(summary.walletCount, 2);
  assert.equal(summary.firstDate, "2 Des 2026");
  assert.equal(summary.lastDate, "7 Des 2026");

  assert.deepEqual(backupSummary({ wallets: [], expenses: [] }), {
    total: 0, expense: 0, income: 0, transfer: 0, firstDate: "-", lastDate: "-", walletCount: 0,
  });
});

test("parseBackup rejects files it cannot trust", () => {
  const broken = parseBackup("{bukan json");
  assert.equal(broken.ok, false);
  assert.ok(broken.error.length > 0);

  const wrongApp = parseBackup(JSON.stringify({ ...createBackup(sample), app: "aplikasi-lain" }));
  assert.equal(wrongApp.ok, false);
  assert.ok(wrongApp.error.length > 0);

  const newer = parseBackup(JSON.stringify({ ...createBackup(sample), version: 2 }));
  assert.equal(newer.ok, false);
  assert.equal(newer.error, "File backup dari versi aplikasi yang lebih baru.");

  const notArray = parseBackup(JSON.stringify({ ...createBackup(sample), expenses: "not an array" }));
  assert.equal(notArray.ok, false);
  assert.ok(notArray.error.length > 0);

  const invalidEntry = parseBackup(JSON.stringify({ ...createBackup(sample), expenses: [null] }));
  assert.equal(invalidEntry.ok, false);
  assert.ok(invalidEntry.error.length > 0);
});

test("backupFilename uses the local date key", () => {
  assert.equal(backupFilename(new Date(2026, 11, 17)), "dompet-jatah-backup-2026-12-17.json");
});
