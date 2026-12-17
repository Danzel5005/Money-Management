import { DEFAULT_CATEGORIES, DEFAULT_INCOME_CATEGORIES, toDateKey } from "./budget.js";

/**
 * Backup catatan: satu file JSON berisi semua transaksi (Pengeluaran,
 * Pemasukan, Transfer) beserta dompet, kategori, dan pengaturan yang
 * menemaninya. Modul ini murni (tanpa DOM) supaya bisa diuji langsung.
 */

export const BACKUP_VERSION = 1;
export const BACKUP_APP = "dompet-jatah";

const isPlainObject = (value) => Boolean(value) && typeof value === "object" && !Array.isArray(value);
const copy = (value) => (value === undefined ? undefined : structuredClone(value));
const dateFormat = new Intl.DateTimeFormat("id-ID", { day: "numeric", month: "short", year: "numeric" });

export function createBackup(state, date = new Date()) {
  return {
    app: BACKUP_APP,
    version: BACKUP_VERSION,
    createdAt: date.toISOString(),
    wallets: copy(state.wallets),
    expenses: copy(state.expenses),
    categories: copy(state.categories),
    notifications: copy(state.notifications),
    greeting: copy(state.greeting),
    homeWalletId: state.homeWalletId,
    reportWalletId: state.reportWalletId,
    sidebarCollapsed: state.sidebarCollapsed === true,
  };
}

export function serializeBackup(backup) {
  return JSON.stringify(backup, null, 2);
}

export function parseBackup(text) {
  let data;
  try {
    data = JSON.parse(text);
  } catch (error) {
    return { ok: false, error: "File backup tidak dapat dibaca. Pilih file .json hasil backup." };
  }
  if (!isPlainObject(data)) return { ok: false, error: "Isi file backup tidak dikenali." };
  if (data.app !== BACKUP_APP) return { ok: false, error: "File ini bukan backup Dompet Jatah." };
  if (typeof data.version === "number" && data.version > BACKUP_VERSION) {
    return { ok: false, error: "File backup dari versi aplikasi yang lebih baru." };
  }
  if (!Array.isArray(data.wallets) || !Array.isArray(data.expenses)) {
    return { ok: false, error: "File backup tidak memuat daftar dompet dan catatan." };
  }
  if (!data.wallets.every(isPlainObject) || !data.expenses.every(isPlainObject)) {
    return { ok: false, error: "File backup berisi catatan yang tidak dikenali." };
  }
  const categories = isPlainObject(data.categories) ? data.categories : {};
  return {
    ok: true,
    state: {
      wallets: copy(data.wallets),
      expenses: copy(data.expenses),
      categories: {
        expense: Array.isArray(categories.expense) && categories.expense.length ? copy(categories.expense) : [...DEFAULT_CATEGORIES],
        income: Array.isArray(categories.income) && categories.income.length ? copy(categories.income) : [...DEFAULT_INCOME_CATEGORIES],
        specialExpense: Array.isArray(categories.specialExpense) ? copy(categories.specialExpense) : [],
      },
      notifications: isPlainObject(data.notifications) ? copy(data.notifications) : {},
      greeting: isPlainObject(data.greeting) ? copy(data.greeting) : {},
      homeWalletId: typeof data.homeWalletId === "string" ? data.homeWalletId : "all",
      reportWalletId: typeof data.reportWalletId === "string" ? data.reportWalletId : "all",
      sidebarCollapsed: data.sidebarCollapsed === true,
    },
  };
}

export function backupSummary(state) {
  const expenses = (Array.isArray(state?.expenses) ? state.expenses : []).filter(isPlainObject);
  const dates = expenses
    .map((entry) => entry.date)
    .filter((date) => typeof date === "string" && date)
    .sort();
  const firstDate = dates.length ? new Date(`${dates[0]}T12:00:00`) : null;
  const lastDate = dates.length ? new Date(`${dates[dates.length - 1]}T12:00:00`) : null;
  return {
    total: expenses.length,
    expense: expenses.filter((entry) => entry.type !== "income" && entry.type !== "transfer").length,
    income: expenses.filter((entry) => entry.type === "income").length,
    transfer: expenses.filter((entry) => entry.type === "transfer").length,
    firstDate: firstDate && !Number.isNaN(firstDate.getTime()) ? dateFormat.format(firstDate) : "-",
    lastDate: lastDate && !Number.isNaN(lastDate.getTime()) ? dateFormat.format(lastDate) : "-",
    walletCount: (Array.isArray(state?.wallets) ? state.wallets : []).filter(isPlainObject).length,
  };
}

export function backupFilename(date = new Date()) {
  return `dompet-jatah-backup-${toDateKey(date)}.json`;
}
