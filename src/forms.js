import { getTransferBalances, getWalletBalance, transferValidation } from "./budget.js";
import { app } from "./dom.js";
import { render } from "./repaint.js";
import { state, ui } from "./store.js";
import { escapeHTML, parseCurrencyInput, rupiah } from "./ui.js";
import { selectValue } from "./select-field.js";

/**
 * Live validation for the two money forms.
 *
 * Both forms refuse to submit rather than warn after the fact: an expense can
 * never take a wallet below zero, and a transfer can never leave either side
 * negative. The rule lives here so the button state and the submit guard cannot
 * drift apart.
 */

export function expenseEntryType(form) {
  return form.querySelector('input[name="entryType"]')?.value === "income" ? "income" : "expense";
}

export function expenseFormState() {
  const form = app.querySelector("#expense-form");
  if (!form) return null;
  const walletId = selectValue(form, "walletId");
  const entryType = expenseEntryType(form);
  const amount = parseCurrencyInput(form.querySelector('[name="amount"]').value);
  const wallet = state.wallets.find((item) => item.id === walletId) || state.wallets[0];
  const available = getWalletBalance(wallet, state.expenses.filter((entry) => entry.id !== ui.editingExpenseId));
  return { form, wallet, entryType, amount, available };
}

export function updateExpenseValidation() {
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

export function refreshExpenseForm() {
  updateExpenseValidation();
}

function readTransferDraft(form) {
  return {
    fromWalletId: selectValue(form, "fromWalletId"),
    toWalletId: selectValue(form, "toWalletId"),
    amount: parseCurrencyInput(form.querySelector('[name="amount"]').value),
    fee: parseCurrencyInput(form.querySelector('[name="fee"]')?.value || "0"),
    date: form.querySelector('[name="date"]').value,
    note: form.querySelector('[name="note"]').value,
  };
}

export function updateTransferSelect(name, value) {
  const form = app.querySelector("#transfer-form");
  if (!form) return;
  const draft = readTransferDraft(form);
  ui.transferDraft = {
    ...draft,
    fromWalletId: name === "fromWalletId" ? value : draft.fromWalletId,
    toWalletId: name === "toWalletId" ? value : draft.toWalletId,
  };
  render();
}

export function updateTransferValidation() {
  const form = app.querySelector("#transfer-form");
  if (!form) return;
  ui.transferDraft = readTransferDraft(form);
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
    const to = state.wallets.find((wallet) => wallet.id === ui.transferDraft.toWalletId);
    preview.innerHTML = `${escapeHTML(from?.name || "Dompet asal")}: ${rupiah(balances.fromBalance)} → ${rupiah(balances.fromAfter)}<br>${escapeHTML(to?.name || "Dompet tujuan")}: ${rupiah(balances.toBalance)} → ${rupiah(balances.toAfter)}`;
  }
  const feeSummary = form.querySelector("[data-transfer-fee]");
  if (feeSummary) feeSummary.textContent = rupiah(ui.transferDraft.fee);
}
