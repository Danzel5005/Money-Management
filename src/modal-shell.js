import { renderAutoCaptureSettings, renderParserTest } from "./auto-capture-view.js";
import { backupSummary } from "./backup.js";
import { renderBackupModal } from "./backup-view.js";
import {
  renderCategoriesModal, renderCategoryForm, renderConfirmation, renderGreetingModal,
  renderTransactionChoiceModal, renderTransactionModal, renderTransferModal, renderWalletForm, renderWalletsModal,
} from "./modals.js";
import { autoCaptureAvailable } from "./auto-capture-flow.js";
import { settingsPermission } from "./notifications.js";
import { DEFAULT_GREETING, autoCapture, currentBudget, state, ui } from "./store.js";
import { toDateKey } from "./budget.js";
import { render } from "./repaint.js";
import { refreshPermission } from "./notifications.js";
import { loadAutoCapture } from "./auto-capture-flow.js";

/**
 * Which sheet is open, and the markup for it.
 *
 * Every modal takes the same context object, so a modal never reaches into the
 * store itself — it is handed exactly what it may show.
 */

export function renderModal(budget) {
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

/**
 * Render ulang HANYA isi modal yang sedang terbuka (time picker, tambah/hapus jam, dll).
 * Backdrop, halaman di belakang, dan elemen gulir modal tidak dibuat ulang, jadi posisi
 * gulir tetap dan tidak ada kedipan "restart".
 */
export function rerenderModalInPlace() {
  const card = document.querySelector("#app .modal-card");
  if (!ui.modalType || !card) return render();
  const holder = document.createElement("template");
  holder.innerHTML = renderModal(currentBudget());
  const next = holder.content.querySelector(".modal-card");
  if (!next) return render();
  const scroll = card.scrollTop;
  card.innerHTML = next.innerHTML;
  card.scrollTop = scroll;
}

/** Closes the sheet, asking first when the open form has unsaved input. */
export function closeModal() {
  if (ui.modalDirty && !window.confirm("Perubahan belum disimpan. Buang perubahan ini?")) return;
  ui.modalDirty = false;
  const backdrop = document.querySelector("#app .modal-backdrop");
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

export function openSettings() {
  ui.modalType = "wallets";
  render();
  refreshPermission();
  loadAutoCapture({ silent: true });
}

export function openExpense(id = null) {
  const current = new Date();
  if (toDateKey(current) !== toDateKey(ui.today)) {
    ui.calendarDate = new Date(current.getFullYear(), current.getMonth(), 1);
  }
  ui.today = current;
  ui.editingExpenseId = id;
  ui.modalType = "transaction";
  render();
}

export function openTransfer(id = null) {
  ui.editingExpenseId = null;
  ui.editingTransferId = id;
  ui.transferDraft = null;
  const transfer = id && state.expenses.find((entry) => entry.id === id && entry.type === "transfer");
  ui.transferDatePickerMonth = transfer?.date || toDateKey(ui.today);
  ui.transferDatePickerOpen = false;
  ui.modalType = "transfer";
  render();
}
