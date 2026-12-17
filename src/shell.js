import { app } from "./dom.js";
import { dateLabel, escapeHTML, icon, rupiah } from "./ui.js";
import { renderAutoCaptureView } from "./auto-capture-flow.js";
import { renderModal } from "./modal-shell.js";
import { renderSetup } from "./setup.js";
import { captureFocus, restoreFocus } from "./focus.js";
import { autoCapture, currentBudget, greetingText, state, ui, VIEWS } from "./store.js";
import { scopeWalletBudget } from "./budget.js";
import { renderCalendar, renderHome, renderReports } from "./views.js";

/**
 * The whole page: sidebar, top bar, current view, navigation, FAB and any open
 * sheet.
 *
 * The page is rebuilt as one string on every change, so this function also puts
 * back the scroll position and the caret â€” see the notes inline.
 */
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

export function render({ motion = "" } = {}) {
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
