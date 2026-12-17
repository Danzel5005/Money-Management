import "./fonts.css";
import "./style.css";
import { AutoCapture, CapacitorApp, CapacitorCalendar, DailyNotifications, FinanceExport, isNativePlatform } from "./native.js";
import { dateLabel, escapeHTML, formatCurrencyInput, icon, parseCurrencyInput, permissionStatus, rupiah, sidebarSwipeTarget, walletStack } from "./ui.js";
import { renderCalendar, renderHome, renderReports } from "./views.js";
import {
  renderCategoriesModal, renderCategoryForm, renderConfirmation, renderGreetingModal,
  renderTransactionChoiceModal, renderTransactionModal, renderTransferModal, renderWalletForm, renderWalletsModal,
} from "./modals.js";
import { toExpenseEntry } from "./auto-capture.js";
import { renderAutoCaptureSettings, renderInbox, renderOnboarding, renderParserTest } from "./auto-capture-view.js";
import { backupFilename, backupSummary, createBackup, parseBackup, serializeBackup } from "./backup.js";
import { renderBackupModal } from "./backup-view.js";
import { DEFAULT_GREETING, DEFAULT_NOTIFICATION_TIMES, VIEWS, acceptingCaptures, autoCapture, currentBudget, greetingText, normaliseState, saveState, setAfterSave, state, ui } from "./store.js";
import { app, showToast } from "./dom.js";
import { applyFont, applyTheme, initAppearance, setFont, setTheme } from "./appearance.js";
import { buildNotificationSnapshot, getTransferBalances, getWalletBalance, getWalletDailyAllowance, replaceTransferEntries, scopeWalletBudget, toDateKey, transferValidation } from "./budget.js";

const isPortraitQuery = window.matchMedia("(orientation: portrait) and (max-width: 900px)");
const isSidebarSwipeQuery = window.matchMedia("(orientation: landscape) and (min-width: 761px)");

initAppearance();

let dragStart = null;
let sheetGesture = null;
let swipeOnCalendar = false;
let sidebarGesture = null;
let cardSwipe = null;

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
    state, today: ui.today, greeting: { header: greetingText("header"), footer: greetingText("footer") },
    homeWalletId: ui.homeWalletId, reportWalletId: ui.reportWalletId, selectedWalletId: ui.selectedWalletId, showWalletBalances: ui.showWalletBalances, allWallets: budget.wallets,
    homeBudget: scopeWalletBudget(budget, ui.homeWalletId, ui.today),
    reportBudget: scopeWalletBudget(budget, ui.reportWalletId, ui.today),
    calendarBudget: budget,
    calendarDate: ui.calendarDate, reportRange: ui.reportRange, reportFrom: ui.reportFrom, reportTo: ui.reportTo, listLimit: ui.listLimit, reportType: ui.reportType, reportPeriod: ui.reportPeriod,
  };
  // Modal yang sama dirender ulang (time picker, pilih tema, dll): jaga posisi gulir
  // dan jangan putar ulang animasi, supaya tidak terasa "restart".
  const enteringModal = Boolean(ui.modalType) && ui.modalType !== ui.lastRenderedModal;
  if (enteringModal) ui.modalDirty = false;
  const prevCard = ui.modalType ? app.querySelector(".modal-card") : null;
  const keepModal = Boolean(prevCard) && ui.modalType === ui.lastRenderedModal;
  const modalScroll = keepModal ? prevCard.scrollTop : 0;
  // app.innerHTML rebuilds the whole page, which would otherwise throw the user
  // back to the top on every toggle/date tap. Restore it after the swap, and keep
  // the focused control focused so typing is not interrupted.
  const restoreScroll = !ui.modalType ? window.scrollY : 0;
  const focus = captureFocus();
  app.innerHTML = `
    <div class="app-shell ${ui.sidebarCollapsed ? "sidebar-collapsed" : ""}">
      <aside class="sidebar">
        <div class="sidebar-head"><a class="brand" href="#" aria-label="Dompet Jatah beranda"><span class="brand-mark">${icon("wallet", 21)}</span><span>dompet<span class="brand-soft">jatah</span></span></a></div>
        <div class="sidebar-label">MENU</div>
        ${navItems("side")}
        <div class="side-spacer"></div>
        <div class="side-wallets">${budget.wallets.map((wallet) => `<div><span>${escapeHTML(wallet.name)}</span><b>${rupiah(wallet.dailyAllowance)}/hari</b></div>`).join("")}</div>
        <button class="wallet-mini" data-action="settings" aria-label="Pengaturan dan dompet"><span class="mini-avatar">${icon("wallet", 19)}</span><span><b>${state.wallets.length} dompet</b><small>Jatah harian per dompet</small></span>${icon("right", 17)}</button>
      </aside>
      <main class="main-content">
        <header class="topbar"><div class="mobile-brand" aria-label="Dompet Jatah"><span class="brand-mark">${icon("wallet", 18)}</span><span>dompet<span class="brand-soft">jatah</span></span></div><div class="topbar-date">${dateLabel(ui.today, { weekday: "long", day: "numeric", month: "long" })}</div><button class="icon-button settings-button" aria-label="Pengaturan dompet" data-action="settings">${icon("settings")}</button></header>
        <section class="page-content"><div class="pager ${motion}">${renderView(view)}</div></section>
      </main>
      <nav class="bottom-nav" aria-label="Navigasi utama">${navItems("bottom")}</nav>
      <button class="fab" data-action="add-expense" aria-label="Catat transaksi" title="Catat transaksi">${icon("plus", 24)}</button>
      ${ui.modalType ? renderModal(budget) : ""}
      <div class="toast" role="status" aria-live="polite"></div>
    </div>`;
  ui.lastRenderedModal = ui.modalType || null;
  if (keepModal) {
    const backdrop = app.querySelector(".modal-backdrop");
    const card = app.querySelector(".modal-card");
    if (backdrop && card) {
      backdrop.classList.add("is-static");
      card.scrollTop = modalScroll;
    }
  }
  if (restoreScroll) window.scrollTo(0, restoreScroll);
  if (enteringModal && ui.modalType === "transaction") {
    app.querySelector('#expense-form [name="amount"]')?.focus({ preventScroll: true });
  } else {
    restoreFocus(focus);
  }
}

app.addEventListener("touchstart", (event) => {
  sheetGesture = null;
  if (!ui.modalType || !window.matchMedia("(max-width: 760px)").matches || event.touches.length !== 1) return;
  if (!event.target.closest(".modal-head") || event.target.closest("button")) return;
  const card = event.target.closest(".modal-card");
  if (card) sheetGesture = { card, y: event.touches[0].clientY };
}, { passive: true });

app.addEventListener("touchmove", (event) => {
  if (!sheetGesture || event.touches.length !== 1) return;
  const delta = Math.max(0, event.touches[0].clientY - sheetGesture.y);
  sheetGesture.card.classList.add("is-dragging");
  sheetGesture.card.style.transform = `translateY(${delta}px)`;
}, { passive: true });

app.addEventListener("touchend", (event) => {
  if (!sheetGesture) return;
  const { card, y } = sheetGesture;
  const delta = event.changedTouches[0].clientY - y;
  sheetGesture = null;
  card.classList.remove("is-dragging");
  card.style.transition = "";
  card.style.transform = "";
  if (delta > 120) closeModal();
}, { passive: true });

app.addEventListener("touchcancel", () => {
  if (!sheetGesture) return;
  sheetGesture.card.classList.remove("is-dragging");
  sheetGesture.card.style.transition = "";
  sheetGesture.card.style.transform = "";
  sheetGesture = null;
}, { passive: true });

function walletStackElement(expanded) {
  const template = document.createElement("template");
  template.innerHTML = walletStack({
    allWallets: currentBudget().wallets,
    homeWalletId: ui.homeWalletId,
    showWalletBalances: expanded,
  });
  return template.content.querySelector(".wallet-stack");
}

function copyElement(target, source) {
  for (const attribute of [...target.attributes]) target.removeAttribute(attribute.name);
  for (const attribute of source.attributes) target.setAttribute(attribute.name, attribute.value);
  target.replaceChildren(...[...source.childNodes].map((node) => node.cloneNode(true)));
}

function expandWalletStack() {
  const section = app.querySelector("[data-wallet-stack-section]");
  const stack = section?.querySelector("[data-wallet-stack]");
  if (!stack || stack.classList.contains("is-expanded")) return;
  const nextStack = walletStackElement(true);
  const nextCards = [...nextStack.querySelectorAll(".wallet-card")];
  const currentCard = stack.querySelector(".wallet-card");
  if (!nextCards.length || !currentCard) return;

  copyElement(currentCard, nextCards[0]);
  const enteringCards = nextCards.slice(1).map((card) => {
    card.classList.add("wallet-card-entering");
    return card;
  });
  const peeks = [...nextStack.querySelectorAll(".wallet-peek")];
  stack.replaceChildren(currentCard, ...enteringCards, ...peeks);
  stack.classList.remove("is-stacked");
  stack.classList.add("is-expanding");
  ui.showWalletBalances = true;
  stack.getBoundingClientRect();
  requestAnimationFrame(() => {
    stack.classList.add("is-expanded");
    stack.classList.remove("is-expanding");
    stack.querySelectorAll(".wallet-card-entering").forEach((card) => card.classList.remove("wallet-card-entering"));
  });
}

function collapseWalletStack(walletId = ui.homeWalletId === "all" ? currentBudget().wallets[0]?.id : ui.homeWalletId) {
  const section = app.querySelector("[data-wallet-stack-section]");
  const stack = section?.querySelector("[data-wallet-stack]");
  if (!stack || !stack.classList.contains("is-expanded")) return;
  const nextStack = walletStackElement(false);
  const nextCard = nextStack.querySelector(`.wallet-card[data-id="${CSS.escape(walletId)}"]`) || nextStack.querySelector(".wallet-card");
  const currentCard = stack.querySelector(`.wallet-card[data-id="${CSS.escape(walletId)}"]`) || stack.querySelector(".wallet-card");
  if (!nextCard || !currentCard) return;

  const index = [...stack.querySelectorAll(".wallet-card")].indexOf(currentCard);
  copyElement(currentCard, nextCard);
  currentCard.style.transition = "none";
  currentCard.style.transform = `translateY(${16 + index * 76 - 30}px)`;
  currentCard.getBoundingClientRect();
  const peeks = [...nextStack.querySelectorAll(".wallet-peek")];
  stack.replaceChildren(currentCard, ...peeks);
  stack.classList.remove("is-expanded", "is-expanding");
  if (currentBudget().wallets.length > 1) stack.classList.add("is-stacked");
  else stack.classList.remove("is-stacked");
  ui.showWalletBalances = false;
  requestAnimationFrame(() => {
    currentCard.style.transition = "";
    currentCard.style.transform = "";
  });
}

/**
 * Remembers enough about the focused control to find it again after
 * app.innerHTML replaces the DOM, so a re-render never loses your place.
 */
function captureFocus() {
  const el = document.activeElement;
  if (!el || el === document.body || !app.contains(el)) return null;
  const field = el.closest("[data-select]");
  const name = el.getAttribute("name");
  const action = el.dataset.action;
  const id = el.dataset.id;
  return {
    name, action, id,
    select: field?.dataset.select || null,
    tag: el.tagName,
    selectionStart: typeof el.selectionStart === "number" ? el.selectionStart : null,
    value: el.value ?? null,
  };
}

function restoreFocus(focus) {
  if (!focus) return;
  let el = null;
  if (focus.select) el = app.querySelector(`[data-select="${focus.select}"] .select-trigger`);
  else if (focus.name) el = app.querySelector(`[name="${focus.name}"]`);
  else if (focus.action && focus.id) el = app.querySelector(`[data-action="${focus.action}"][data-id="${CSS.escape(focus.id)}"]`);
  else if (focus.action) el = app.querySelector(`[data-action="${focus.action}"]`);
  if (!el) return;
  el.focus({ preventScroll: true });
  if (focus.selectionStart !== null && typeof el.setSelectionRange === "function") {
    try { el.setSelectionRange(focus.selectionStart, focus.selectionStart); } catch { /* not a text input */ }
  }
}

/** Light haptic for confirmations, deletions and toggles. Already used app-wide. */
function haptic() {
  try { navigator.vibrate?.(12); } catch { /* unsupported */ }
}

// ---------------------------------------------------------------------------
// Android Back: picker -> sheet -> wallet stack -> Beranda -> exit.
// Returns true when the press was consumed, so the app only closes at the root.
// ---------------------------------------------------------------------------

function handleBack() {
  if (app.querySelector(".select-field.is-open")) { closeSelects(); return true; }
  if (ui.timePicker) { ui.timePicker = null; rerenderModalInPlace(); return true; }
  if (ui.transferDatePickerOpen) { ui.transferDatePickerOpen = false; render(); return true; }
  if (ui.modalType) { closeModal(); return true; }
  if (ui.showWalletBalances) { collapseWalletStack(); return true; }
  if (ui.activeView !== "home") { setView("home"); return true; }
  return false;
}

if (isNativePlatform()) {
  CapacitorApp.addListener("backButton", () => {
    if (!handleBack()) CapacitorApp.exitApp();
  });
  const openAutoCaptureInboxFromUrl = (url) => {
    try {
      const target = new URL(url);
      if (target.protocol !== "dompetjatah:" || target.hostname !== "inbox") return;
      setView("inbox");
      loadAutoCapture({ silent: true });
    } catch {
      // Ignore unrelated or malformed app links.
    }
  };
  CapacitorApp.addListener("appUrlOpen", ({ url }) => openAutoCaptureInboxFromUrl(url));
  CapacitorApp.getLaunchUrl()
    .then((launch) => { if (launch?.url) openAutoCaptureInboxFromUrl(launch.url); })
    .catch(() => { /* Launch URL is optional for normal app startup. */ });
}

document.addEventListener("keydown", (event) => {
  if (event.key !== "Escape") return;
  if (!handleBack()) return;
  event.preventDefault();
});

/**
 * Render ulang HANYA isi modal yang sedang terbuka (time picker, tambah/hapus jam, dll).
 * Backdrop, halaman di belakang, dan elemen gulir modal tidak dibuat ulang, jadi posisi
 * gulir tetap dan tidak ada kedipan "restart".
 */
function rerenderModalInPlace() {
  const card = app.querySelector(".modal-card");
  if (!ui.modalType || !card) return render();
  const holder = document.createElement("template");
  holder.innerHTML = renderModal(currentBudget());
  const next = holder.content.querySelector(".modal-card");
  if (!next) return render();
  const scroll = card.scrollTop;
  card.innerHTML = next.innerHTML;
  card.scrollTop = scroll;
}

function navItems(place) {
  const titles = { home: "Beranda", inbox: "Konfirmasi", calendar: "Kalender", reports: "Laporan" };
  const icons = { home: "home", inbox: "bell", calendar: "calendar", reports: "chart" };
  const pending = autoCapture.pendingCount;
  return VIEWS.map((view) => {
    const badge = view === "inbox" && pending ? `<span class="nav-badge" aria-label="${pending} transaksi menunggu">${pending > 99 ? "99+" : pending}</span>` : "";
    return `<button class="${place === "bottom" ? "bottom-item" : "nav-item"} ${ui.activeView === view ? "active" : ""}" data-view="${view}" aria-label="${titles[view]}" title="${place === "side" && ui.sidebarCollapsed ? titles[view] : ""}">${icon(icons[view])}${badge}<span>${titles[view]}</span></button>`;
  }).join("");
}

function renderView(view) {
  if (ui.activeView === "calendar") return renderCalendar(view);
  if (ui.activeView === "reports") return renderReports(view);
  if (ui.activeView === "inbox") return renderAutoCaptureView();
  return renderHome(view);
}

function renderAutoCaptureView() {
  const granted = Boolean(autoCapture.permission?.granted);
  const apps = autoCapture.apps.filter((app) => app.enabled);
  if (!autoCaptureAvailable()) {
    // Auto-catat needs the native notification listener; say so instead of spinning.
    return `<div class="ac-inbox"><div class="card ac-empty">
      <div class="ac-empty-art">${icon("bell", 30)}</div>
      <h2>Hanya di aplikasi Android</h2>
      <p class="muted">Auto-catat membaca notifikasi bank dan e-wallet langsung di perangkat. Buka Dompet Jatah versi Android untuk memakainya.</p>
      <button class="primary-button" type="button" data-action="add-expense">Catat transaksi manual</button>
    </div></div>`;
  }
  if (!autoCapture.loaded && !autoCapture.error) return `<div class="ac-inbox">${renderInbox({ loading: true, transactions: [], permission: autoCapture.permission })}</div>`;
  if (autoCapture.error) {
    return `<div class="ac-inbox"><div class="card ac-empty"><h2>Kotak konfirmasi tidak tersedia</h2><p class="muted" role="alert">${escapeHTML(autoCapture.error)}</p><button class="primary-button" type="button" data-action="retry-autocapture">Coba lagi</button></div></div>`;
  }
  // Permission and app selection are part of onboarding, not a separate page.
  if (!granted || !apps.length) return renderOnboarding(autoCapture.permission, autoCapture.apps);
  return renderInbox({
    loading: autoCapture.loading,
    transactions: autoCapture.transactions,
    permission: autoCapture.permission,
    categories: state.categories,
  });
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
    state, budget, editingExpenseId: ui.editingExpenseId, editingWalletId: ui.editingWalletId, editingCategoryType: ui.editingCategoryType, editingCategoryName: ui.editingCategoryName,
    confirmationAction: ui.confirmationAction, permission: ui.notifyPermission, sharedPermission: settingsPermission(), greetingDraft: ui.greetingDraft, greetingDefaults: DEFAULT_GREETING,
    addTimeDraft: ui.addTimeDraft, draft: ui.modalDraft, transferDraft: ui.transferDraft, editingTransferId: ui.editingTransferId, timePicker: ui.timePicker,
    transferDatePickerOpen: ui.transferDatePickerOpen, transferDatePickerMonth: ui.transferDatePickerMonth,
    autoCapturePermission: autoCapture.permission, autoCaptureApps: autoCapture.apps, theme: ui.theme, font: ui.font,
    autoCaptureAvailable: autoCaptureAvailable(),
    autoCapturePending: autoCapture.pendingCount, autoCaptureDebug: ui.autoCaptureDebugEnabled,
    parserResult: autoCapture.parserResult || null,
  };
  if (ui.modalType === "transaction") return renderTransactionModal(ctx);
  if (ui.modalType === "transaction-choice") return renderTransactionChoiceModal();
  if (ui.modalType === "transfer") return renderTransferModal(ctx);
  if (ui.modalType === "wallets") return renderWalletsModal(ctx);
  if (ui.modalType === "wallet-form") return renderWalletForm(ctx);
  if (ui.modalType === "categories") return renderCategoriesModal(ctx);
  if (ui.modalType === "category-form") return renderCategoryForm(ctx);
  if (ui.modalType === "greeting") return renderGreetingModal(ctx);
  if (ui.modalType === "confirmation") return renderConfirmation(ctx);
  if (ui.modalType === "auto-capture-settings") return renderAutoCaptureSettings({
    permission: autoCapture.permission,
    apps: autoCapture.apps,
    pendingCount: autoCapture.pendingCount,
    debug: ui.autoCaptureDebugEnabled,
    theme: ui.theme,
  });
  if (ui.modalType === "parser-test") return renderParserTest(autoCapture.parserResult, autoCapture.apps);
  if (ui.modalType === "backup") return renderBackupModal({ summary: backupSummary(state), status: ui.backupStatus });
  return "";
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
  const triggerLabel = field.querySelector(".select-trigger span");
  if (triggerLabel) triggerLabel.textContent = label;
  field.querySelectorAll(".select-option, [data-choice-option]").forEach((option) => {
    const selected = option.dataset.value === value;
    option.classList.toggle("is-selected", selected);
    if (option.hasAttribute("aria-selected")) option.setAttribute("aria-selected", String(selected));
    if (option.hasAttribute("aria-pressed")) option.setAttribute("aria-pressed", String(selected));
  });
}

function handleSelectChoice(name, value, field) {
  const choice = field.querySelector(`.select-option[data-value="${CSS.escape(value)}"], [data-choice-option][data-value="${CSS.escape(value)}"]`);
  applySelectChoice(field, value, choice?.textContent.trim() || value);
  closeSelects();
  if (field.closest("#expense-form, #transfer-form")) ui.modalDirty = true;
  if (name === "homeWalletId") { ui.homeWalletId = value; state.homeWalletId = value; saveState(); render(); }
  else if (name === "reportWalletId") { ui.reportWalletId = value; state.reportWalletId = value; saveState(); render(); }
  else if (name === "selectedWalletId") { ui.selectedWalletId = value; render(); }
  else if (name === "reportRange") { ui.reportRange = value; ui.listLimit = 30; render(); }
  else if (name === "categoryType") { ui.editingCategoryType = value; render(); }
  else if (name === "walletId" || name === "category") refreshExpenseForm();
  else if (name === "fromWalletId" || name === "toWalletId") updateTransferSelect(name, value);
}

// ---------------------------------------------------------------------------
// Expense form validation (per dompet, saldo tidak boleh negatif)
// ---------------------------------------------------------------------------

function expenseEntryType(form) {
  return form.querySelector('input[name="entryType"]')?.value === "income" ? "income" : "expense";
}

function expenseFormState() {
  const form = app.querySelector("#expense-form");
  if (!form) return null;
  const walletId = selectValue(form, "walletId");
  const entryType = expenseEntryType(form);
  const amount = parseCurrencyInput(form.querySelector('[name="amount"]').value);
  const wallet = state.wallets.find((item) => item.id === walletId) || state.wallets[0];
  const available = getWalletBalance(wallet, state.expenses.filter((entry) => entry.id !== ui.editingExpenseId));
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

function refreshExpenseForm() {
  updateExpenseValidation();
}

function updateTransferSelect(name, value) {
  const form = app.querySelector("#transfer-form");
  if (!form) return;
  ui.transferDraft = {
    fromWalletId: name === "fromWalletId" ? value : selectValue(form, "fromWalletId"),
    toWalletId: name === "toWalletId" ? value : selectValue(form, "toWalletId"),
    amount: parseCurrencyInput(form.querySelector('[name="amount"]').value),
    fee: parseCurrencyInput(form.querySelector('[name="fee"]')?.value || "0"),
    date: form.querySelector('[name="date"]').value,
    note: form.querySelector('[name="note"]').value,
  };
  render();
}

function updateTransferValidation() {
  const form = app.querySelector("#transfer-form");
  if (!form) return;
  ui.transferDraft = {
    fromWalletId: selectValue(form, "fromWalletId"),
    toWalletId: selectValue(form, "toWalletId"),
    amount: parseCurrencyInput(form.querySelector('[name="amount"]').value),
    fee: parseCurrencyInput(form.querySelector('[name="fee"]')?.value || "0"),
    date: form.querySelector('[name="date"]').value,
    note: form.querySelector('[name="note"]').value,
  };
  const error = app.querySelector("#transfer-form .form-error");
  const submit = app.querySelector('#transfer-form button[type="submit"]');
  const validation = transferValidation(ui.transferDraft);
  const effectEntries = state.expenses.filter((entry) => entry.id !== ui.editingTransferId && entry.linkedTransferId !== ui.editingTransferId);
  const balances = getTransferBalances(state.wallets, effectEntries, ui.transferDraft);
  const from = state.wallets.find((wallet) => wallet.id === ui.transferDraft.fromWalletId);
  if (error) error.textContent = validation || (!balances.sufficient ? `Saldo ${from?.name || "dompet asal"} tidak cukup untuk nominal dan biaya admin.` : "");
  if (submit) submit.disabled = Boolean(validation) || !balances.sufficient;
  const preview = form.querySelector(".transfer-preview b");
  if (preview) {
    const from = state.wallets.find((wallet) => wallet.id === ui.transferDraft.fromWalletId);
    const to = state.wallets.find((wallet) => wallet.id === ui.transferDraft.toWalletId);
    const effectEntries = state.expenses.filter((entry) => entry.id !== ui.editingTransferId && entry.linkedTransferId !== ui.editingTransferId);
    preview.innerHTML = `${escapeHTML(from?.name || "Dompet asal")}: ${rupiah(balances.fromBalance)} → ${rupiah(balances.fromAfter)}<br>${escapeHTML(to?.name || "Dompet tujuan")}: ${rupiah(balances.toBalance)} → ${rupiah(balances.toAfter)}`;
  }
  const feeSummary = form.querySelector("[data-transfer-fee]");
  if (feeSummary) feeSummary.textContent = rupiah(ui.transferDraft.fee);
}

// ---------------------------------------------------------------------------
// Modals
// ---------------------------------------------------------------------------

function closeModal() {
  if (ui.modalDirty && !window.confirm("Perubahan belum disimpan. Buang perubahan ini?")) return;
  ui.modalDirty = false;
  const backdrop = app.querySelector(".modal-backdrop");
  const finish = () => {
    ui.modalType = "";
    ui.editingExpenseId = null;
    ui.editingTransferId = null;
    ui.transferDraft = null;
    ui.transferDatePickerOpen = false;
    ui.modalDirty = false;
    ui.confirmationAction = null;
    ui.backupStatus = "";
    render();
  };
  if (!backdrop) return finish();
  backdrop.classList.add("is-closing");
  setTimeout(finish, 160);
}

function openSettings() {
  ui.modalType = "wallets";
  render();
  refreshPermission();
  loadAutoCapture({ silent: true });
}

function askConfirmation({ title, message, action, payload = {}, danger = false, confirmLabel }) {
  ui.confirmationAction = { title, message, action, payload, danger, confirmLabel };
  ui.modalType = "confirmation";
  render();
}

function openExpense(id = null) {
  const current = new Date();
  if (toDateKey(current) !== toDateKey(ui.today)) {
    ui.calendarDate = new Date(current.getFullYear(), current.getMonth(), 1);
  }
  ui.today = current;
  ui.editingExpenseId = id;
  ui.modalType = "transaction";
  render();
}

function openTransfer(id = null) {
  ui.editingExpenseId = null;
  ui.editingTransferId = id;
  ui.transferDraft = null;
  const transfer = id && state.expenses.find((entry) => entry.id === id && entry.type === "transfer");
  ui.transferDatePickerMonth = transfer?.date || toDateKey(ui.today);
  ui.transferDatePickerOpen = false;
  ui.modalType = "transfer";
  render();
}

// ---------------------------------------------------------------------------
// Auto-catat dari notifikasi
// ---------------------------------------------------------------------------

function autoCaptureAvailable() {
  return isNativePlatform();
}

async function loadAutoCapture({ silent = false } = {}) {
  if (!autoCaptureAvailable()) return;
  if (!silent) autoCapture.loading = true;
  try {
    const [permission, appsResult, pending] = await Promise.all([
      AutoCapture.getPermissionStatus(),
      AutoCapture.getMonitoredApps(),
      AutoCapture.getPendingTransactions(),
    ]);
    autoCapture.permission = permission;
    autoCapture.apps = appsResult.apps || [];
    autoCapture.transactions = pending.transactions || [];
    autoCapture.pendingCount = pending.count || 0;
    autoCapture.error = "";
    autoCapture.loaded = true;
  } catch (error) {
    console.error("Data auto-catat tidak dapat dibaca.", error);
    autoCapture.error = "Data auto-catat tidak dapat dibaca dari perangkat ini.";
  } finally {
    autoCapture.loading = false;
    refreshPermissionLabels();
    refreshAutoCaptureUi();
  }
}

/** Repaints only the pieces that changed, so the inbox item scroll position survives. */
function refreshAutoCaptureUi() {
  document.querySelectorAll('[data-view="inbox"]').forEach((button) => {
    const existing = button.querySelector(".nav-badge");
    const count = autoCapture.pendingCount;
    if (!count) { if (existing) existing.remove(); return; }
    const label = count > 99 ? "99+" : String(count);
    if (existing) { existing.textContent = label; return; }
    const span = document.createElement("span");
    span.className = "nav-badge";
    span.setAttribute("aria-label", `${count} transaksi menunggu`);
    span.textContent = label;
    button.appendChild(span);
  });
  if (ui.activeView === "inbox") {
    const container = app.querySelector(".page-content");
    if (container) container.innerHTML = `<div class="pager">${renderAutoCaptureView()}</div>`;
  }
}

async function toggleMonitoredApp(packageName) {
  const app_ = autoCapture.apps.find((item) => item.packageName === packageName);
  if (!app_) return;
  try {
    await AutoCapture.setMonitoredApp({ packageName, enabled: !app_.enabled });
    app_.enabled = !app_.enabled;
    haptic();
    if (ui.modalType) render();
    else refreshAutoCaptureUi();
    // Turning the first app on should reveal the inbox immediately.
    if (app_.enabled && !autoCapture.transactions.length) loadAutoCapture({ silent: true });
  } catch (error) {
    console.error("Pilihan aplikasi tidak dapat disimpan.", error);
    showToast("Pilihan aplikasi gagal disimpan.");
  }
}

function handleAutoCaptureAction(action, id) {
  if (action === "accept") return acceptCapture(id);
  if (action === "ignore") return ignoreCapture(id);
  if (action === "edit") return openCaptureEditor(id);
  if (action === "undo") return undoCaptureAction();
  if (action === "accept-all") return acceptAllCaptures();
  if (action === "open-permission") {
    AutoCapture.openNotificationAccessSettings()
      .catch((error) => {
        console.error("Pengaturan akses notifikasi tidak dapat dibuka.", error);
        showToast("Buka Pengaturan > Aplikasi > Akses khusus > Akses notifikasi.");
      });
    return;
  }
  if (action === "open-settings") return openAutoCaptureSettings();
  if (action === "open-autocapture-settings") return openAutoCaptureSettings();
  if (action === "open-inbox") { ui.modalType = ""; setView("inbox"); return; }
  if (action === "open-battery") {
    AutoCapture.openBatterySettings()
      .catch(() => {
        showToast("Buka Pengaturan > Baterai > Optimasi baterai, lalu izinkan Dompet Jatah.");
      });
    return;
  }
  if (action === "toggle-raw") {
    const enabled = !autoCapture.permission?.rawLoggingEnabled;
    AutoCapture.setRawLogging({ enabled })
      .then(() => loadAutoCapture({ silent: true }))
      .then(() => { if (ui.modalType) render(); })
      .catch((error) => console.error("Preferensi teks mentah gagal disimpan.", error));
    return;
  }
  if (action === "delete-pending") {
    askConfirmation({
      title: "Hapus semua transaksi menunggu?",
      message: "Transaksi yang belum dikonfirmasi akan dihapus. Transaksi yang sudah tercatat tidak terpengaruh.",
      action: "delete-pending",
      danger: true,
      confirmLabel: "Hapus semua",
    });
    return;
  }
  if (action === "open-parser-test") { ui.modalType = "parser-test"; render(); return; }
}

async function runAutoCaptureConfirmation(action) {
  if (action === "delete-pending") {
    try {
      const { deleted } = await AutoCapture.deleteAllPendingTransactions();
      ui.undoAction = null;
      await loadAutoCapture({ silent: true });
      ui.modalType = "";
      render();
      showToast(`${deleted} transaksi menunggu dihapus.`);
    } catch (error) {
      console.error("Transaksi menunggu tidak dapat dihapus.", error);
      showToast("Gagal menghapus transaksi menunggu.");
    }
  }
}

function openAutoCaptureSettings() {
  ui.modalType = "auto-capture-settings";
  render();
  loadAutoCapture({ silent: true });
}

/**
 * Accepts one capture.
 *
 * The native side claims the row exactly once, then the final transaction is
 * created through the existing validated path and persisted with saveState().
 * If that fails the claim is reverted so the capture is never lost.
 */
async function acceptCapture(id) {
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
    ui.undoAction = { type: "accept", pendingId: id, expenseId: entry.id };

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
    if (!ui.modalType) render();
    showUndoToast(entry.type === "income" ? "Pemasukan tersimpan." : "Pengeluaran tersimpan.");
  } catch (error) {
    console.error("Transaksi tidak dapat dikonfirmasi.", error);
    if (saved) {
      // Sudah tercatat. Jangan dikembalikan ke kotak masuk (akan terhitung dua kali).
      try {
        await loadAutoCapture({ silent: true });
      } catch (reloadError) {
        console.error("Kotak konfirmasi tidak dapat diperbarui.", reloadError);
      }
      showToast("Transaksi tersimpan.");
    } else {
      await revert();
      showToast("Transaksi gagal disimpan.");
    }
  } finally {
    acceptingCaptures.delete(id);
  }
}

/** Category for a capture: merchant rule, else parser suggestion, else first valid. */
function resolveAutoCategory(transaction) {
  const list = state.categories[transaction.type] || [];
  if (!list.length) return null;
  const suggested = transaction.suggestedCategory;
  if (suggested && list.includes(suggested)) return suggested;
  return transaction.type === "income" ? (list.includes("Lainnya") ? "Lainnya" : list[0]) : (list.includes("Lainnya") ? "Lainnya" : list[0]);
}

async function ignoreCapture(id) {
  try {
    await AutoCapture.ignoreTransaction({ id });
    ui.undoAction = { type: "ignore", pendingId: id };
    await loadAutoCapture({ silent: true });
    if (!ui.modalType) render();
    showUndoToast("Transaksi diabaikan.");
  } catch (error) {
    console.error("Transaksi tidak dapat diabaikan.", error);
    showToast("Gagal mengabaikan transaksi.");
  }
}

async function undoCaptureAction() {
  if (!ui.undoAction) return;
  const action = ui.undoAction;
  ui.undoAction = null;
  try {
    if (action.type === "accept") {
      // Reverse both sides so the record and the inbox stay consistent.
      state.expenses = state.expenses.filter((entry) => entry.id !== action.expenseId);
      saveState();
      await AutoCapture.restoreTransaction({ id: action.pendingId });
      showToast("Konfirmasi dibatalkan.");
    } else if (action.type === "ignore") {
      await AutoCapture.restoreTransaction({ id: action.pendingId });
      showToast("Transaksi dikembalikan.");
    }
    await loadAutoCapture({ silent: true });
    render();
  } catch (error) {
    console.error("Tindakan tidak dapat dibatalkan.", error);
    showToast("Tidak dapat membatalkan tindakan.");
  }
}

async function acceptAllCaptures() {
  const eligible = autoCapture.transactions.filter((item) => !item.possibleDuplicate && item.confidence >= 60);
  if (!eligible.length) {
    showToast("Tidak ada transaksi yang aman diterima sekaligus.");
    return;
  }
  let accepted = 0;
  for (const item of eligible) {
    await acceptCapture(item.id);
    accepted += 1;
  }
  showToast(`${accepted} transaksi dikonfirmasi.`);
}

function showUndoToast(message) {
  const toast = app.querySelector(".toast");
  if (!toast) return;
  toast.innerHTML = `<span>${escapeHTML(message)}</span><button class="toast-undo" type="button" data-ac-action="undo">Urungkan</button>`;
  toast.classList.add("visible");
  clearTimeout(showUndoToast.timer);
  showUndoToast.timer = setTimeout(() => {
    toast.classList.remove("visible");
    ui.undoAction = null;
  }, 5000);
}

function openCaptureEditor(id) {
  const item = autoCapture.transactions.find((row) => row.id === id);
  if (!item) return;
  ui.modalDraft = {
    acId: item.id,
    entryType: item.type,
    amount: item.amount,
    category: resolveAutoCategory(item),
    note: item.merchant || "",
    walletId: state.wallets[0]?.id,
  };
  ui.modalType = "transaction";
  ui.editingExpenseId = null;
  render();
}

// ---------------------------------------------------------------------------
// Pemilih waktu kustom (pengganti <input type="time">)
// ---------------------------------------------------------------------------

function openTimePicker(target, key) {
  const current = target === "draft" ? ui.addTimeDraft : key;
  const time = /^\d{2}:\d{2}$/.test(current) ? current : "12:00";
  ui.timePicker = { target, key, time };
  rerenderModalInPlace();
  // Jump the columns to the selected row once the markup exists.
  requestAnimationFrame(() => {
    scrollPickerToSelected();
    app.querySelector(".time-picker")?.scrollIntoView({ block: "nearest" });
  });
}

/** Re-renders the picker columns in place so the scroll position is not lost. */
function repaintTimePicker() {
  const host = app.querySelector(".time-picker");
  if (!host || !ui.timePicker) return;
  const hours = host.querySelector('[data-column="hour"]');
  const minutes = host.querySelector('[data-column="minute"]');
  const [hour, minute] = ui.timePicker.time.split(":");
  for (const [column, selected] of [[hours, hour], [minutes, minute]]) {
    if (!column) continue;
    column.querySelectorAll(".time-option").forEach((option) => {
      const active = option.dataset.value === selected;
      option.classList.toggle("is-selected", active);
      option.setAttribute("aria-selected", String(active));
    });
    const target = column.querySelector(`[data-value="${selected}"]`);
    if (target) column.scrollTop = target.offsetTop - column.clientHeight / 2 + target.offsetHeight / 2;
  }
  const label = host.querySelector(".time-picker-value");
  if (label) label.textContent = ui.timePicker.time;
  const confirm = host.querySelector('[data-action="confirm-time-picker"]');
  if (confirm) confirm.textContent = `Pakai ${ui.timePicker.time}`;
}

function scrollPickerToSelected() {
  const host = app.querySelector(".time-picker");
  if (!host || !ui.timePicker) return;
  const [hour, minute] = ui.timePicker.time.split(":");
  for (const [columnName, selected] of [["hour", hour], ["minute", minute]]) {
    const column = host.querySelector(`[data-column="${columnName}"]`);
    const target = column?.querySelector(`[data-value="${selected}"]`);
    if (column && target) column.scrollTop = target.offsetTop - column.clientHeight / 2 + target.offsetHeight / 2;
  }
}

function pickTime(kind, value) {
  if (!ui.timePicker) return;
  const [hour, minute] = ui.timePicker.time.split(":");
  ui.timePicker.time = kind === "hour" ? `${value}:${minute}` : `${hour}:${value}`;
  repaintTimePicker();
}

function applyTimePicker() {
  if (!ui.timePicker) return;
  const { target, key, time } = ui.timePicker;
  ui.timePicker = null;
  if (target === "draft") {
    ui.addTimeDraft = time;
  } else {
    state.notifications.times = [...new Set(state.notifications.times.map((item) => (item === key ? time : item)))].sort();
    saveState();
    showToast("Jam pengingat diperbarui.");
  }
  rerenderModalInPlace();
}

// ---------------------------------------------------------------------------
// Notifications
// ---------------------------------------------------------------------------

function syncNotifications() {
  if (!isNativePlatform() || !state.wallets.length) return;
  const budget = currentBudget();
  const snapshot = buildNotificationSnapshot(budget.wallets, toDateKey(new Date()));
  DailyNotifications.updateSnapshot({
    wallets: snapshot.wallets,
    dateKey: snapshot.dateKey,
    times: state.notifications.times,
    enabled: state.notifications.enabled,
  }).catch((error) => console.error("Jadwal notifikasi tidak dapat diperbarui.", error));
}

function settingsPermission() {
  if (!ui.notifyPermission) return null;
  if (!autoCaptureAvailable()) return ui.notifyPermission;
  if (autoCapture.error) return { checkFailed: true };
  if (!autoCapture.loaded || !autoCapture.permission) return null;
  return {
    notificationsAllowed: Boolean(ui.notifyPermission.notificationsAllowed && autoCapture.permission.granted),
  };
}

function refreshPermissionLabels() {
  const status = permissionStatus(settingsPermission());
  app.querySelectorAll("[data-permission-label], [data-ac-permission-label]").forEach((label) => {
    label.textContent = status.text;
    label.classList.toggle("permission-ok", status.allowed);
    label.classList.toggle("permission-warn", !status.allowed);
  });
}

async function refreshPermission() {
  try {
    if (isNativePlatform()) {
      ui.notifyPermission = await DailyNotifications.getStatus();
    } else if (typeof Notification !== "undefined") {
      ui.notifyPermission = { notificationsAllowed: Notification.permission === "granted", exactAlarmAllowed: true };
    } else {
      ui.notifyPermission = { notificationsAllowed: false, exactAlarmAllowed: false };
    }
  } catch (error) {
    console.error("Status izin notifikasi tidak dapat dibaca.", error);
    ui.notifyPermission = { notificationsAllowed: false, exactAlarmAllowed: false };
  }
  refreshPermissionLabels();
  const button = app.querySelector('[data-action="request-notifications"]');
  if (button) button.hidden = Boolean(ui.notifyPermission.notificationsAllowed);
  return ui.notifyPermission;
}

async function requestNotifications() {
  try {
    if (!isNativePlatform()) {
      if (typeof Notification === "undefined") {
        showToast("Peramban ini tidak mendukung notifikasi.");
      } else {
        const permission = await Notification.requestPermission();
        ui.notifyPermission = { notificationsAllowed: permission === "granted", exactAlarmAllowed: true };
        showToast(permission === "granted" ? "Izin notifikasi aktif." : "Izin notifikasi belum diberikan.");
      }
      await refreshPermission();
      if (ui.modalType === "wallets") render();
      return;
    }
    const result = await DailyNotifications.requestPermissions();
    ui.notifyPermission = result;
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
  if (ui.modalType === "wallets") render();
}

// ---------------------------------------------------------------------------
// Kalender perangkat
// ---------------------------------------------------------------------------

async function createCalendarReminder() {
  try {
    if (isNativePlatform()) {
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
    if (isNativePlatform()) {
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
  if (ui.reportRange === "today") {
    const key = toDateKey(ui.today);
    return { from: key, to: key };
  }
  if (ui.reportRange === "month") return { from: `${toDateKey(ui.today).slice(0, 7)}-01`, to: toDateKey(ui.today) };
  return { from: ui.reportFrom, to: ui.reportTo };
}

function reportEntries() {
  const { from, to } = reportRangeKeys();
  const walletFilter = ui.reportWalletId === "all" ? null : ui.reportWalletId;
  return state.expenses.filter((entry) => entry.date >= from && entry.date <= to && (
    !walletFilter ||
    (entry.type === "transfer"
      ? entry.fromWalletId === walletFilter || entry.toWalletId === walletFilter
      : entry.walletId === walletFilter)
  ));
}

function exportReportPdf() {
  const entries = reportEntries();
  const timeOf = (entry) => new Date(`${entry.date}T${entry.time || "12:00"}`);
  const rows = entries.map((entry) => ({
    type: entry.type === "income" ? "Pemasukan" : entry.type === "transfer" ? "Transfer" : "Pengeluaran",
    date: `${dateLabel(timeOf(entry), { day: "2-digit", month: "short", year: "numeric" })} ${entry.time || ""}`.trim(),
    category: entry.type === "transfer" ? "Transfer" : entry.category,
    wallet: entry.type === "transfer"
      ? `${state.wallets.find((wallet) => wallet.id === entry.fromWalletId)?.name || "Dompet"} → ${state.wallets.find((wallet) => wallet.id === entry.toWalletId)?.name || "Dompet"}`
      : state.wallets.find((wallet) => wallet.id === entry.walletId)?.name || "Dompet",
    note: entry.note || "-",
    amount: rupiah(entry.amount),
  }));
  const income = entries.filter((entry) => entry.type === "income").reduce((sum, entry) => sum + entry.amount, 0);
  const expense = entries.filter((entry) => entry.type === "expense").reduce((sum, entry) => sum + entry.amount, 0);
  const { from, to } = reportRangeKeys();
  const walletLabel = ui.reportWalletId === "all" ? "Semua Dompet" : state.wallets.find((wallet) => wallet.id === ui.reportWalletId)?.name || "Semua Dompet";
  const report = { rows, from, to, walletLabel, totalIncome: rupiah(income), totalExpense: rupiah(expense), difference: rupiah(income - expense) };
  if (isNativePlatform()) {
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
  return `<!doctype html><html lang="id"><meta charset="utf-8"><title>Laporan keuangan</title><style>body{font:12px Arial,sans-serif;color:#222}h1{font-size:20px}table{width:100%;border-collapse:collapse;margin:12px 0 24px}th,td{border:1px solid #bbb;padding:6px;text-align:left}th:last-child,td:last-child{text-align:right}.totals{margin-top:24px;text-align:right}</style><h1>Laporan keuangan</h1><p>${escapeHTML(report.from)} - ${escapeHTML(report.to)} · ${escapeHTML(report.walletLabel)}</p><h2>Pemasukan</h2><table><thead><tr><th>Tanggal & jam</th><th>Kategori</th><th>Dompet</th><th>Keterangan</th><th>Nominal</th></tr></thead><tbody>${table("Pemasukan")}</tbody></table><h2>Pengeluaran</h2><table><thead><tr><th>Tanggal & jam</th><th>Kategori</th><th>Dompet</th><th>Keterangan</th><th>Nominal</th></tr></thead><tbody>${table("Pengeluaran")}</tbody></table><h2>Transfer</h2><table><thead><tr><th>Tanggal & jam</th><th>Kategori</th><th>Dompet</th><th>Keterangan</th><th>Nominal</th></tr></thead><tbody>${table("Transfer")}</tbody></table><div class="totals">Total pemasukan: ${report.totalIncome}<br>Total pengeluaran: ${report.totalExpense}<br>Selisih: ${report.difference}</div></html>`;
}

// ---------------------------------------------------------------------------
// Backup catatan
// ---------------------------------------------------------------------------

function setBackupStatus(message) {
  ui.backupStatus = message;
  const status = app.querySelector("[data-backup-status]");
  if (status) status.textContent = message;
}

function downloadBackup() {
  const filename = backupFilename(new Date());
  const data = serializeBackup(createBackup(state));
  if (isNativePlatform()) {
    FinanceExport.saveBackup({ filename, data }).then(() => {
      setBackupStatus("File backup siap dibagikan.");
    }).catch((error) => {
      console.error("Backup tidak dapat disimpan.", error);
      setBackupStatus("Backup tidak dapat disimpan.");
    });
    return;
  }
  try {
    const url = URL.createObjectURL(new Blob([data], { type: "application/json" }));
    const link = document.createElement("a");
    link.href = url;
    link.download = filename;
    document.body.append(link);
    link.click();
    link.remove();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
    setBackupStatus("File backup diunduh.");
  } catch (error) {
    console.error("Backup tidak dapat diunduh.", error);
    setBackupStatus("Backup tidak dapat disimpan.");
  }
}

async function restoreBackupFile(input) {
  const file = input.files?.[0];
  if (!file) return;
  let text = "";
  try {
    text = await file.text();
  } catch (error) {
    console.error("File backup tidak dapat dibaca.", error);
    setBackupStatus("File backup tidak dapat dibaca.");
    input.value = "";
    return;
  }
  const parsed = parseBackup(text);
  input.value = "";
  if (!parsed.ok) {
    setBackupStatus(parsed.error);
    return;
  }
  ui.backupStatus = "";
  askConfirmation({
    title: "Pulihkan backup?",
    message: "Semua catatan, dompet, dan pengaturan yang ada sekarang akan diganti dengan isi file backup.",
    action: "restore-backup",
    payload: { state: parsed.state },
    danger: true,
    confirmLabel: "Pulihkan",
  });
}

// ---------------------------------------------------------------------------
// Waktu & navigasi
// ---------------------------------------------------------------------------

function refreshToday() {
  const current = new Date();
  if (toDateKey(current) !== toDateKey(ui.today)) {
    ui.today = current;
    ui.calendarDate = new Date(ui.today.getFullYear(), ui.today.getMonth(), 1);
    syncNotifications();
    render();
  }
}

document.addEventListener("visibilitychange", () => {
  if (document.hidden) return;
  refreshToday();
  refreshPermission();
  loadAutoCapture({ silent: true });
});
window.addEventListener("focus", () => {
  refreshToday();
  refreshPermission();
  loadAutoCapture({ silent: true });
});
setInterval(refreshToday, 60_000);

function isPortraitMobile() {
  return isPortraitQuery.matches;
}

function setView(view, motion = "") {
  if (view === ui.activeView || !VIEWS.includes(view)) return;
  const previous = VIEWS.indexOf(ui.activeView);
  ui.activeView = view;
  render({ motion: motion || (VIEWS.indexOf(view) > previous ? "slide-in-right" : "slide-in-left") });
}

// ---------------------------------------------------------------------------
// Geser horizontal. Satu gestur, satu arti, ditentukan oleh tempat sentuhan
// DIMULAI: di dalam kartu kalender -> ganti bulan; di luarnya -> ganti halaman.
// Gestur yang sudah jelas horizontal menekan klik berikutnya, jadi geseran tidak
// pernah memilih tanggal secara tidak sengaja. Ketukan biasa tidak tersentuh.
// ---------------------------------------------------------------------------

const SWIPE_AXIS_SLOP = 10;
const SWIPE_MIN_DISTANCE = 56;
let suppressClickUntil = 0;

function resetSwipeVisual() {
  const pager = app.querySelector(".pager");
  if (pager) pager.style.transform = "";
  const card = app.querySelector(".calendar-card");
  if (card) card.style.transform = "";
}

function setSidebarCollapsed(collapsed) {
  if (ui.sidebarCollapsed === collapsed) return;
  ui.sidebarCollapsed = collapsed;
  state.sidebarCollapsed = collapsed;
  saveState();
  render();
}

app.addEventListener("touchstart", (event) => {
  sidebarGesture = null;
  if (
    event.touches.length !== 1 ||
    ui.modalType ||
    !isSidebarSwipeQuery.matches ||
    !event.target.closest(".sidebar")
  ) return;
  const touch = event.touches[0];
  sidebarGesture = { x: touch.clientX, y: touch.clientY };
}, { passive: true });

app.addEventListener("touchend", (event) => {
  if (!sidebarGesture) return;
  const { x, y } = sidebarGesture;
  sidebarGesture = null;
  const touch = event.changedTouches[0];
  const dx = touch.clientX - x;
  const dy = touch.clientY - y;
  const collapse = sidebarSwipeTarget(ui.sidebarCollapsed, dx, dy);
  if (collapse === null) return;
  suppressClickUntil = Date.now() + 400;
  setSidebarCollapsed(collapse);
}, { passive: true });

app.addEventListener("touchcancel", () => { sidebarGesture = null; }, { passive: true });

app.addEventListener("touchstart", (event) => {
  dragStart = null;
  swipeOnCalendar = false;
  if (event.touches.length !== 1 || ui.modalType || !isPortraitMobile()) return;
  // Elemen yang punya geser horizontal sendiri tidak ikut berpindah halaman/bulan.
  if (event.target.closest(".bar-chart, .select-menu, .time-list, .transaction-filter-chips, input")) return;
  swipeOnCalendar = Boolean(event.target.closest(".calendar-card"));
  dragStart = { x: event.touches[0].clientX, y: event.touches[0].clientY, horizontal: false };
}, { passive: true });

app.addEventListener("touchmove", (event) => {
  if (!dragStart) return;
  const dx = event.touches[0].clientX - dragStart.x;
  const dy = event.touches[0].clientY - dragStart.y;
  if (!dragStart.horizontal) {
    // Tunggu gerakan cukup besar sebelum memutuskan sumbu; scroll vertikal dilepas.
    if (Math.max(Math.abs(dx), Math.abs(dy)) < SWIPE_AXIS_SLOP) return;
    if (Math.abs(dy) > Math.abs(dx)) {
      dragStart = null;
      swipeOnCalendar = false;
      return;
    }
    dragStart.horizontal = true;
  }
  const target = swipeOnCalendar ? app.querySelector(".calendar-card") : app.querySelector(".pager");
  if (target) target.style.transform = `translateX(${dx * 0.35}px)`;
}, { passive: true });

app.addEventListener("touchend", (event) => {
  if (!dragStart) return;
  const { horizontal } = dragStart;
  const touch = event.changedTouches[0];
  const dx = touch.clientX - dragStart.x;
  const dy = touch.clientY - dragStart.y;
  const onCalendar = swipeOnCalendar;
  dragStart = null;
  swipeOnCalendar = false;
  resetSwipeVisual();
  // Sudah jelas menggeser: jangan biarkan "klik" yang menyusul memilih tanggal.
  if (horizontal) suppressClickUntil = Date.now() + 400;
  if (Math.abs(dx) < SWIPE_MIN_DISTANCE || Math.abs(dx) < Math.abs(dy) * 1.5) return;
  if (onCalendar) {
    shiftCalendarMonth(dx < 0 ? 1 : -1);
    return;
  }
  const index = VIEWS.indexOf(ui.activeView);
  const next = dx < 0 ? index + 1 : index - 1;
  if (next < 0 || next >= VIEWS.length) return;
  setView(VIEWS[next], dx < 0 ? "slide-in-right" : "slide-in-left");
}, { passive: true });

app.addEventListener("touchcancel", () => {
  dragStart = null;
  swipeOnCalendar = false;
  resetSwipeVisual();
}, { passive: true });

// Fase capture: berjalan sebelum handler klik utama dan memblokirnya.
app.addEventListener("click", (event) => {
  const reportChip = event.target.closest("[data-report-type]");
  if (reportChip) {
    ui.reportType = reportChip.dataset.reportType;
    ui.listLimit = 30;
    render();
    return;
  }
  if (Date.now() < suppressClickUntil) {
    event.stopPropagation();
    event.preventDefault();
  }
}, true);

// ---------------------------------------------------------------------------
// Geser kartu konfirmasi: kanan = terima, kiri = abaikan.
// Dimulai dengan mengosongkan dragStart supaya navigasi halaman tidak ikut
// bergeser; tombol yang terlihat tetap menjadi alternatif yang setara.
// ---------------------------------------------------------------------------

const SWIPE_THRESHOLD = 96;

function clearCardSwipe({ animate = false } = {}) {
  if (!cardSwipe) return;
  const { card } = cardSwipe;
  card.classList.remove("is-swiping");
  if (animate) {
    card.style.transition = "transform .18s ease, opacity .18s ease";
    card.style.transform = "";
    card.style.opacity = "";
    setTimeout(() => { card.style.transition = ""; }, 200);
  } else {
    card.style.transform = "";
    card.style.opacity = "";
  }
  cardSwipe = null;
}

app.addEventListener("touchstart", (event) => {
  const card = event.target.closest(".ac-card");
  if (!card || event.touches.length !== 1) return;
  // Cancels the page pager for this gesture.
  dragStart = null;
  cardSwipe = { card, x: event.touches[0].clientX, y: event.touches[0].clientY, dx: 0, horizontal: false };
}, { passive: true });

app.addEventListener("touchmove", (event) => {
  if (!cardSwipe || event.touches.length !== 1) return;
  const touch = event.touches[0];
  const dx = touch.clientX - cardSwipe.x;
  const dy = touch.clientY - cardSwipe.y;
  if (!cardSwipe.horizontal) {
    // Only claim the gesture once it is clearly horizontal, so vertical
    // scrolling inside the list keeps working normally.
    if (Math.abs(dx) < 12 || Math.abs(dx) < Math.abs(dy) * 1.2) return;
    cardSwipe.horizontal = true;
    cardSwipe.card.classList.add("is-swiping");
  }
  if (!cardSwipe.horizontal) return;
  if (event.cancelable) event.preventDefault();
  cardSwipe.dx = dx;
  const card = cardSwipe.card;
  card.style.transform = `translateX(${dx}px)`;
  card.style.opacity = String(Math.max(0.35, 1 - Math.abs(dx) / 320));
  card.dataset.swipeIntent = Math.abs(dx) > SWIPE_THRESHOLD ? (dx > 0 ? "accept" : "ignore") : "";
}, { passive: false });

app.addEventListener("touchend", () => {
  if (!cardSwipe) return;
  const { card, dx, horizontal } = cardSwipe;
  if (!horizontal || Math.abs(dx) < SWIPE_THRESHOLD) {
    clearCardSwipe({ animate: true });
    return;
  }
  const id = card.dataset.acId;
  clearCardSwipe({ animate: true });
  if (navigator.vibrate) navigator.vibrate(12);
  if (dx > 0) acceptCapture(id);
  else ignoreCapture(id);
}, { passive: true });

app.addEventListener("touchcancel", () => clearCardSwipe({ animate: true }), { passive: true });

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
  // Auto-catat handlers run first: the inbox uses its own data attributes so it
  // never collides with the existing data-action vocabulary.
  const acTheme = target.closest("[data-ac-theme]");
  if (acTheme) {
    setTheme(acTheme.dataset.acTheme);
    if (ui.modalType) render();
    return;
  }
  const acFont = target.closest("[data-ac-font]");
  if (acFont) {
    setFont(acFont.dataset.acFont);
    if (ui.modalType) render();
    return;
  }
  const acApp = target.closest("[data-ac-app]");
  if (acApp) {
    toggleMonitoredApp(acApp.dataset.acApp);
    return;
  }
  if (target.dataset.acAction) {
    handleAutoCaptureAction(target.dataset.acAction, target.dataset.acId);
    return;
  }
  if (target.dataset.quickAmount || target.dataset.quickAll || target.dataset.fee !== undefined) {
    const form = app.querySelector("#transfer-form");
    if (!form) return;
    ui.modalDirty = true;
    if (target.dataset.quickAmount) {
      const amountInput = form.querySelector('[name="amount"]');
      const current = parseCurrencyInput(amountInput.value);
      amountInput.value = new Intl.NumberFormat("id-ID").format(current + Number(target.dataset.quickAmount));
    } else if (target.dataset.quickAll) {
      const fromId = selectValue(form, "fromWalletId");
      const from = state.wallets.find((wallet) => wallet.id === fromId);
      const effectEntries = state.expenses.filter((entry) => entry.id !== ui.editingTransferId && entry.linkedTransferId !== ui.editingTransferId);
      form.querySelector('[name="amount"]').value = new Intl.NumberFormat("id-ID").format(getWalletBalance(from, effectEntries));
    } else {
      form.querySelector('[name="fee"]').value = new Intl.NumberFormat("id-ID").format(Number(target.dataset.fee));
    }
    updateTransferValidation();
    return;
  }
  if (target.dataset.view) {
    setView(target.dataset.view);
  } else if (target.dataset.edit) {
    openExpense(target.dataset.edit);
  } else if (target.dataset.editTransfer) {
    openTransfer(target.dataset.editTransfer);
  } else if (target.dataset.date) {
    state.selectedDate = target.dataset.date;
    saveState();
    render();
  } else if (target.dataset.action === "add-expense") {
    ui.modalType = "transaction-choice";
    render();
  } else if (target.dataset.action === "report-period") {
    ui.reportPeriod = target.dataset.period;
    render();
  } else if (target.dataset.action === "open-expense") {
    ui.modalDraft = { entryType: "expense" };
    openExpense();
  } else if (target.dataset.action === "open-income") {
    ui.modalDraft = { entryType: "income" };
    openExpense();
  } else if (target.dataset.action === "open-transfer") {
    openTransfer();
  } else if (target.dataset.action === "wallet-stack-open") {
    expandWalletStack();
  } else if (target.dataset.action === "wallet-stack-pick") {
    if (ui.showWalletBalances) {
      const changed = ui.homeWalletId !== target.dataset.id;
      if (changed) {
        ui.homeWalletId = target.dataset.id;
        state.homeWalletId = ui.homeWalletId;
        saveState();
      }
      collapseWalletStack(ui.homeWalletId);
      if (changed) {
        const delay = window.matchMedia("(prefers-reduced-motion: reduce)").matches ? 0 : 320;
        window.setTimeout(() => render(), delay);
      }
    }
  } else if (target.dataset.action === "swap-transfer") {
    const form = app.querySelector("#transfer-form");
    if (!form) return;
    ui.modalDirty = true;
    const from = selectValue(form, "fromWalletId");
    const to = selectValue(form, "toWalletId");
    ui.transferDraft = {
      ...transferDraft,
      fromWalletId: to,
      toWalletId: from,
      amount: parseCurrencyInput(form.querySelector('[name="amount"]').value),
      fee: parseCurrencyInput(form.querySelector('[name="fee"]').value),
      date: form.querySelector('[name="date"]').value,
      note: form.querySelector('[name="note"]').value,
    };
    render();
  } else if (target.dataset.action === "toggle-transfer-date") {
    const form = app.querySelector("#transfer-form");
    if (!form) return;
    updateTransferValidation();
    ui.transferDatePickerMonth = form.querySelector('[name="date"]').value;
    ui.transferDatePickerOpen = !ui.transferDatePickerOpen;
    render();
  } else if (target.dataset.action === "transfer-date-prev" || target.dataset.action === "transfer-date-next") {
    const [year, month] = ui.transferDatePickerMonth.split("-").map(Number);
    const next = new Date(year, month - 1 + (target.dataset.action === "transfer-date-next" ? 1 : -1), 1);
    ui.transferDatePickerMonth = `${next.getFullYear()}-${String(next.getMonth() + 1).padStart(2, "0")}`;
    render();
  } else if (target.dataset.action === "choose-transfer-date") {
    const form = app.querySelector("#transfer-form");
    if (!form) return;
    ui.modalDirty = true;
    ui.transferDraft = {
      fromWalletId: selectValue(form, "fromWalletId"),
      toWalletId: selectValue(form, "toWalletId"),
      amount: parseCurrencyInput(form.querySelector('[name="amount"]').value),
      fee: parseCurrencyInput(form.querySelector('[name="fee"]').value),
      date: target.dataset.transferDate,
      note: form.querySelector('[name="note"]').value,
    };
    ui.transferDatePickerOpen = false;
    render();
  } else if (target.dataset.action === "calendar-reminder") {
    createCalendarReminder();
  } else if (target.dataset.action === "settings") {
    openSettings();
  } else if (target.dataset.action === "close-modal") {
    if (event.target === target || target.closest(".icon-button") || target.type === "button") closeModal();
  } else if (target.dataset.action === "delete-expense") {
    askConfirmation({ title: "Hapus transaksi?", message: "Transaksi ini akan dihapus permanen.", action: "delete-expense", payload: { id: target.dataset.id }, danger: true, confirmLabel: "Hapus" });
  } else if (target.dataset.action === "delete-transfer") {
    askConfirmation({ title: "Hapus transfer?", message: "Saldo kedua dompet dikembalikan dan biaya admin terkait akan dihapus.", action: "delete-transfer", payload: { id: target.dataset.id }, danger: true, confirmLabel: "Hapus" });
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
    ui.editingWalletId = null;
    ui.modalType = "wallet-form";
    render();
  } else if (target.dataset.action === "edit-wallet") {
    ui.editingWalletId = target.dataset.id;
    ui.modalType = "wallet-form";
    render();
  } else if (target.dataset.action === "cancel-wallet-form") {
    ui.modalType = "wallets";
    render();
  } else if (target.dataset.action === "manage-categories") {
    ui.editingCategoryType = "expense";
    ui.modalType = "categories";
    render();
  } else if (target.dataset.action === "back-wallets") {
    ui.modalType = "wallets";
    render();
  } else if (target.dataset.action === "add-category") {
    ui.editingCategoryName = null;
    ui.modalType = "category-form";
    render();
  } else if (target.dataset.action === "edit-category") {
    ui.editingCategoryName = target.dataset.name;
    ui.modalType = "category-form";
    render();
  } else if (target.dataset.action === "back-categories") {
    ui.modalType = "categories";
    render();
  } else if (target.dataset.action === "delete-category") {
    const name = target.dataset.name;
    const used = state.expenses.some((entry) => entry.type === ui.editingCategoryType && entry.category === name);
    askConfirmation({
      title: "Hapus kategori?",
      message: used ? "Kategori ini dipakai transaksi. Transaksinya akan dipindahkan ke Lainnya." : `Kategori ${name} akan dihapus.`,
      action: "delete-category",
      payload: { name, type: ui.editingCategoryType },
      danger: true,
      confirmLabel: used ? "Pindahkan dan hapus" : "Hapus",
    });
  } else if (target.dataset.action === "export-pdf") {
    exportReportPdf();
  } else if (target.dataset.action === "open-backup") {
    ui.backupStatus = "";
    ui.modalType = "backup";
    render();
  } else if (target.dataset.action === "backup-download") {
    downloadBackup();
  } else if (target.dataset.action === "request-notifications") {
    requestNotifications();
  } else if (target.dataset.action === "edit-greeting") {
    ui.greetingDraft = { header: state.greeting.header || "", footer: state.greeting.footer || "" };
    ui.modalType = "greeting";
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
    haptic();
    state.notifications.enabled = !state.notifications.enabled;
    saveState();
    rerenderModalInPlace();
  } else if (target.dataset.action === "open-time-picker") {
    openTimePicker(target.dataset.target, target.dataset.key || "");
  } else if (target.dataset.action === "pick-time") {
    pickTime(target.dataset.kind, target.dataset.value);
  } else if (target.dataset.action === "time-preset") {
    if (ui.timePicker) ui.timePicker.time = target.dataset.value;
    rerenderModalInPlace();
    scrollPickerToSelected();
  } else if (target.dataset.action === "confirm-time-picker") {
    applyTimePicker();
  } else if (target.dataset.action === "close-time-picker") {
    ui.timePicker = null;
    rerenderModalInPlace();
  } else if (target.dataset.action === "add-time") {
    const time = ui.addTimeDraft;
    if (!/^\d{2}:\d{2}$/.test(time || "")) {
      showToast("Pilih jam pengingat terlebih dahulu.");
      return;
    }
    state.notifications.times = [...new Set([...state.notifications.times, time])].sort();
    saveState();
    rerenderModalInPlace();
    showToast(`Pengingat ${time} ditambahkan.`);
  } else if (target.dataset.action === "remove-time") {
    const times = state.notifications.times.filter((time) => time !== target.dataset.time);
    if (!times.length) {
      showToast("Sisakan minimal satu jam, atau matikan jadwal pengingat.");
      return;
    }
    state.notifications.times = times;
    saveState();
    rerenderModalInPlace();
  } else if (target.dataset.action === "reset-times") {
    state.notifications.times = [...DEFAULT_NOTIFICATION_TIMES];
    state.notifications.enabled = true;
    ui.addTimeDraft = "12:00";
    saveState();
    rerenderModalInPlace();
    showToast("Jadwal notifikasi kembali ke default.");
  } else if (target.dataset.action === "undo-last") {
    if (ui.undoAction) {
      ui.undoAction();
      ui.undoAction = null;
    }
  } else if (target.dataset.action === "load-more") {
    ui.listLimit += 30;
    render();
  } else if (target.dataset.action === "prev-month" || target.dataset.action === "next-month") {
    shiftCalendarMonth(target.dataset.action === "next-month" ? 1 : -1);
  }
});

function shiftCalendarMonth(delta) {
  // Clamp the day to 1 so month arithmetic can never skip a month (31 Jan + 1 month).
  const next = new Date(ui.calendarDate.getFullYear(), ui.calendarDate.getMonth() + delta, 1);
  ui.calendarDate = next;
  render({ motion: delta > 0 ? "month-next" : "month-prev" });
}

function runConfirmation() {
  const confirmation = ui.confirmationAction;
  if (!confirmation) return;
  haptic();
  ui.confirmationAction = null;
  ui.modalType = "wallets";
  if (confirmation.action === "delete-pending") {
    runAutoCaptureConfirmation("delete-pending");
    return;
  }
  if (confirmation.action === "delete-expense") {
    state.expenses = state.expenses.filter((expense) => expense.id !== confirmation.payload.id);
    ui.modalType = "";
    ui.editingExpenseId = null;
    saveState();
    render();
    showToast("Transaksi dihapus.");
  } else if (confirmation.action === "delete-transfer") {
    const id = confirmation.payload.id;
    state.expenses = state.expenses.filter((entry) => entry.id !== id && entry.linkedTransferId !== id);
    ui.modalType = "";
    ui.editingTransferId = null;
    saveState();
    render();
    showToast("Transfer dan biaya admin dihapus.");
  } else if (confirmation.action === "delete-wallet") {
    const walletIndex = state.wallets.findIndex((wallet) => wallet.id === confirmation.payload.id);
    if (walletIndex < 0) return;
    const [wallet] = state.wallets.splice(walletIndex, 1);
    const destination = state.wallets[0];
    if (destination) {
      destination.amount += wallet.amount;
      destination.dailyAllowance = getWalletDailyAllowance(destination, ui.today) + getWalletDailyAllowance(wallet, ui.today);
      state.expenses = state.expenses.map((entry) => entry.walletId === wallet.id ? { ...entry, walletId: destination.id } : entry);
    } else if (state.expenses.some((entry) => entry.walletId === wallet.id) || wallet.amount > 0) {
      state.wallets.push(wallet);
      ui.modalType = "wallets";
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
    ui.modalType = "categories";
    render();
    showToast(used ? "Transaksi dipindahkan ke Lainnya." : "Kategori dihapus.");
  } else if (confirmation.action === "restore-backup") {
    const restored = confirmation.payload.state;
    const previous = { ...state };
    Object.keys(state).forEach((key) => delete state[key]);
    Object.assign(state, normaliseState(restored));
    if (!saveState()) {
      Object.keys(state).forEach((key) => delete state[key]);
      Object.assign(state, previous);
      ui.homeWalletId = state.homeWalletId || "all";
      ui.reportWalletId = state.reportWalletId || "all";
      ui.sidebarCollapsed = state.sidebarCollapsed === true;
      ui.modalType = "wallets";
      render();
      showToast("Backup tidak dapat disimpan. Periksa ruang perangkat.");
      return;
    }
    ui.homeWalletId = state.homeWalletId || "all";
    ui.reportWalletId = state.reportWalletId || "all";
    ui.sidebarCollapsed = state.sidebarCollapsed === true;
    ui.selectedWalletId = null;
    ui.showWalletBalances = false;
    ui.backupStatus = "";
    ui.modalType = "";
    render();
    showToast("Backup dipulihkan.");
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
    state.wallets = [{ id: crypto.randomUUID(), name: String(data.get("name")).trim() || "Dompet Utama", amount, dailyAllowance, startDate: toDateKey(ui.today) }];
    saveState();
    render();
    if (isNativePlatform()) DailyNotifications.requestPermissions().catch((error) => console.error("Izin notifikasi tidak dapat diminta.", error));
    return;
  }
  if (form.id === "expense-form") {
    const amount = parseCurrencyInput(data.get("amount"));
    const entryType = expenseEntryType(form);
    const walletId = selectValue(form, "walletId");
    const category = selectValue(form, "category");
    const error = form.querySelector(".form-error");
    const previous = ui.editingExpenseId && state.expenses.find((expense) => expense.id === ui.editingExpenseId);
    const wallet = state.wallets.find((item) => item.id === walletId);
    if (!Number.isSafeInteger(amount) || amount <= 0 || !wallet || !state.categories[entryType].includes(category)) {
      error.textContent = "Periksa nominal, dompet, dan kategori transaksi.";
      return;
    }
    if (entryType === "expense") {
      const available = getWalletBalance(wallet, state.expenses.filter((entry) => entry.id !== ui.editingExpenseId));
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
    ui.modalType = "";
    ui.editingExpenseId = null;
    // A capture edited through the inbox is claimed only after the form validates,
    // so a cancelled edit never consumes the pending row.
    const captureId = ui.modalDraft.acId;
    if (captureId) {
      ui.modalDraft = {};
      AutoCapture.acceptTransaction({ id: captureId })
        .then(({ accepted }) => {
          if (!accepted) console.warn("Transaksi menunggu sudah diproses lebih dulu.");
          if (entryType === "expense") {
            AutoCapture.learnMerchantRule({ merchant: expense.note, category })
              .catch((error) => console.error("Aturan merchant tidak tersimpan.", error));
          }
          return loadAutoCapture({ silent: true });
        })
        .catch((error) => console.error("Transaksi menunggu tidak dapat ditandai.", error))
        .finally(() => render());
    }
    saveState();
    render();
    showToast(entryType === "income" ? "Pemasukan tersimpan dan menambah saldo." : "Pengeluaran tersimpan.");
    return;
  }
  if (form.id === "transfer-form") {
    const amount = parseCurrencyInput(data.get("amount"));
    const fee = parseCurrencyInput(data.get("fee"));
    const fromWalletId = selectValue(form, "fromWalletId");
    const toWalletId = selectValue(form, "toWalletId");
    const date = String(data.get("date") || toDateKey(ui.today));
    const note = String(data.get("note") || "").trim();
    const error = transferValidation({ fromWalletId, toWalletId, amount, fee });
    if (error) {
      form.querySelector(".form-error").textContent = error;
      return;
    }
    const previous = ui.editingTransferId ? state.expenses.find((entry) => entry.id === ui.editingTransferId && entry.type === "transfer") : null;
    const effectEntries = state.expenses.filter((entry) => entry.id !== ui.editingTransferId && entry.linkedTransferId !== ui.editingTransferId);
    const balances = getTransferBalances(state.wallets, effectEntries, { fromWalletId, toWalletId, amount, fee });
    if (!balances.sufficient) {
      form.querySelector(".form-error").textContent = "Saldo asal atau tujuan tidak boleh minus setelah transfer.";
      return;
    }
    const recordedAt = new Date();
    const time = previous?.time || recordedAt.toTimeString().slice(0, 5);
    const transfer = {
      id: previous?.id || crypto.randomUUID(),
      type: "transfer",
      fromWalletId,
      toWalletId,
      amount,
      fee,
      date,
      time,
      note,
      timestamp: previous?.timestamp || `${date}T${time}:00`,
      createdAt: previous?.createdAt || recordedAt.toISOString(),
    };
    const entries = replaceTransferEntries(state.expenses, transfer, () => ({
      id: crypto.randomUUID(),
      type: "expense",
      walletId: fromWalletId,
      amount: fee,
      category: "Biaya Admin",
      note: "Biaya admin transfer",
      date,
      time,
      timestamp: `${date}T${time}:00`,
      linkedTransferId: transfer.id,
    }));
    if (fee > 0 && !state.categories.expense.includes("Biaya Admin")) state.categories.expense.push("Biaya Admin");
    state.expenses = entries;
    saveState();
    ui.modalType = "";
    ui.editingTransferId = null;
    ui.transferDraft = null;
    ui.transferDatePickerOpen = false;
    render();
    if (navigator.vibrate) navigator.vibrate(20);
    const undoId = transfer.id;
    ui.undoAction = () => {
      state.expenses = state.expenses.filter((entry) => entry.id !== undoId && entry.linkedTransferId !== undoId);
      saveState();
      render();
      showToast("Transfer dibatalkan.");
    };
    showToast("Transfer tersimpan", { undo: true });
    return;
  }
  if (form.id === "ac-parser-form") {
    const packageName = String(data.get("packageName") || "");
    const title = String(data.get("title") || "");
    const text = String(data.get("text") || "");
    AutoCapture.runParserTest({ packageName, title, text })
      .then((result) => {
        autoCapture.parserResult = result;
        ui.modalType = "parser-test";
        render();
      })
      .catch((error) => {
        console.error("Uji parser gagal.", error);
        autoCapture.parserResult = { error: "Uji parser tidak tersedia pada build ini." };
        render();
      });
    return;
  }
  if (form.id === "wallet-form") {
    const amount = parseCurrencyInput(data.get("amount"));
    const dailyAllowance = parseCurrencyInput(data.get("dailyAllowance"));
    if (!Number.isSafeInteger(amount) || amount <= 0 || !Number.isSafeInteger(dailyAllowance) || dailyAllowance < 0) {
      form.querySelector(".form-error").textContent = "Masukkan saldo dan jatah harian yang valid.";
      return;
    }
    const old = state.wallets.find((wallet) => wallet.id === ui.editingWalletId);
    const wallet = {
      id: old?.id || crypto.randomUUID(),
      name: String(data.get("name")).trim() || "Dompet Utama",
      amount,
      dailyAllowance,
      startDate: old?.startDate || toDateKey(ui.today),
    };
    state.wallets = old ? state.wallets.map((item) => item.id === old.id ? wallet : item) : [...state.wallets, wallet];
    saveState();
    ui.modalType = "wallets";
    render();
    showToast(old ? "Dompet diperbarui." : "Dompet ditambahkan.");
    return;
  }
  if (form.id === "category-form") {
    const name = String(data.get("name")).trim();
    const categories = state.categories[ui.editingCategoryType];
    if (!name || categories.some((category) => category.toLocaleLowerCase("id-ID") === name.toLocaleLowerCase("id-ID") && category !== ui.editingCategoryName)) {
      form.querySelector(".form-error").textContent = "Nama kategori wajib diisi dan tidak boleh sama.";
      return;
    }
    if (ui.editingCategoryName) {
      state.categories[ui.editingCategoryType] = categories.map((category) => category === ui.editingCategoryName ? name : category);
      state.expenses = state.expenses.map((entry) => entry.type === ui.editingCategoryType && entry.category === ui.editingCategoryName ? { ...entry, category: name } : entry);
    } else {
      state.categories[ui.editingCategoryType].push(name);
    }
    if (ui.editingCategoryType === "expense") {
      state.categories.specialExpense = state.categories.specialExpense.filter((category) => category !== ui.editingCategoryName && category !== name);
      if (data.get("special") === "on") state.categories.specialExpense.push(name);
    }
    saveState();
    ui.modalType = "categories";
    render();
    showToast(ui.editingCategoryName ? "Kategori diperbarui." : "Kategori ditambahkan.");
    return;
  }
  if (form.id === "greeting-form") {
    const header = String(data.get("header") || "").trim();
    const footer = String(data.get("footer") || "").trim();
    state.greeting = { header: header === DEFAULT_GREETING.header ? "" : header, footer: footer === DEFAULT_GREETING.footer ? "" : footer };
    saveState();
    ui.modalType = "";
    render();
    showToast("Teks sambutan disimpan.");
  }
});

// ---------------------------------------------------------------------------
// Input & change
// ---------------------------------------------------------------------------

app.addEventListener("input", (event) => {
  if (event.target.closest(".modal-card form")) ui.modalDirty = true;
  if (event.target.matches("[data-currency-input]")) {
    const digits = String(event.target.value).replace(/\D/g, "");
    event.target.value = digits ? new Intl.NumberFormat("id-ID").format(Number(digits)) : "";
  }
  if (event.target.closest("#expense-form") && event.target.name === "amount") updateExpenseValidation();
  if (event.target.closest("#transfer-form") && ["amount", "fee", "note", "date"].includes(event.target.name)) updateTransferValidation();
});

app.addEventListener("change", (event) => {
  if (event.target.name === "reportFrom") ui.reportFrom = event.target.value;
  if (event.target.name === "reportTo") ui.reportTo = event.target.value;
  if (event.target.id === "backup-file") restoreBackupFile(event.target);
});

setAfterSave(syncNotifications);
render();
refreshPermission();
syncNotifications();
if (autoCaptureAvailable()) {
  loadAutoCapture({ silent: true }).then(() => render());
  // Debug tooling only exists in debug builds; the release bridge rejects it.
  ui.autoCaptureDebugEnabled = Boolean(globalThis.__AUTO_CAPTURE_DEBUG__);
}



