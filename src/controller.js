import "./fonts.css";
import "./style.css";
import { CapacitorApp, isNativePlatform } from "./native.js";
import { AutoCapture, DailyNotifications, FinanceExport } from "./native.js";
import { app, showToast } from "./dom.js";
import { dateLabel, formatCurrencyInput, escapeHTML, icon, parseCurrencyInput, permissionStatus, rupiah, sidebarSwipeTarget, walletStack } from "./ui.js";
import { renderAutoCaptureSettings, renderParserTest } from "./auto-capture-view.js";
import { backupSummary } from "./backup.js";
import { renderBackupModal } from "./backup-view.js";
import { renderCalendar, renderHome, renderReports } from "./views.js";
import {
  renderCategoriesModal, renderCategoryForm, renderConfirmation, renderGreetingModal,
  renderTransactionChoiceModal, renderTransactionModal, renderTransferModal, renderWalletForm, renderWalletsModal,
} from "./modals.js";
import { DEFAULT_GREETING, DEFAULT_NOTIFICATION_TIMES, VIEWS, acceptingCaptures, autoCapture, currentBudget, greetingText, normaliseState, saveState, setAfterSave, state, ui } from "./store.js";
import { getTransferBalances, getWalletBalance, getWalletDailyAllowance, replaceTransferEntries, scopeWalletBudget, toDateKey, transferValidation } from "./budget.js";
import { initAppearance, setFont, setTheme, applyFont, applyTheme } from "./appearance.js";
import { setRenderers } from "./repaint.js";
import { renderSetup } from "./setup.js";
import { closeModal, openExpense, openSettings, openTransfer, renderModal, rerenderModalInPlace } from "./modal-shell.js";
import { askConfirmation, isPortraitMobile, setView, shiftCalendarMonth } from "./navigation.js";
import { bindClicks } from "./actions.js";
import { runConfirmation } from "./confirmations.js";
import { haptic } from "./interaction.js";
import { closeSelects, handleSelectChoice, positionFloatingMenu, selectValue } from "./select-field.js";
import { expenseEntryType, expenseFormState, refreshExpenseForm, updateExpenseValidation, updateTransferSelect, updateTransferValidation } from "./forms.js";
import { collapseWalletStack, expandWalletStack } from "./wallet-stack.js";
import { captureFocus, restoreFocus } from "./focus.js";
import {
  acceptCapture, acceptAllCaptures, autoCaptureAvailable, handleAutoCaptureAction, ignoreCapture,
  loadAutoCapture, openAutoCaptureSettings, openCaptureEditor, refreshAutoCaptureUi,
  renderAutoCaptureView, runAutoCaptureConfirmation, toggleMonitoredApp, undoCaptureAction,
} from "./auto-capture-flow.js";
import { openTimePicker, pickTime, applyTimePicker } from "./time-picker.js";
import { refreshPermission, requestNotifications, settingsPermission, syncNotifications } from "./notifications.js";
import { createCalendarReminder } from "./calendar-reminder.js";
import { exportReportPdf } from "./report-pdf.js";
import { downloadBackup, restoreBackupFile } from "./backup-flow.js";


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
setRenderers({ render, rerenderModalInPlace });
bindClicks();
render();
refreshPermission();
syncNotifications();
if (autoCaptureAvailable()) {
  loadAutoCapture({ silent: true }).then(() => render());
  // Debug tooling only exists in debug builds; the release bridge rejects it.
  ui.autoCaptureDebugEnabled = Boolean(globalThis.__AUTO_CAPTURE_DEBUG__);
}



