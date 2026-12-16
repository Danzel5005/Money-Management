import test from "node:test";
import assert from "node:assert/strict";
import { buildNotificationSnapshot, calculateBudget, calculateRemainingDays, calculateWalletsBudget, findTransferCandidates, getDailyAllowance, getExpectedExhaustionDate, getMonthlyAllowance, getPeriodDates, getStatus, getTransferBalances, getWalletBalance, getWalletDisplay, getWorstStatus, migrateLegacyState, replaceTransferEntries, scopeWalletBudget, transferValidation } from "./budget.js";

test("daily budget keeps the allowance fixed and recalculates remaining coverage", () => {
  const wallet = { amount: 3_000_000, periods: 30, mode: "daily" };
  const expenses = [{ amount: 200_000, date: "2026-11-07" }];
  const result = calculateBudget(wallet, expenses, new Date(2026, 10, 7));

  assert.equal(result.dailyAllowance, 100_000);
  assert.equal(result.remaining, 2_800_000);
  assert.equal(result.remainingPeriods, 28);
  assert.equal(result.status, "over");
});

test("monthly split uses the actual number of days in the month", () => {
  const wallet = { amount: 30_000_000, periods: 3, mode: "monthly" };
  assert.equal(getPeriodDates(new Date(2024, 1, 15)).days, 29);
  const result = calculateBudget(wallet, [], new Date(2026, 10, 7));
  assert.equal(result.dailyAllowance, 333_333);
  assert.equal(result.remainingPeriods, 3);
});

test("status boundaries distinguish near-limit from over-budget", () => {
  assert.equal(getStatus(79, 100), "safe");
  assert.equal(getStatus(80, 100), "near");
  assert.equal(getStatus(101, 100), "over");
});

test("small budgets still include the final rounded remainder period", () => {
  const wallet = { amount: 1, periods: 30, mode: "daily" };
  assert.equal(calculateBudget(wallet, [], new Date(2026, 10, 7)).remainingPeriods, 30);
});

test("income increases the remaining balance and extends coverage without changing the quota", () => {
  const wallet = { amount: 1_000_000, periods: 30, mode: "daily" };
  const entries = [
    { type: "expense", amount: 300_000, date: "2026-11-07" },
    { type: "income", amount: 500_000, date: "2026-11-06" },
  ];
  const result = calculateBudget(wallet, entries, new Date(2026, 10, 7));

  assert.equal(result.totalIncome, 500_000);
  assert.equal(result.totalSpent, 300_000);
  assert.equal(result.remaining, 1_200_000);
  assert.equal(result.dailyAllowance, 33_333);
  assert.equal(result.remainingPeriods, 37);
});

test("daily and monthly rounding remainders land in their final periods", () => {
  const dailyWallet = { amount: 3_000_001, periods: 30, mode: "daily", startDate: "2026-10-09" };
  assert.equal(getDailyAllowance(dailyWallet, new Date(2026, 10, 6)), 100_000);
  assert.equal(getDailyAllowance(dailyWallet, new Date(2026, 10, 7)), 100_001);

  const monthlyWallet = { amount: 30_000_002, periods: 3, mode: "monthly", startDate: "2026-09-07" };
  assert.equal(getMonthlyAllowance(monthlyWallet, new Date(2026, 9, 1)), 10_000_000);
  assert.equal(getMonthlyAllowance(monthlyWallet, new Date(2026, 10, 1)), 10_000_002);
  assert.equal(getDailyAllowance(monthlyWallet, new Date(2026, 10, 29)), 333_333);
  assert.equal(getDailyAllowance(monthlyWallet, new Date(2026, 10, 30)), 333_345);
});

test("expected exhaustion date follows daily periods and clamps monthly dates", () => {
  const dailyWallet = { amount: 3_000_000, periods: 30, mode: "daily" };
  const monthlyWallet = { amount: 3_000_000, periods: 3, mode: "monthly" };

  assert.equal(getExpectedExhaustionDate(dailyWallet, 5, new Date(2026, 10, 7)).toDateString(), new Date(2026, 10, 12).toDateString());
  assert.equal(getExpectedExhaustionDate(monthlyWallet, 1, new Date(2026, 0, 31)).toDateString(), new Date(2026, 1, 28).toDateString());
});

test("remaining days assumes today's allowance is already spent", () => {
  assert.equal(calculateRemainingDays(100_000, 10_000), 9);
});

test("remaining days returns zero for no allowance or balance at or below allowance", () => {
  assert.equal(calculateRemainingDays(100_000, 0), 0);
  assert.equal(calculateRemainingDays(10_000, 10_000), 0);
  assert.equal(calculateRemainingDays(5_000, 10_000), 0);
});

test("legacy migration keeps wallet settings and attaches old transactions", () => {
  const migrated = migrateLegacyState({
    wallet: { name: "Dompet Lama", amount: 1_000_000, periods: 20, mode: "daily", startDate: "2026-01-01" },
    expenses: [
      { id: "transaksi-lama", amount: 25_000, type: "expense", date: "2026-01-02" },
      { id: "transaksi-tanpa-jenis", amount: 5_000, date: "2026-01-03" },
      { id: "pemasukan-lama", amount: 50_000, type: "income", category: "Pemasukan", date: "2026-01-04" },
    ],
    categories: ["Makanan", "Lainnya"],
  });
  assert.equal(migrated.wallets[0].name, "Dompet Lama");
  assert.equal(migrated.wallets[0].dailyAllowance, 50_000);
  assert.equal(migrated.expenses[0].id, "transaksi-lama");
  assert.equal(migrated.expenses[0].walletId, "wallet-default");
  assert.equal(migrated.expenses[1].type, "expense");
  assert.equal(migrated.expenses[2].category, "Lainnya");
  assert.deepEqual(migrated.categories.expense, ["Makanan", "Lainnya"]);
});

test("multiple wallets add balances and daily allowances; remaining days sum each wallet", () => {
  const wallets = [
    { id: "cash", amount: 60_000, dailyAllowance: 10_000 },
    { id: "bank", amount: 40_000, dailyAllowance: 10_000 },
  ];
  const expenses = [
    { walletId: "cash", amount: 15_000, type: "expense", date: "2026-11-07" },
    { walletId: "bank", amount: 5_000, type: "income", date: "2026-11-07" },
  ];
  const result = calculateWalletsBudget(wallets, expenses, new Date(2026, 10, 7));
  assert.equal(result.dailyAllowance, 20_000);
  assert.equal(result.totalBalance, 90_000);
  assert.equal(result.remainingDays, 6);
  assert.equal(result.expectedExhaustionDate.toDateString(), new Date(2026, 10, 13).toDateString());
});

test("special-category spending reduces wallet balance but not daily quota usage", () => {
  const wallets = [
    { id: "cash", amount: 100_000, dailyAllowance: 10_000 },
    { id: "bank", amount: 100_000, dailyAllowance: 20_000 },
  ];
  const expenses = [
    { walletId: "cash", amount: 20_000, type: "expense", category: "Khusus", date: "2026-11-07" },
    { walletId: "cash", amount: 5_000, type: "expense", category: "Makanan", date: "2026-11-07" },
    { walletId: "bank", amount: 5_000, type: "expense", category: "Khusus", date: "2026-11-07" },
  ];
  const result = calculateWalletsBudget(wallets, expenses, new Date(2026, 10, 7), ["Khusus"]);

  assert.equal(result.totalSpent, 30_000);
  assert.equal(result.totalBalance, 170_000);
  assert.equal(result.spentToday, 5_000);
  assert.equal(result.wallets[0].balance, 75_000);
  assert.equal(result.wallets[0].spentToday, 5_000);
  assert.equal(result.wallets[1].balance, 95_000);
  assert.equal(result.wallets[1].spentToday, 0);
});

test("wallet status falls back to the balance when it is lower than the remaining allowance", () => {
  const wallets = [
    { id: "tight", name: "Tight", amount: 5_000, dailyAllowance: 20_000 },
    { id: "roomy", name: "Roomy", amount: 500_000, dailyAllowance: 20_000 },
  ];
  const result = calculateWalletsBudget(wallets, [], new Date(2026, 10, 7));
  assert.equal(result.wallets[0].status, "empty");
  assert.equal(result.wallets[0].remainingToday, 20_000);
  assert.equal(result.wallets[1].status, "safe");

  // Aturan berlaku walau jatah belum terpakai sama sekali.
  const display = getWalletDisplay(result.wallets[0]);
  assert.equal(display.isBalanceLimited, true);
  assert.equal(display.amount, 5_000);
  assert.equal(display.status, "empty");
  assert.equal(getWalletDisplay(result.wallets[1]).amount, 20_000);
});

test("worst status prioritises over > empty > near > safe", () => {
  assert.equal(getWorstStatus(["safe", "near"]), "near");
  assert.equal(getWorstStatus(["empty", "near", "safe"]), "empty");
  assert.equal(getWorstStatus(["empty", "over"]), "over");
  assert.equal(getWorstStatus([]), "safe");
});

test("scoped wallet budget only reports the selected wallet", () => {
  const wallets = [
    { id: "cash", name: "Cash", amount: 60_000, dailyAllowance: 10_000 },
    { id: "bank", name: "Bank", amount: 400_000, dailyAllowance: 30_000 },
  ];
  const budget = calculateWalletsBudget(wallets, [], new Date(2026, 10, 7), []);
  assert.equal(budget.dailyAllowance, 40_000);
  assert.equal(scopeWalletBudget(budget, "cash", new Date(2026, 10, 7)).dailyAllowance, 10_000);
  assert.equal(scopeWalletBudget(budget, "cash", new Date(2026, 10, 7)).totalBalance, 60_000);
  assert.equal(scopeWalletBudget(budget, "all", new Date(2026, 10, 7)).dailyAllowance, 40_000);
  assert.equal(scopeWalletBudget(budget, "missing", new Date(2026, 10, 7)).scopeId, "all");
});

test("transfer changes source and destination balances without becoming income or expense", () => {
  const wallets = [
    { id: "bca", name: "MyBCA", amount: 5_000_000, dailyAllowance: 100_000 },
    { id: "gopay", name: "GoPay", amount: 100_000, dailyAllowance: 20_000 },
  ];
  const entries = [
    { id: "tf", type: "transfer", fromWalletId: "bca", toWalletId: "gopay", amount: 500_000, fee: 2_500, date: "2026-11-07" },
    { id: "fee", type: "expense", walletId: "bca", amount: 2_500, category: "Biaya Admin", linkedTransferId: "tf", date: "2026-11-07" },
  ];
  const budget = calculateWalletsBudget(wallets, entries, new Date(2026, 10, 7), []);
  assert.equal(budget.totalBalance, 5_097_500);
  assert.equal(budget.totalSpent, 2_500);
  assert.equal(budget.totalIncome, 0);
  assert.equal(budget.wallets[0].balance, 4_497_500);
  assert.equal(budget.wallets[1].balance, 600_000);
  assert.equal(getWalletBalance(wallets[0], entries), 4_497_500);
});

test("transfer validation and notification candidate helper", () => {
  assert.equal(transferValidation({ fromWalletId: "a", toWalletId: "a", amount: 1000, fee: 0 }), "Pilih dua dompet yang berbeda.");
  assert.equal(transferValidation({ fromWalletId: "a", toWalletId: "b", amount: 1000, fee: 0 }), "");
  assert.deepEqual(findTransferCandidates([
    { id: "debit", type: "expense", amount: 50000, postedAt: 100000 },
    { id: "credit", type: "income", amount: 50000, postedAt: 200000 },
  ]), [{ debitId: "debit", incomeId: "credit", amount: 50000 }]);
});

test("transfer balance guard prevents a negative source or destination after fees", () => {
  const wallets = [
    { id: "from", amount: 100_000 },
    { id: "to", amount: 0 },
  ];
  assert.equal(getTransferBalances(wallets, [], {
    fromWalletId: "from", toWalletId: "to", amount: 90_000, fee: 10_001,
  }).sufficient, false);
  assert.equal(getTransferBalances(wallets, [
    { type: "expense", walletId: "to", amount: 400_000 },
  ], {
    fromWalletId: "from", toWalletId: "to", amount: 300_000, fee: 0,
  }).sufficient, false);
  assert.equal(getTransferBalances(wallets, [], {
    fromWalletId: "from", toWalletId: "to", amount: 100_000, fee: 0,
  }).sufficient, true);
});

test("editing or deleting transfer entries removes the linked admin fee consistently", () => {
  const old = [
    { id: "tf", type: "transfer", fromWalletId: "a", toWalletId: "b", amount: 100000, fee: 2500 },
    { id: "old-fee", type: "expense", walletId: "a", amount: 2500, linkedTransferId: "tf" },
  ];
  const edited = replaceTransferEntries(old, { id: "tf", type: "transfer", fromWalletId: "a", toWalletId: "b", amount: 120000, fee: 0 });
  assert.equal(edited.length, 1);
  assert.equal(edited[0].amount, 120000);
  assert.equal(edited.filter((entry) => entry.linkedTransferId === "tf").length, 0);

  const deleted = old.filter((entry) => entry.id !== "tf" && entry.linkedTransferId !== "tf");
  assert.equal(deleted.length, 0);
});

test("notification snapshot keeps one raw entry per wallet so alarm time can format it", () => {
  const wallets = [
    { id: "a", name: "Dompet A", amount: 5_000, dailyAllowance: 10_000 },
    { id: "b", name: "Dompet B", amount: 100_000, dailyAllowance: 10_000 },
  ];
  const snapshot = buildNotificationSnapshot(calculateWalletsBudget(wallets, [], new Date(2026, 10, 7)).wallets, "2026-11-07");
  assert.equal(snapshot.dateKey, "2026-11-07");
  assert.equal(snapshot.wallets.length, 2);
  assert.deepEqual(Object.keys(snapshot.wallets[0]).sort(), ["balance", "dailyAllowance", "name", "spentToday"]);
  assert.equal(snapshot.wallets[0].balance, 5_000);
});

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
