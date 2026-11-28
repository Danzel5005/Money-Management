import "./style.css";
import { Capacitor, registerPlugin } from "@capacitor/core";
import { CapacitorCalendar } from "@ebarooni/capacitor-calendar";
import {
  buildNotificationSnapshot, calculateWalletsBudget, DEFAULT_CATEGORIES, DEFAULT_INCOME_CATEGORIES,
  getWalletBalance, getWalletDailyAllowance, migrateLegacyState, scopeWalletBudget, toDateKey,
} from "./budget.js";
import { renderCalendar, renderHome, renderReports } from "./views.js";
import {
  renderCategoriesModal, renderCategoryForm, renderConfirmation, renderGreetingModal,
  renderTransactionModal, renderWalletForm, renderWalletsModal,
} from "./modals.js";
import { dateLabel, escapeHTML, icon, parseCurrencyInput, rupiah } from "./ui.js";

const STORAGE_KEY = "dompet-jatah-v1";
const DEFAULT_NOTIFICATION_TIMES = ["10:00", "15:00", "19:00", "23:00"];
const DEFAULT_GREETING = {
  header: "Halo, tetap di jalur",
  footer: "Setiap keputusan kecil bikin uangmu bertahan lebih lama",
};
const VIEWS = ["home", "calendar", "reports"];
const app = document.querySelector("#app");
const FinanceExport = registerPlugin("FinanceExport");
const DailyNotifications = registerPlugin("DailyNotifications");

let today = new Date();
const state = loadState();
let activeView = "home";
let calendarDate = new Date(today.getFullYear(), today.getMonth(), 1);
let editingExpenseId = null;
let modalType = "";
let editingWalletId = null;
let editingCategoryType = "expense";
let editingCategoryName = null;
let confirmationAction = null;
let selectedWalletId = null;
let homeWalletId = state.homeWalletId || "all";
let reportWalletId = state.reportWalletId || "all";
let showWalletBalances = false;
let reportRange = "month";
let listLimit = 30;
let reportFrom = `${toDateKey(today).slice(0, 7)}-01`;
let reportTo = toDateKey(today);
let notifyPermission = null;
let greetingDraft = { header: "", footer: "" };
let addTimeDraft = "12:00";
let modalDraft = {};
let dragStart = null;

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
  return merged;
}

function saveState() {
  try {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
    syncNotifications();
  } catch (error) {
    console.error("Data Dompet Jatah tidak dapat disimpan.", error);
    showToast("Penyimpanan gagal. Periksa ruang perangkat.");
  }
}

function greetingText(key) {
  return (state.greeting?.[key] || "").trim() || DEFAULT_GREETING[key];
}

function currentBudget() {
  return calculateWalletsBudget(state.wallets, state.expenses, today, state.categories.specialExpense);
}

// ---------------------------------------------------------------------------
// Render
// ---------------------------------------------------------------------------

function render({ motion = "" } = {}) {
  if (!state.wallets.length) {
    renderSetup();
    return;
  }
  const budget = currentBudget();
  const view = {
    state, today, greeting: { header: greetingText("header"), footer: greetingText("footer") },
    homeWalletId, reportWalletId, selectedWalletId, showWalletBalances, allWallets: budget.wallets,
    homeBudget: scopeWalletBudget(budget, homeWalletId, today),
    reportBudget: scopeWalletBudget(budget, reportWalletId, today),
    calendarBudget: budget,
    calendarDate, reportRange, reportFrom, reportTo, listLimit,
  };
  app.innerHTML = `
    <div class="app-shell">
      <aside class="sidebar">
        <a class="brand" href="#" aria-label="Dompet Jatah beranda"><span class="brand-mark">${icon("wallet", 21)}</span><span>dompet<span class="brand-soft">jatah</span></span></a>
        <div class="sidebar-label">MENU</div>
        ${navItems("side")}
        <div class="side-spacer"></div>
        <div class="side-wallets">${budget.wallets.map((wallet) => `<div><span>${escapeHTML(wallet.name)}</span><b>${rupiah(wallet.dailyAllowance)}/hari</b></div>`).join("")}</div>
        <button class="wallet-mini" data-action="settings"><span class="mini-avatar">${icon("wallet", 19)}</span><span><b>${state.wallets.length} dompet</b><small>Jatah harian per dompet</small></span>${icon("right", 17)}</button>
      </aside>
      <main class="main-content">
        <header class="topbar"><div class="mobile-brand"><span class="brand-mark">${icon("wallet", 18)}</span><span>dompet<span class="brand-soft">jatah</span></span></div><div class="topbar-date">${dateLabel(today, { weekday: "long", day: "numeric", month: "long" })}</div><button class="icon-button settings-button" aria-label="Pengaturan dompet" data-action="settings">${icon("settings")}</button></header>
        <section class="page-content"><div class="pager ${motion}">${renderView(view)}</div></section>
      </main>
      <nav class="bottom-nav" aria-label="Navigasi utama">${navItems("bottom")}<button class="bottom-item" data-action="settings">${icon("settings")}<span>Atur</span></button></nav>
      <button class="fab" data-action="add-expense" aria-label="Catat transaksi" title="Catat transaksi">${icon("plus", 24)}</button>
      ${modalType ? renderModal(budget) : ""}
      <div class="toast" role="status" aria-live="polite"></div>
    </div>`;
}

function navItems(place) {
  const titles = { home: "Beranda", calendar: "Kalender", reports: "Laporan" };
  return VIEWS.map((view) => `<button class="${place === "bottom" ? "bottom-item" : "nav-item"} ${activeView === view ? "active" : ""}" data-view="${view}">${icon(view === "reports" ? "chart" : view)}<span>${titles[view]}</span></button>`).join("");
}

function renderView(view) {
  if (activeView === "calendar") return renderCalendar(view);
  if (activeView === "reports") return renderReports(view);
  return renderHome(view);
}

function renderSetup() {
  app.innerHTML = `
    <main class="setup-shell">
      <div class="setup-card">
        <a class="brand setup-brand" href="#"><span class="brand-mark">${icon("wallet", 21)}</span><span>dompet<span class="brand-soft">jatah</span></span></a>
        <p class="eyebrow">MULAI DENGAN RENCANA</p>
        <h1>Uangmu, punya<br>arah yang jelas.</h1>
        <p class="setup-copy">Buat Dompet Utama dan tentukan jatah harian agar saldomu terpantau.</p>
        <form id="setup-form" class="form-stack">
          <label>Nama dompet<input name="name" value="Dompet Utama" maxlength="32" required></label>
          <label>Saldo awal<div class="money-input"><span>Rp</span><input name="amount" type="text" inputmode="numeric" data-currency-input placeholder="3.000.000" required></div></label>
          <label>Jatah harian <span class="optional">(opsional)</span><div class="money-input"><span>Rp</span><input name="dailyAllowance" type="text" inputmode="numeric" data-currency-input placeholder="100.000"></div></label>
          <p class="form-error" aria-live="polite"></p>
          <button class="primary-button" type="submit">Buat dompet <span>${icon("arrow", 18)}</span></button>
        </form>
        <p class="privacy-note">${icon("wallet", 15)} Disimpan di perangkatmu, tanpa perlu akun.</p>
      </div>
      <div class="setup-art"><div class="art-halo"></div><div class="art-card art-card-back"><span>JATAH HARIAN</span><b>Rp100.000</b><small>Masih di jalurmu</small></div><div class="art-card art-card-front"><span>SALDO TERSISA</span><b>Rp2.800.000</b><div class="art-progress"><i></i></div><small>${icon("chart", 14)} Cukup untuk 28 hari lagi</small></div><div class="art-orbit orbit-one"></div><div class="art-orbit orbit-two"></div><div class="art-dot"></div></div>
    </main>`;
}

function renderModal(budget) {
  const ctx = {
    state, budget, editingExpenseId, editingWalletId, editingCategoryType, editingCategoryName,
    confirmationAction, permission: notifyPermission, greetingDraft, greetingDefaults: DEFAULT_GREETING,
    addTimeDraft, draft: modalDraft,
  };
  if (modalType === "transaction") return renderTransactionModal(ctx);
  if (modalType === "wallets") return renderWalletsModal(ctx);
  if (modalType === "wallet-form") return renderWalletForm(ctx);
  if (modalType === "categories") return renderCategoriesModal(ctx);
  if (modalType === "category-form") return renderCategoryForm(ctx);
  if (modalType === "greeting") return renderGreetingModal(ctx);
  if (modalType === "confirmation") return renderConfirmation(ctx);
  return "";
}

function showToast(message) {
  const toast = app.querySelector(".toast");
  if (!toast) return;
  toast.textContent = message;
  toast.classList.add("visible");
  setTimeout(() => toast.classList.remove("visible"), 2800);
}

// ---------------------------------------------------------------------------
// Custom select (no native <select> anywhere)
// ---------------------------------------------------------------------------

function closeSelects() {
  app.querySelectorAll(".select-field.is-open").forEach((field) => {
    field.classList.remove("is-open");
    field.querySelector(".select-trigger")?.setAttribute("aria-expanded", "false");
  });
}

function selectValue(scope, name) {
  return scope.querySelector(`[data-select="${name}"]`)?.dataset.value || "";
}

// Menu select diposisikan fixed agar tidak terpotong oleh dialog/scroll container.
function positionFloatingMenu(field) {
  const trigger = field.querySelector(".select-trigger");
  const menu = field.querySelector(".select-menu");
  if (!trigger || !menu) return;
  const rect = trigger.getBoundingClientRect();
  const spaceBelow = window.innerHeight - rect.bottom;
  const openUp = spaceBelow < 220 && rect.top > spaceBelow;
  menu.style.left = `${rect.left}px`;
  menu.style.width = `${rect.width}px`;
  menu.style.maxHeight = `${Math.max(140, Math.min(244, (openUp ? rect.top : spaceBelow) - 12))}px`;
  if (openUp) {
    menu.style.top = "auto";
    menu.style.bottom = `${window.innerHeight - rect.top + 6}px`;
  } else {
    menu.style.top = `${rect.bottom + 6}px`;
    menu.style.bottom = "auto";
  }
}

function repositionOpenSelect() {
  const field = app.querySelector(".select-field.is-open");
  if (field) positionFloatingMenu(field);
}

window.addEventListener("scroll", repositionOpenSelect, true);
window.addEventListener("resize", repositionOpenSelect);

function applySelectChoice(field, value, label) {
  field.dataset.value = value;
  field.querySelector(".select-trigger span").textContent = label;
  field.querySelectorAll(".select-option").forEach((option) => {
    const selected = option.dataset.value === value;
    option.classList.toggle("is-selected", selected);
    option.setAttribute("aria-selected", String(selected));
  });
}

function handleSelectChoice(name, value, field) {
  const choice = field.querySelector(`.select-option[data-value="${CSS.escape(value)}"]`);
  applySelectChoice(field, value, choice?.textContent.trim() || value);
  closeSelects();
  if (name === "homeWalletId") { homeWalletId = value; state.homeWalletId = value; saveState(); render(); }
  else if (name === "reportWalletId") { reportWalletId = value; state.reportWalletId = value; saveState(); render(); }
  else if (name === "selectedWalletId") { selectedWalletId = value; render(); }
  else if (name === "reportRange") { reportRange = value; listLimit = 30; render(); }
  else if (name === "categoryType") { editingCategoryType = value; render(); }
  else if (name === "entryType" || name === "walletId" || name === "category") refreshExpenseForm(name);
}

// ---------------------------------------------------------------------------
// Expense form validation (per dompet, saldo tidak boleh negatif)
// ---------------------------------------------------------------------------

function expenseFormState() {
  const form = app.querySelector("#expense-form");
  if (!form) return null;
  const walletId = selectValue(form, "walletId");
  const entryType = selectValue(form, "entryType");
  const amount = parseCurrencyInput(form.querySelector('[name="amount"]').value);
  const wallet = state.wallets.find((item) => item.id === walletId) || state.wallets[0];
  const available = getWalletBalance(wallet, state.expenses.filter((entry) => entry.id !== editingExpenseId));
  return { form, wallet, entryType, amount, available };
}

function updateExpenseValidation() {
  const details = expenseFormState();
  if (!details) return;
  const { form, wallet, entryType, amount, available } = details;
  const note = form.querySelector(".available-note");
  if (note) note.innerHTML = `Saldo tersedia <b>${rupiah(available)}</b> di ${escapeHTML(wallet.name)}`;
  const error = form.querySelector(".form-error");
  const submit = form.querySelector('button[type="submit"]');
  const exceeds = entryType === "expense" && amount > available;
  if (error) {
    error.textContent = exceeds
      ? `Nominal melebihi saldo tersedia ${rupiah(available)} di ${wallet.name}. Kurangi nominal atau pilih dompet lain.`
      : "";
  }
  if (submit) submit.disabled = exceeds;
}

function refreshExpenseForm(changed) {
  const form = app.querySelector("#expense-form");
  if (!form) return;
  if (changed === "entryType") {
    const entryType = selectValue(form, "entryType") || "expense";
    const categories = state.categories[entryType] || [];
    const field = form.querySelector('[data-select="category"]');
    field.querySelector(".select-menu").innerHTML = categories.map((category) => `<button type="button" class="select-option ${category === state.categories[entryType][0] ? "is-selected" : ""}" role="option" aria-selected="${category === state.categories[entryType][0]}" data-action="select-choose" data-name="category" data-value="${escapeHTML(category)}">${escapeHTML(category)}</button>`).join("");
    applySelectChoice(field, categories[0], categories[0]);
  }
  updateExpenseValidation();
}

// ---------------------------------------------------------------------------
// Modals
// ---------------------------------------------------------------------------

function closeModal() {
  const backdrop = app.querySelector(".modal-backdrop");
  const finish = () => {
    modalType = "";
    editingExpenseId = null;
    confirmationAction = null;
    render();
  };
  if (!backdrop) return finish();
  backdrop.classList.add("is-closing");
  setTimeout(finish, 160);
}

function openSettings() {
  modalType = "wallets";
  render();
  refreshPermission();
}

function askConfirmation({ title, message, action, payload = {}, danger = false, confirmLabel }) {
  confirmationAction = { title, message, action, payload, danger, confirmLabel };
  modalType = "confirmation";
  render();
}

function openExpense(id = null) {
  const current = new Date();
  if (toDateKey(current) !== toDateKey(today)) {
    calendarDate = new Date(current.getFullYear(), current.getMonth(), 1);
  }
  today = current;
  editingExpenseId = id;
  modalType = "transaction";
  render();
}

// ---------------------------------------------------------------------------
// Notifications
// ---------------------------------------------------------------------------

function syncNotifications() {
  if (!Capacitor.isNativePlatform() || !state.wallets.length) return;
  const budget = currentBudget();
  const snapshot = buildNotificationSnapshot(budget.wallets, toDateKey(new Date()));
  DailyNotifications.updateSnapshot({
    wallets: snapshot.wallets,
    dateKey: snapshot.dateKey,
    times: state.notifications.times,
    enabled: state.notifications.enabled,
  }).catch((error) => console.error("Jadwal notifikasi tidak dapat diperbarui.", error));
}

async function refreshPermission() {
  try {
    if (Capacitor.isNativePlatform()) {
      notifyPermission = await DailyNotifications.getStatus();
    } else if (typeof Notification !== "undefined") {
      notifyPermission = { notificationsAllowed: Notification.permission === "granted", exactAlarmAllowed: true };
    } else {
      notifyPermission = { notificationsAllowed: false, exactAlarmAllowed: false };
    }
  } catch (error) {
    console.error("Status izin notifikasi tidak dapat dibaca.", error);
    notifyPermission = { notificationsAllowed: false, exactAlarmAllowed: false };
  }
  const label = app.querySelector("[data-permission-label]");
  if (label) {
    label.textContent = notifyPermission.notificationsAllowed ? "Sudah diizinkan" : "Belum diizinkan";
    label.classList.toggle("permission-ok", notifyPermission.notificationsAllowed);
    label.classList.toggle("permission-warn", !notifyPermission.notificationsAllowed);
  }
  const button = app.querySelector('[data-action="request-notifications"]');
  if (button) button.hidden = Boolean(notifyPermission.notificationsAllowed);
  return notifyPermission;
}

async function requestNotifications() {
  try {
    if (!Capacitor.isNativePlatform()) {
      if (typeof Notification === "undefined") {
        showToast("Peramban ini tidak mendukung notifikasi.");
      } else {
        const permission = await Notification.requestPermission();
        notifyPermission = { notificationsAllowed: permission === "granted", exactAlarmAllowed: true };
        showToast(permission === "granted" ? "Izin notifikasi aktif." : "Izin notifikasi belum diberikan.");
      }
      await refreshPermission();
      if (modalType === "wallets") render();
      return;
    }
    const result = await DailyNotifications.requestPermissions();
    notifyPermission = result;
    if (!result.notificationsAllowed) {
      // Sudah ditolak permanen: satu-satunya jalan adalah pengaturan sistem.
      await DailyNotifications.openSettings();
      showToast("Aktifkan izin notifikasi di pengaturan sistem.");
    } else if (!result.exactAlarmAllowed) {
      showToast("Notifikasi aktif. Aktifkan alarm tepat pada pengaturan Android.");
    } else {
      showToast("Izin notifikasi dan alarm aktif.");
    }
  } catch (error) {
    console.error("Izin notifikasi tidak dapat diminta.", error);
    showToast("Pengaturan notifikasi tidak dapat dibuka.");
  }
  await refreshPermission();
  if (modalType === "wallets") render();
}

// ---------------------------------------------------------------------------
// Kalender perangkat
// ---------------------------------------------------------------------------

async function createCalendarReminder() {
  try {
    if (Capacitor.isNativePlatform()) {
      const { result } = await CapacitorCalendar.requestFullCalendarAccess();
      if (result !== "granted") {
        showToast("Izin kalender belum diberikan.");
        return;
      }
    }
    const budget = currentBudget();
    const startDate = new Date(budget.expectedExhaustionDate);
    startDate.setHours(20, 0, 0, 0);
    const endDate = new Date(startDate.getTime() + 30 * 60 * 1000);
    const title = "Hari terakhir jatah habis";
    const reminderDate = dateLabel(startDate, { day: "2-digit", month: "short", year: "numeric" });
    const description = `Saldo saat ini: ${rupiah(budget.totalBalance)}\nJatah harian: ${rupiah(budget.dailyAllowance)}\nPerkiraan habis: ${reminderDate}\nKurangi pengeluaran harian atau tambah pemasukan sebelum tanggal ini.`;
    if (Capacitor.isNativePlatform()) {
      const from = new Date();
      const to = new Date(from);
      to.setFullYear(to.getFullYear() + 10);
      const { result: events } = await CapacitorCalendar.listEventsInRange({ from: from.getTime(), to: to.getTime() });
      const matches = events.filter((event) => event.title === title);
      const existing = matches[0];
      if (existing) {
        await CapacitorCalendar.modifyEvent({ id: existing.id, calendarId: existing.calendarId || undefined, title, description, startDate: startDate.getTime(), endDate: endDate.getTime() });
        for (const duplicate of matches.slice(1)) await CapacitorCalendar.deleteEvent({ id: duplicate.id, calendarId: duplicate.calendarId || undefined });
      } else {
        await CapacitorCalendar.createEvent({ title, description, startDate: startDate.getTime(), endDate: endDate.getTime() });
      }
      showToast(existing ? "Pengingat kalender diperbarui." : "Pengingat kalender dibuat.");
    } else {
      await CapacitorCalendar.createEvent({ title, description, startDate: startDate.getTime(), endDate: endDate.getTime(), autoDownloadIcsFile: true });
      showToast("Berkas pengingat kalender disiapkan.");
    }
  } catch (error) {
    console.error("Pengingat kalender tidak dapat dibuat.", error);
    showToast("Kalender tidak dapat dibuka.");
  }
}

// ---------------------------------------------------------------------------
// Laporan & PDF
// ---------------------------------------------------------------------------

function reportRangeKeys() {
  if (reportRange === "today") {
    const key = toDateKey(today);
    return { from: key, to: key };
  }
  if (reportRange === "month") return { from: `${toDateKey(today).slice(0, 7)}-01`, to: toDateKey(today) };
  return { from: reportFrom, to: reportTo };
}

function reportEntries() {
  const { from, to } = reportRangeKeys();
  const walletFilter = reportWalletId === "all" ? null : reportWalletId;
  return state.expenses.filter((entry) => entry.date >= from && entry.date <= to && (!walletFilter || entry.walletId === walletFilter));
}

function exportReportPdf() {
  const entries = reportEntries();
  const timeOf = (entry) => new Date(`${entry.date}T${entry.time || "12:00"}`);
  const rows = entries.map((entry) => ({
    type: entry.type === "income" ? "Pemasukan" : "Pengeluaran",
    date: `${dateLabel(timeOf(entry), { day: "2-digit", month: "short", year: "numeric" })} ${entry.time || ""}`.trim(),
    category: entry.category,
    wallet: state.wallets.find((wallet) => wallet.id === entry.walletId)?.name || "Dompet",
    note: entry.note || "-",
    amount: rupiah(entry.amount),
  }));
  const income = entries.filter((entry) => entry.type === "income").reduce((sum, entry) => sum + entry.amount, 0);
  const expense = entries.filter((entry) => entry.type !== "income").reduce((sum, entry) => sum + entry.amount, 0);
  const { from, to } = reportRangeKeys();
  const walletLabel = reportWalletId === "all" ? "Semua Dompet" : state.wallets.find((wallet) => wallet.id === reportWalletId)?.name || "Semua Dompet";
  const report = { rows, from, to, walletLabel, totalIncome: rupiah(income), totalExpense: rupiah(expense), difference: rupiah(income - expense) };
  if (Capacitor.isNativePlatform()) {
    FinanceExport.exportPdf({ report }).catch((error) => {
      console.error("Laporan PDF tidak dapat dibagikan.", error);
      showToast("Laporan PDF tidak dapat dibuat.");
    });
    return;
  }
  const printWindow = window.open("", "_blank");
  if (!printWindow) {
    showToast("Izinkan pop-up untuk menyiapkan PDF.");
    return;
  }
  printWindow.document.write(buildPrintableReport(report));
  printWindow.document.close();
  printWindow.focus();
  printWindow.print();
}

function buildPrintableReport(report) {
  const table = (type) => report.rows.filter((row) => row.type === type).map((row) => `<tr><td>${escapeHTML(row.date)}</td><td>${escapeHTML(row.category)}</td><td>${escapeHTML(row.wallet)}</td><td>${escapeHTML(row.note)}</td><td>${escapeHTML(row.amount)}</td></tr>`).join("");
  return `<!doctype html><html lang="id"><meta charset="utf-8"><title>Laporan keuangan</title><style>body{font:12px Arial,sans-serif;color:#222}h1{font-size:20px}table{width:100%;border-collapse:collapse;margin:12px 0 24px}th,td{border:1px solid #bbb;padding:6px;text-align:left}th:last-child,td:last-child{text-align:right}.totals{margin-top:24px;text-align:right}</style><h1>Laporan keuangan</h1><p>${escapeHTML(report.from)} €“ ${escapeHTML(report.to)} · ${escapeHTML(report.walletLabel)}</p><h2>Pemasukan</h2><table><thead><tr><th>Tanggal & jam</th><th>Kategori</th><th>Dompet</th><th>Keterangan</th><th>Nominal</th></tr></thead><tbody>${table("Pemasukan")}</tbody></table><h2>Pengeluaran</h2><table><thead><tr><th>Tanggal & jam</th><th>Kategori</th><th>Dompet</th><th>Keterangan</th><th>Nominal</th></tr></thead><tbody>${table("Pengeluaran")}</tbody></table><div class="totals">Total pemasukan: ${report.totalIncome}<br>Total pengeluaran: ${report.totalExpense}<br>Selisih: ${report.difference}</div></html>`;
}

// ---------------------------------------------------------------------------
// Waktu & navigasi
// ---------------------------------------------------------------------------

function refreshToday() {
  const current = new Date();
  if (toDateKey(current) !== toDateKey(today)) {
    today = current;
    calendarDate = new Date(today.getFullYear(), today.getMonth(), 1);
    syncNotifications();
    render();
  }
}

document.addEventListener("visibilitychange", () => {
  if (document.hidden) return;
  refreshToday();
  refreshPermission();
});
window.addEventListener("focus", () => {
  refreshToday();
  refreshPermission();
});
setInterval(refreshToday, 60_000);

function isPortraitMobile() {
  return window.matchMedia("(orientation: portrait) and (max-width: 900px)").matches;
}

function setView(view, motion = "") {
  if (view === activeView || !VIEWS.includes(view)) return;
  const previous = VIEWS.indexOf(activeView);
  activeView = view;
  render({ motion: motion || (VIEWS.indexOf(view) > previous ? "slide-in-right" : "slide-in-left") });
}

app.addEventListener("touchstart", (event) => {
  dragStart = null;
  if (event.touches.length !== 1 || modalType || !isPortraitMobile()) return;
  if (event.target.closest(".calendar-grid, .bar-chart, .select-menu, .time-list, input")) return;
  dragStart = { x: event.touches[0].clientX, y: event.touches[0].clientY };
}, { passive: true });

app.addEventListener("touchmove", (event) => {
  if (!dragStart) return;
  const pager = app.querySelector(".pager");
  const dx = event.touches[0].clientX - dragStart.x;
  const dy = event.touches[0].clientY - dragStart.y;
  if (Math.abs(dy) > Math.abs(dx)) {
    dragStart = null;
    if (pager) pager.style.transform = "";
    return;
  }
  if (pager) pager.style.transform = `translateX(${dx * 0.35}px)`;
}, { passive: true });

app.addEventListener("touchend", (event) => {
  if (!dragStart) return;
  const pager = app.querySelector(".pager");
  const touch = event.changedTouches[0];
  const dx = touch.clientX - dragStart.x;
  const dy = touch.clientY - dragStart.y;
  dragStart = null;
  if (pager) pager.style.transform = "";
  if (Math.abs(dx) < 56 || Math.abs(dx) < Math.abs(dy) * 1.5) return;
  const index = VIEWS.indexOf(activeView);
  const next = dx < 0 ? index + 1 : index - 1;
  if (next < 0 || next >= VIEWS.length) return;
  setView(VIEWS[next], dx < 0 ? "slide-in-right" : "slide-in-left");
}, { passive: true });

// ---------------------------------------------------------------------------
// Klik
// ---------------------------------------------------------------------------

app.addEventListener("click", (event) => {
  const option = event.target.closest('[data-action="select-choose"]');
  if (option) {
    handleSelectChoice(option.dataset.name, option.dataset.value, option.closest(".select-field"));
    return;
  }
  const trigger = event.target.closest('[data-action="select-toggle"]');
  if (trigger) {
    const field = trigger.closest(".select-field");
    const open = field.classList.contains("is-open");
    closeSelects();
    if (!open) {
      field.classList.add("is-open");
      trigger.setAttribute("aria-expanded", "true");
      positionFloatingMenu(field);
    }
    return;
  }
  if (!event.target.closest(".select-field")) closeSelects();

  const target = event.target.closest("button, [data-action]");
  if (!target) return;
  if (target.dataset.view) {
    setView(target.dataset.view);
  } else if (target.dataset.edit) {
    openExpense(target.dataset.edit);
  } else if (target.dataset.date) {
    state.selectedDate = target.dataset.date;
    saveState();
    render();
  } else if (target.dataset.action === "add-expense") {
    openExpense();
  } else if (target.dataset.action === "toggle-wallet-balances") {
    showWalletBalances = !showWalletBalances;
    render();
  } else if (target.dataset.action === "calendar-reminder") {
    createCalendarReminder();
  } else if (target.dataset.action === "settings") {
    openSettings();
  } else if (target.dataset.action === "close-modal") {
    if (event.target === target || target.closest(".icon-button") || target.type === "button") closeModal();
  } else if (target.dataset.action === "delete-expense") {
    askConfirmation({ title: "Hapus transaksi?", message: "Transaksi ini akan dihapus permanen.", action: "delete-expense", payload: { id: target.dataset.id }, danger: true, confirmLabel: "Hapus" });
  } else if (target.dataset.action === "delete-wallet") {
    const wallet = state.wallets.find((item) => item.id === target.dataset.id);
    if (wallet && state.wallets.length === 1 && (wallet.amount > 0 || state.expenses.some((entry) => entry.walletId === wallet.id))) {
      showToast("Tambahkan dompet lain dan pindahkan saldo/transaksi sebelum menghapus dompet terakhir.");
      return;
    }
    if (wallet) askConfirmation({
      title: "Hapus dompet?",
      message: state.wallets.length > 1
        ? `Saldo awal dan transaksi dari ${wallet.name} akan dipindahkan ke dompet lain agar catatan tidak hilang.`
        : "Dompet kosong ini akan dihapus.",
      action: "delete-wallet",
      payload: { id: wallet.id },
      danger: true,
      confirmLabel: "Hapus dompet",
    });
  } else if (target.dataset.action === "confirm") {
    runConfirmation();
  } else if (target.dataset.action === "add-wallet") {
    editingWalletId = null;
    modalType = "wallet-form";
    render();
  } else if (target.dataset.action === "edit-wallet") {
    editingWalletId = target.dataset.id;
    modalType = "wallet-form";
    render();
  } else if (target.dataset.action === "cancel-wallet-form") {
    modalType = "wallets";
    render();
  } else if (target.dataset.action === "manage-categories") {
    editingCategoryType = "expense";
    modalType = "categories";
    render();
  } else if (target.dataset.action === "back-wallets") {
    modalType = "wallets";
    render();
  } else if (target.dataset.action === "add-category") {
    editingCategoryName = null;
    modalType = "category-form";
    render();
  } else if (target.dataset.action === "edit-category") {
    editingCategoryName = target.dataset.name;
    modalType = "category-form";
    render();
  } else if (target.dataset.action === "back-categories") {
    modalType = "categories";
    render();
  } else if (target.dataset.action === "delete-category") {
    const name = target.dataset.name;
    const used = state.expenses.some((entry) => entry.type === editingCategoryType && entry.category === name);
    askConfirmation({
      title: "Hapus kategori?",
      message: used ? "Kategori ini dipakai transaksi. Transaksinya akan dipindahkan ke Lainnya." : `Kategori ${name} akan dihapus.`,
      action: "delete-category",
      payload: { name, type: editingCategoryType },
      danger: true,
      confirmLabel: used ? "Pindahkan dan hapus" : "Hapus",
    });
  } else if (target.dataset.action === "export-pdf") {
    exportReportPdf();
  } else if (target.dataset.action === "request-notifications") {
    requestNotifications();
  } else if (target.dataset.action === "edit-greeting") {
    greetingDraft = { header: state.greeting.header || "", footer: state.greeting.footer || "" };
    modalType = "greeting";
    render();
  } else if (target.dataset.action === "reset-greeting") {
    const form = app.querySelector("#greeting-form");
    if (form) {
      form.querySelector('[name="header"]').value = "";
      form.querySelector('[name="footer"]').value = "";
    }
    state.greeting = { header: "", footer: "" };
    saveState();
    showToast("Teks sambutan kembali ke default.");
  } else if (target.dataset.action === "toggle-notifications") {
    state.notifications.enabled = !state.notifications.enabled;
    saveState();
    render();
  } else if (target.dataset.action === "add-time") {
    const input = app.querySelector("[data-time-draft]");
    const time = input?.value;
    if (!/^\d{2}:\d{2}$/.test(time || "")) {
      showToast("Pilih jam pengingat terlebih dahulu.");
      return;
    }
    addTimeDraft = time;
    state.notifications.times = [...new Set([...state.notifications.times, time])].sort();
    saveState();
    render();
    showToast(`Pengingat ${time} ditambahkan.`);
  } else if (target.dataset.action === "remove-time") {
    const times = state.notifications.times.filter((time) => time !== target.dataset.time);
    if (!times.length) {
      showToast("Sisakan minimal satu jam, atau matikan jadwal pengingat.");
      return;
    }
    state.notifications.times = times;
    saveState();
    render();
  } else if (target.dataset.action === "reset-times") {
    state.notifications.times = [...DEFAULT_NOTIFICATION_TIMES];
    state.notifications.enabled = true;
    addTimeDraft = "12:00";
    saveState();
    render();
    showToast("Jadwal notifikasi kembali ke default.");
  } else if (target.dataset.action === "load-more") {
    listLimit += 30;
    render();
  } else if (target.dataset.action === "prev-month" || target.dataset.action === "next-month") {
    calendarDate.setMonth(calendarDate.getMonth() + (target.dataset.action === "next-month" ? 1 : -1));
    render();
  }
});

function runConfirmation() {
  const confirmation = confirmationAction;
  if (!confirmation) return;
  confirmationAction = null;
  modalType = "wallets";
  if (confirmation.action === "delete-expense") {
    state.expenses = state.expenses.filter((expense) => expense.id !== confirmation.payload.id);
    modalType = "";
    editingExpenseId = null;
    saveState();
    render();
    showToast("Transaksi dihapus.");
  } else if (confirmation.action === "delete-wallet") {
    const walletIndex = state.wallets.findIndex((wallet) => wallet.id === confirmation.payload.id);
    if (walletIndex < 0) return;
    const [wallet] = state.wallets.splice(walletIndex, 1);
    const destination = state.wallets[0];
    if (destination) {
      destination.amount += wallet.amount;
      destination.dailyAllowance = getWalletDailyAllowance(destination, today) + getWalletDailyAllowance(wallet, today);
      state.expenses = state.expenses.map((entry) => entry.walletId === wallet.id ? { ...entry, walletId: destination.id } : entry);
    } else if (state.expenses.some((entry) => entry.walletId === wallet.id) || wallet.amount > 0) {
      state.wallets.push(wallet);
      modalType = "wallets";
      render();
      showToast("Dompet terakhir memiliki saldo atau transaksi. Tambahkan dompet lain sebelum menghapusnya.");
      return;
    }
    saveState();
    render();
    showToast("Dompet dihapus. Saldo dan transaksi tetap tersimpan.");
  } else if (confirmation.action === "delete-category") {
    const { name, type } = confirmation.payload;
    if (name === "Lainnya") {
      showToast("Kategori Lainnya tidak dapat dihapus.");
      return;
    }
    const used = state.expenses.some((entry) => entry.type === type && entry.category === name);
    if (used && !state.categories[type].includes("Lainnya")) state.categories[type].push("Lainnya");
    if (used) {
      state.expenses = state.expenses.map((entry) => entry.type === type && entry.category === name ? { ...entry, category: "Lainnya" } : entry);
    }
    state.categories[type] = state.categories[type].filter((category) => category !== name);
    if (type === "expense") state.categories.specialExpense = state.categories.specialExpense.filter((category) => category !== name);
    saveState();
    modalType = "categories";
    render();
    showToast(used ? "Transaksi dipindahkan ke Lainnya." : "Kategori dihapus.");
  }
}

// ---------------------------------------------------------------------------
// Submit
// ---------------------------------------------------------------------------

app.addEventListener("submit", (event) => {
  event.preventDefault();
  const form = event.target;
  const data = new FormData(form);
  if (form.id === "setup-form") {
    const amount = parseCurrencyInput(data.get("amount"));
    const dailyAllowance = parseCurrencyInput(data.get("dailyAllowance"));
    if (!Number.isSafeInteger(amount) || amount <= 0 || !Number.isSafeInteger(dailyAllowance) || dailyAllowance < 0) {
      form.querySelector(".form-error").textContent = "Masukkan saldo awal lebih dari Rp0 dan jatah harian yang valid.";
      return;
    }
    state.wallets = [{ id: crypto.randomUUID(), name: String(data.get("name")).trim() || "Dompet Utama", amount, dailyAllowance, startDate: toDateKey(today) }];
    saveState();
    render();
    if (Capacitor.isNativePlatform()) DailyNotifications.requestPermissions().catch((error) => console.error("Izin notifikasi tidak dapat diminta.", error));
    return;
  }
  if (form.id === "expense-form") {
    const amount = parseCurrencyInput(data.get("amount"));
    const entryType = selectValue(form, "entryType") === "income" ? "income" : "expense";
    const walletId = selectValue(form, "walletId");
    const category = selectValue(form, "category");
    const error = form.querySelector(".form-error");
    const previous = editingExpenseId && state.expenses.find((expense) => expense.id === editingExpenseId);
    const wallet = state.wallets.find((item) => item.id === walletId);
    if (!Number.isSafeInteger(amount) || amount <= 0 || !wallet || !state.categories[entryType].includes(category)) {
      error.textContent = "Periksa nominal, dompet, dan kategori transaksi.";
      return;
    }
    if (entryType === "expense") {
      const available = getWalletBalance(wallet, state.expenses.filter((entry) => entry.id !== editingExpenseId));
      if (amount > available) {
        error.textContent = `Nominal melebihi saldo tersedia ${rupiah(available)} di ${wallet.name}. Kurangi nominal atau pilih dompet lain.`;
        return;
      }
    }
    const recordedAt = new Date();
    const date = previous?.date || toDateKey(recordedAt);
    const time = previous?.time || recordedAt.toTimeString().slice(0, 5);
    const expense = {
      id: previous?.id || crypto.randomUUID(),
      type: entryType,
      walletId,
      amount,
      category,
      note: String(data.get("note") || "").trim(),
      date,
      time,
      timestamp: previous?.timestamp || `${date}T${time}:00`,
    };
    state.expenses = previous ? state.expenses.map((item) => item.id === previous.id ? expense : item) : [...state.expenses, expense];
    modalType = "";
    editingExpenseId = null;
    saveState();
    render();
    showToast(entryType === "income" ? "Pemasukan tersimpan dan menambah saldo." : "Pengeluaran tersimpan.");
    return;
  }
  if (form.id === "wallet-form") {
    const amount = parseCurrencyInput(data.get("amount"));
    const dailyAllowance = parseCurrencyInput(data.get("dailyAllowance"));
    if (!Number.isSafeInteger(amount) || amount <= 0 || !Number.isSafeInteger(dailyAllowance) || dailyAllowance < 0) {
      form.querySelector(".form-error").textContent = "Masukkan saldo dan jatah harian yang valid.";
      return;
    }
    const old = state.wallets.find((wallet) => wallet.id === editingWalletId);
    const wallet = {
      id: old?.id || crypto.randomUUID(),
      name: String(data.get("name")).trim() || "Dompet Utama",
      amount,
      dailyAllowance,
      startDate: old?.startDate || toDateKey(today),
    };
    state.wallets = old ? state.wallets.map((item) => item.id === old.id ? wallet : item) : [...state.wallets, wallet];
    saveState();
    modalType = "wallets";
    render();
    showToast(old ? "Dompet diperbarui." : "Dompet ditambahkan.");
    return;
  }
  if (form.id === "category-form") {
    const name = String(data.get("name")).trim();
    const categories = state.categories[editingCategoryType];
    if (!name || categories.some((category) => category.toLocaleLowerCase("id-ID") === name.toLocaleLowerCase("id-ID") && category !== editingCategoryName)) {
      form.querySelector(".form-error").textContent = "Nama kategori wajib diisi dan tidak boleh sama.";
      return;
    }
    if (editingCategoryName) {
      state.categories[editingCategoryType] = categories.map((category) => category === editingCategoryName ? name : category);
      state.expenses = state.expenses.map((entry) => entry.type === editingCategoryType && entry.category === editingCategoryName ? { ...entry, category: name } : entry);
    } else {
      state.categories[editingCategoryType].push(name);
    }
    if (editingCategoryType === "expense") {
      state.categories.specialExpense = state.categories.specialExpense.filter((category) => category !== editingCategoryName && category !== name);
      if (data.get("special") === "on") state.categories.specialExpense.push(name);
    }
    saveState();
    modalType = "categories";
    render();
    showToast(editingCategoryName ? "Kategori diperbarui." : "Kategori ditambahkan.");
    return;
  }
  if (form.id === "greeting-form") {
    const header = String(data.get("header") || "").trim();
    const footer = String(data.get("footer") || "").trim();
    state.greeting = { header: header === DEFAULT_GREETING.header ? "" : header, footer: footer === DEFAULT_GREETING.footer ? "" : footer };
    saveState();
    modalType = "";
    render();
    showToast("Teks sambutan disimpan.");
  }
});

// ---------------------------------------------------------------------------
// Input & change
// ---------------------------------------------------------------------------

app.addEventListener("input", (event) => {
  if (event.target.matches("[data-currency-input]")) {
    const digits = String(event.target.value).replace(/\D/g, "");
    event.target.value = digits ? new Intl.NumberFormat("id-ID").format(Number(digits)) : "";
  }
  if (event.target.closest("#expense-form") && event.target.name === "amount") updateExpenseValidation();
});

app.addEventListener("change", (event) => {
  const timeInput = event.target.closest("[data-time-edit]");
  if (timeInput) {
    const previous = timeInput.dataset.timeEdit;
    const next = timeInput.value;
    if (!/^\d{2}:\d{2}$/.test(next || "")) return;
    state.notifications.times = [...new Set(state.notifications.times.map((time) => (time === previous ? next : time)))].sort();
    saveState();
    render();
    showToast("Jam pengingat diperbarui.");
    return;
  }
  if (event.target.name === "reportFrom") reportFrom = event.target.value;
  if (event.target.name === "reportTo") reportTo = event.target.value;
});

render();
refreshPermission();
syncNotifications();


