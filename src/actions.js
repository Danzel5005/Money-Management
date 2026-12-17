import { app, showToast } from "./dom.js";
import { render } from "./repaint.js";
import { closeModal, openExpense, openSettings, openTransfer, rerenderModalInPlace } from "./modal-shell.js";
import { askConfirmation, setView, shiftCalendarMonth } from "./navigation.js";
import { DEFAULT_NOTIFICATION_TIMES, autoCapture, saveState, state, ui } from "./store.js";
import { closeSelects, handleSelectChoice, positionFloatingMenu, selectValue } from "./select-field.js";
import { updateTransferValidation } from "./forms.js";
import { getWalletBalance, getWalletDailyAllowance } from "./budget.js";
import { parseCurrencyInput, rupiah } from "./ui.js";
import { collapseWalletStack, expandWalletStack } from "./wallet-stack.js";
import { setFont, setTheme } from "./appearance.js";
import { openTimePicker, pickTime, applyTimePicker, scrollPickerToSelected } from "./time-picker.js";
import { haptic } from "./interaction.js";
import { runConfirmation } from "./confirmations.js";
import { handleAutoCaptureAction, toggleMonitoredApp } from "./auto-capture-flow.js";
import { requestNotifications } from "./notifications.js";
import { createCalendarReminder } from "./calendar-reminder.js";
import { exportReportPdf } from "./report-pdf.js";
import { downloadBackup } from "./backup-flow.js";

/**
 * Every tap in the app.
 *
 * The markup only ever declares intent (`data-action`, `data-view`, `data-edit`);
 * this listener is the one place that intent becomes behaviour, which is why no
 * view has to know how anything works.
 *
 * Called once from the composition root, so this module owns no global state
 * beyond the app element it is bound to.
 */
export function bindClicks() {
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
}
