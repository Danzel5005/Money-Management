import { app } from "./dom.js";
import { render } from "./repaint.js";
import { saveState, state, ui } from "./store.js";
import { refreshExpenseForm, updateTransferSelect } from "./forms.js";

/**
 * The custom select used everywhere instead of a native <select>.
 *
 * The menu is positioned fixed so a dialog's own scrolling can never clip it,
 * and it flips above the trigger when there is not enough room below.
 */

export function closeSelects() {
  app.querySelectorAll(".select-field.is-open").forEach((field) => {
    field.classList.remove("is-open");
    field.querySelector(".select-trigger")?.setAttribute("aria-expanded", "false");
  });
}

export function selectValue(scope, name) {
  return scope.querySelector(`[data-select="${name}"]`)?.dataset.value || "";
}

// Menu select diposisikan fixed agar tidak terpotong oleh dialog/scroll container.
export function positionFloatingMenu(field) {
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

/** Keeps an open menu attached to its trigger while the page scrolls or resizes. */
export function repositionOpenSelect() {
  const field = app.querySelector(".select-field.is-open");
  if (field) positionFloatingMenu(field);
}

export function applySelectChoice(field, value, label) {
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

export function handleSelectChoice(name, value, field) {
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

window.addEventListener("scroll", repositionOpenSelect, true);
window.addEventListener("resize", repositionOpenSelect);
