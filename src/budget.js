export const DEFAULT_CATEGORIES = ["Makanan", "Transportasi", "Belanja", "Tagihan", "Hiburan", "Lainnya"];
export const DEFAULT_INCOME_CATEGORIES = ["Gaji", "Bonus", "Lainnya"];

export function getPeriodDates(date = new Date()) {
  const year = date.getFullYear();
  const month = date.getMonth();
  return {
    start: new Date(year, month, 1),
    end: new Date(year, month + 1, 0),
    days: new Date(year, month + 1, 0).getDate(),
  };
}

export function getMonthlyAllowance(wallet, date = new Date()) {
  const base = Math.floor(wallet.amount / wallet.periods);
  const remainder = wallet.amount % wallet.periods;
  const start = wallet.startDate ? new Date(`${wallet.startDate}T00:00:00`) : date;
  const lastMonth = new Date(start.getFullYear(), start.getMonth() + wallet.periods - 1, 1);
  return base + (date.getFullYear() === lastMonth.getFullYear() && date.getMonth() === lastMonth.getMonth() ? remainder : 0);
}

export function getDailyAllowance(wallet, date = new Date()) {
  if (wallet.mode === "daily") {
    const base = Math.floor(wallet.amount / wallet.periods);
    const start = wallet.startDate ? new Date(`${wallet.startDate}T00:00:00`) : date;
    const lastDay = new Date(start);
    lastDay.setDate(lastDay.getDate() + wallet.periods - 1);
    return base + (toDateKey(date) === toDateKey(lastDay) ? wallet.amount % wallet.periods : 0);
  }
  const monthlyAllowance = getMonthlyAllowance(wallet, date);
  const days = getPeriodDates(date).days;
  return Math.floor(monthlyAllowance / days) + (date.getDate() === days ? monthlyAllowance % days : 0);
}

export function getExpectedExhaustionDate(wallet, remainingPeriods, date = new Date()) {
  const expectedDate = new Date(date);
  if (wallet.mode === "daily") {
    expectedDate.setDate(expectedDate.getDate() + remainingPeriods);
    return expectedDate;
  }

  const day = expectedDate.getDate();
  expectedDate.setDate(1);
  expectedDate.setMonth(expectedDate.getMonth() + remainingPeriods);
  expectedDate.setDate(Math.min(day, getPeriodDates(expectedDate).days));
  return expectedDate;
}

export function calculateBudget(wallet, expenses = [], incomesOrDate = [], dateValue = new Date(), specialExpenseCategories = []) {
  let incomes = expenses.filter((entry) => entry.type === "income");
  let date = dateValue;

  if (Array.isArray(incomesOrDate)) {
    incomes = [...incomes, ...incomesOrDate];
  } else if (incomesOrDate instanceof Date) {
    date = incomesOrDate;
  }

  const expenseEntries = expenses.filter((entry) => entry.type !== "income" && entry.type !== "transfer");
  const quotaEntries = expenseEntries.filter((entry) => !specialExpenseCategories.includes(entry.category));
  const totalSpent = expenseEntries.reduce((sum, expense) => sum + expense.amount, 0);
  const totalIncome = incomes.reduce((sum, income) => sum + income.amount, 0);
  const effectiveWallet = { ...wallet, amount: wallet.amount + totalIncome };
  const remaining = effectiveWallet.amount - totalSpent;
  const monthlyAllowance = getMonthlyAllowance(wallet, date);
  const dailyAllowance = getDailyAllowance(wallet, date);
  const todayKey = toDateKey(date);
  const monthKey = todayKey.slice(0, 7);
  const spentToday = quotaEntries
    .filter((expense) => expense.date === todayKey)
    .reduce((sum, expense) => sum + expense.amount, 0);
  const spentThisMonth = expenseEntries
    .filter((expense) => expense.date.startsWith(monthKey))
    .reduce((sum, expense) => sum + expense.amount, 0);
  const dailyStatus = getStatus(spentToday, dailyAllowance);
  const monthlyStatus = getStatus(spentThisMonth, monthlyAllowance);
  const periodAllowance = Math.floor(wallet.amount / wallet.periods);
  const remainingPeriods = remaining > 0
    ? periodAllowance > 0 ? Math.ceil(remaining / periodAllowance) : wallet.periods
    : 0;

  return {
    totalSpent,
    totalIncome,
    effectiveAmount: effectiveWallet.amount,
    remaining,
    monthlyAllowance,
    dailyAllowance,
    spentToday,
    spentThisMonth,
    remainingToday: dailyAllowance - spentToday,
    remainingPeriods,
    dailyStatus,
    monthlyStatus,
    status: wallet.mode === "daily" ? dailyStatus : monthlyStatus,
  };
}

export function calculateRemainingDays(balance, dailyAllowance) {
  if (!Number.isFinite(balance) || !Number.isFinite(dailyAllowance) || dailyAllowance <= 0 || balance <= dailyAllowance) return 0;
  return Math.floor(Math.max(balance - dailyAllowance, 0) / dailyAllowance);
}

export function getWalletDailyAllowance(wallet, date = new Date()) {
  return Number.isFinite(wallet.dailyAllowance)
    ? Math.max(0, wallet.dailyAllowance)
    : getDailyAllowance(wallet, date);
}

export function getWalletBalance(wallet, expenses = []) {
  return expenses.reduce((sum, entry) => {
    if (entry.type === "transfer") {
      if (entry.fromWalletId === wallet.id) return sum - entry.amount;
      if (entry.toWalletId === wallet.id) return sum + entry.amount;
      return sum;
    }
    if (entry.walletId !== wallet.id) return sum;
    return sum + (entry.type === "income" ? entry.amount : -entry.amount);
  }, wallet.amount);
}

export function getTransferBalances(wallets, expenses, { fromWalletId, toWalletId, amount, fee = 0 }) {
  const from = wallets.find((wallet) => wallet.id === fromWalletId);
  const to = wallets.find((wallet) => wallet.id === toWalletId);
  const fromBalance = from ? getWalletBalance(from, expenses) : NaN;
  const toBalance = to ? getWalletBalance(to, expenses) : NaN;
  const fromAfter = fromBalance - amount - fee;
  const toAfter = toBalance + amount;
  return {
    fromBalance, toBalance, fromAfter, toAfter,
    sufficient: Boolean(from && to && Number.isSafeInteger(fromAfter) && fromAfter >= 0
      && Number.isSafeInteger(toAfter) && toAfter >= 0),
  };
}

export function applyTransferEffect(entries, walletId) {
  return entries.reduce((sum, entry) => {
    if (entry.type !== "transfer") return sum;
    if (entry.fromWalletId === walletId) return sum - entry.amount;
    if (entry.toWalletId === walletId) return sum + entry.amount;
    return sum;
  }, 0);
}

export function transferValidation({ fromWalletId, toWalletId, amount, fee = 0 }) {
  if (!fromWalletId || !toWalletId || fromWalletId === toWalletId) return "Pilih dua dompet yang berbeda.";
  if (!Number.isSafeInteger(amount) || amount <= 0) return "Nominal transfer harus lebih dari Rp0.";
  if (!Number.isSafeInteger(fee) || fee < 0) return "Biaya admin tidak valid.";
  return "";
}

export function findTransferCandidates(pendingTransactions = []) {
  const candidates = [];
  for (let i = 0; i < pendingTransactions.length; i += 1) {
    for (let j = i + 1; j < pendingTransactions.length; j += 1) {
      const debit = pendingTransactions[i].type === "expense" ? pendingTransactions[i] : pendingTransactions[j].type === "expense" ? pendingTransactions[j] : null;
      const income = pendingTransactions[i].type === "income" ? pendingTransactions[i] : pendingTransactions[j].type === "income" ? pendingTransactions[j] : null;
      if (!debit || !income || debit.amount !== income.amount) continue;
      const delta = Math.abs((debit.postedAt || 0) - (income.postedAt || 0));
      if (delta <= 5 * 60 * 1000) candidates.push({ debitId: debit.id, incomeId: income.id, amount: debit.amount });
    }
  }
  return candidates;
}

export function replaceTransferEntries(entries, transfer, feeExpenseFactory) {
  const kept = entries.filter((entry) =>
    entry.type === "transfer"
      ? entry.id !== transfer.id
      : entry.linkedTransferId !== transfer.id
  );
  const next = [...kept, transfer];
  if ((transfer.fee || 0) > 0) next.push(feeExpenseFactory());
  return next;
}

// ATURAN STATUS: saldo dompet yang lebih kecil dari sisa jatah membatasi tampilan.
export function getWalletStatus(balance, remainingToday, spentToday, dailyAllowance) {
  return balance < remainingToday ? "empty" : getStatus(spentToday, dailyAllowance);
}

// ATURAN STATUS dipakai bersama Beranda, Kalender, dan notifikasi.
export function getWalletDisplay(wallet) {
  const status = getWalletStatus(wallet.balance, wallet.remainingToday, wallet.spentToday, wallet.dailyAllowance);
  const isBalanceLimited = status === "empty";
  return {
    status,
    isBalanceLimited,
    amount: isBalanceLimited ? wallet.balance : wallet.remainingToday,
    label: isBalanceLimited ? "Saldo" : wallet.remainingToday >= 0 ? "Sisa" : "Lebih",
  };
}

const STATUS_PRIORITY = ["over", "empty", "near", "safe"];

export function getWorstStatus(statuses) {
  return STATUS_PRIORITY.find((status) => statuses.includes(status)) || "safe";
}

// Dompet yang terpilih pada pemilih Beranda/Laporan; "all" memakai gabungan.
export function scopeWalletBudget(budget, walletId, date = new Date()) {
  const wallet = walletId === "all" ? null : budget.wallets.find((item) => item.id === walletId);
  if (!wallet) return { ...budget, scopeId: "all" };
  const expectedExhaustionDate = new Date(date);
  expectedExhaustionDate.setDate(expectedExhaustionDate.getDate() + wallet.remainingDays);
  return {
    scopeId: wallet.id,
    wallets: [wallet],
    balances: [wallet.balance],
    totalBalance: wallet.balance,
    dailyAllowance: wallet.dailyAllowance,
    spentToday: wallet.spentToday,
    totalSpent: wallet.totalSpent,
    totalIncome: wallet.totalIncome,
    remainingDays: wallet.remainingDays,
    remainingToday: wallet.remainingToday,
    expectedExhaustionDate,
    remaining: wallet.balance,
    status: wallet.status,
  };
}

// Notifikasi memakai angka mentah; baris nama/nilai dihitung saat alarm berbunyi
// supaya tetap akurat walau app tidak dibuka sejak snapshot terakhir.
export function buildNotificationSnapshot(walletBudgets, dateKey) {
  return {
    dateKey,
    wallets: walletBudgets.map((wallet) => ({
      name: wallet.name,
      balance: wallet.balance,
      spentToday: wallet.spentToday,
      dailyAllowance: wallet.dailyAllowance,
    })),
  };
}

export function calculateWalletsBudget(wallets, expenses = [], date = new Date(), specialExpenseCategories = []) {
  const todayKey = toDateKey(date);
  const walletBudgets = wallets.map((wallet) => {
    const transactions = expenses.filter((entry) => entry.type === "transfer"
      ? entry.fromWalletId === wallet.id || entry.toWalletId === wallet.id
      : entry.walletId === wallet.id);
    const incomes = transactions.filter((entry) => entry.type === "income");
    const outgoings = transactions.filter((entry) => entry.type === "expense");
    const totalIncome = incomes.reduce((sum, entry) => sum + entry.amount, 0);
    const totalSpent = outgoings.reduce((sum, entry) => sum + entry.amount, 0);
    const balance = getWalletBalance(wallet, expenses);
    const dailyAllowance = getWalletDailyAllowance(wallet, date);
    const spentToday = outgoings
      .filter((entry) => entry.date === todayKey && !specialExpenseCategories.includes(entry.category))
      .reduce((sum, entry) => sum + entry.amount, 0);
    const remainingDays = calculateRemainingDays(balance, dailyAllowance);
    const expectedExhaustionDate = new Date(date);
    expectedExhaustionDate.setDate(expectedExhaustionDate.getDate() + remainingDays);
    const remainingToday = dailyAllowance - spentToday;
    return {
      ...wallet,
      balance,
      dailyAllowance,
      spentToday,
      totalSpent,
      totalIncome,
      remainingToday,
      remainingDays,
      expectedExhaustionDate,
      status: getWalletStatus(balance, remainingToday, spentToday, dailyAllowance),
    };
  });
  const balances = walletBudgets.map((wallet) => wallet.balance);
  const dailyAllowance = wallets.reduce((sum, wallet) => sum + getWalletDailyAllowance(wallet, date), 0);
  const totalBalance = balances.reduce((sum, balance) => sum + balance, 0);
  const spentToday = expenses
    .filter((entry) => entry.type === "expense" && entry.date === todayKey && !specialExpenseCategories.includes(entry.category))
    .reduce((sum, entry) => sum + entry.amount, 0);
  const totalSpent = expenses.filter((entry) => entry.type === "expense").reduce((sum, entry) => sum + entry.amount, 0);
  const totalIncome = expenses.filter((entry) => entry.type === "income").reduce((sum, entry) => sum + entry.amount, 0);
  // Gabungan = sisa hari Dompet 1 + Dompet 2 + ... (bukan saldo total dibagi jatah total),
  // supaya angkanya sama dengan yang tampil di kartu tiap dompet.
  const remainingDays = walletBudgets.reduce((sum, wallet) => sum + wallet.remainingDays, 0);
  const expectedExhaustionDate = new Date(date);
  expectedExhaustionDate.setDate(expectedExhaustionDate.getDate() + remainingDays);
  const remainingToday = dailyAllowance - spentToday;

  return {
    balances,
    wallets: walletBudgets,
    totalBalance,
    dailyAllowance,
    spentToday,
    totalSpent,
    totalIncome,
    remainingDays,
    expectedExhaustionDate,
    remainingToday,
    status: getWorstStatus(walletBudgets.map((wallet) => wallet.status)),
  };
}

export function migrateLegacyState(saved) {
  if (Array.isArray(saved.wallets)) {
    return {
      ...saved,
      wallets: saved.wallets.map((wallet) => ({ ...wallet, id: wallet.id || crypto.randomUUID() })),
      expenses: (saved.expenses || []).map((entry) => ({
        ...entry,
        type: entry.type === "income" || entry.type === "transfer" ? entry.type : "expense",
        category: entry.type === "income" && entry.category === "Pemasukan" ? "Lainnya" : entry.category,
        walletId: entry.type === "transfer" ? undefined : entry.walletId || saved.wallets[0]?.id,
        fee: entry.type === "transfer" ? Math.max(0, Number(entry.fee) || 0) : entry.fee,
      })),
      categories: {
        expense: saved.categories?.expense || (Array.isArray(saved.categories) ? saved.categories : DEFAULT_CATEGORIES),
        income: saved.categories?.income || DEFAULT_INCOME_CATEGORIES,
        specialExpense: saved.categories?.specialExpense || [],
      },
    };
  }
  if (!saved.wallet) return null;

  const wallet = {
    ...saved.wallet,
    id: "wallet-default",
    dailyAllowance: Number.isFinite(saved.wallet.dailyAllowance)
      ? saved.wallet.dailyAllowance
      : getDailyAllowance(saved.wallet),
  };
  return {
    ...saved,
    wallet: undefined,
    wallets: [wallet],
    expenses: (saved.expenses || []).map((entry) => ({
      ...entry,
      type: entry.type === "income" || entry.type === "transfer" ? entry.type : "expense",
      category: entry.type === "income" && entry.category === "Pemasukan" ? "Lainnya" : entry.category,
      walletId: entry.type === "transfer" ? undefined : wallet.id,
      fee: entry.type === "transfer" ? Math.max(0, Number(entry.fee) || 0) : entry.fee,
    })),
    categories: {
      expense: Array.isArray(saved.categories) ? saved.categories : DEFAULT_CATEGORIES,
      income: DEFAULT_INCOME_CATEGORIES,
      specialExpense: [],
    },
  };
}

export function getStatus(spent, allowance) {
  if (spent > allowance) return "over";
  if (allowance > 0 && spent >= Math.ceil(allowance * 0.8)) return "near";
  return "safe";
}

export function toDateKey(date) {
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, "0");
  const day = String(date.getDate()).padStart(2, "0");
  return `${year}-${month}-${day}`;
}

export function formatRupiah(amount) {
  return `Rp${Math.abs(amount).toLocaleString("id-ID")}`;
}
