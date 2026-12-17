import { DEFAULT_CATEGORIES, DEFAULT_INCOME_CATEGORIES, calculateWalletsBudget, migrateLegacyState, toDateKey } from "./budget.js";
import { showToast } from "./dom.js";

/**
 * The one place the app's data and screen state live.
 *
 * `state` is what gets persisted; everything in `ui` is per-session and thrown
 * away on reload. Keeping the two apart is what lets every other module depend
 * on this file without depending on each other.
 */

export const STORAGE_KEY = "dompet-jatah-v1";
export const THEME_KEY = "dompet-jatah-theme";
export const FONT_KEY = "dompet-jatah-font";
export const DEFAULT_NOTIFICATION_TIMES = ["10:00", "15:00", "19:00", "23:00"];
export const DEFAULT_GREETING = {
  header: "Halo, tetap di jalur",
  footer: "Setiap keputusan kecil bikin uangmu bertahan lebih lama",
};
export const VIEWS = ["home", "inbox", "calendar", "reports"];

function validTimes(times) {
  if (!Array.isArray(times)) return null;
  const valid = times.filter((time) => /^([01]\d|2[0-3]):[0-5]\d$/.test(String(time)));
  return valid.length ? [...new Set(valid)].sort() : null;
}

function loadState() {
  let saved = null;
  try {
    saved = JSON.parse(localStorage.getItem(STORAGE_KEY));
  } catch (error) {
    console.error("Data Dompet Jatah tidak dapat dibaca.", error);
  }
  return normaliseState(saved);
}

// Bawaan yang sama dipakai saat memuat perangkat dan saat memulihkan backup.
export function normaliseState(saved) {
  const base = saved && Array.isArray(saved.expenses)
    ? migrateLegacyState(saved)
    : null;
  const fallback = { wallets: [], expenses: [], categories: { expense: DEFAULT_CATEGORIES, income: DEFAULT_INCOME_CATEGORIES, specialExpense: [] } };
  const merged = { ...fallback, ...(base || {}) };
  merged.notifications = {
    enabled: merged.notifications?.enabled !== false,
    times: validTimes(merged.notifications?.times) || [...DEFAULT_NOTIFICATION_TIMES],
  };
  merged.greeting = { header: merged.greeting?.header || "", footer: merged.greeting?.footer || "" };
  if (merged.expenses.some((entry) => entry.linkedTransferId) && !merged.categories.expense.includes("Biaya Admin")) {
    merged.categories.expense = [...merged.categories.expense, "Biaya Admin"];
  }
  return merged;
}

export const state = loadState();

const initialNow = new Date();

/** Session state. Everything here is rebuilt from scratch when the app starts. */
export const ui = {
  today: initialNow,
  activeView: "home",
  calendarDate: new Date(initialNow.getFullYear(), initialNow.getMonth(), 1),
  editingExpenseId: null,
  editingTransferId: null,
  transferDraft: null,
  transferDatePickerOpen: false,
  transferDatePickerMonth: "",
  modalType: "",
  editingWalletId: null,
  editingCategoryType: "expense",
  editingCategoryName: null,
  confirmationAction: null,
  selectedWalletId: null,
  homeWalletId: state.homeWalletId || "all",
  reportWalletId: state.reportWalletId || "all",
  showWalletBalances: false,
  reportRange: "month",
  reportPeriod: "week",
  listLimit: 30,
  reportType: "all",
  reportFrom: `${toDateKey(initialNow).slice(0, 7)}-01`,
  reportTo: toDateKey(initialNow),
  notifyPermission: null,
  greetingDraft: { header: "", footer: "" },
  addTimeDraft: "12:00",
  timePicker: null,
  lastRenderedModal: null,
  modalDirty: false,
  modalDraft: {},
  sidebarCollapsed: state.sidebarCollapsed === true,
  undoAction: null,
  backupStatus: "",
  autoCaptureDebugEnabled: false,
};

export const autoCapture = {
  loading: false,
  loaded: false,
  transactions: [],
  permission: null,
  apps: [],
  pendingCount: 0,
  error: "",
  parserResult: null,
};

export const acceptingCaptures = new Set();

// saveState must also refresh the notification snapshot, but the notifier lives
// in a module that depends on this one. It registers itself at startup instead.
let afterSave = () => {};
export function setAfterSave(handler) {
  afterSave = handler;
}

// Mengembalikan true bila data benar-benar tersimpan di perangkat.
export function saveState() {
  try {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
  } catch (error) {
    console.error("Data Dompet Jatah tidak dapat disimpan.", error);
    showToast("Penyimpanan gagal. Periksa ruang perangkat.");
    return false;
  }
  try {
    afterSave();
  } catch (error) {
    console.error("Jadwal notifikasi tidak dapat diperbarui.", error);
  }
  return true;
}

export function greetingText(key) {
  return (state.greeting?.[key] || "").trim() || DEFAULT_GREETING[key];
}

export function currentBudget() {
  return calculateWalletsBudget(state.wallets, state.expenses, ui.today, state.categories.specialExpense);
}
