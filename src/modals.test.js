import test from "node:test";
import assert from "node:assert/strict";
import { renderTransactionModal, renderTransferModal } from "./modals.js";

const state = {
  categories: { expense: ["Makanan"], income: ["Gaji"] },
  wallets: [
    { id: "bank", name: "Bank", amount: 1_000_000 },
    { id: "ewallet", name: "E-Wallet", amount: 100_000 },
  ],
  expenses: [
    { id: "transfer", type: "transfer", fromWalletId: "bank", toWalletId: "ewallet", amount: 200_000, fee: 1_000, date: "2026-12-01", note: "Isi saldo" },
    { id: "fee", type: "expense", walletId: "bank", amount: 1_000, linkedTransferId: "transfer" },
  ],
};

test("transaction modal renders for income and expense entries", () => {
  for (const entryType of ["income", "expense"]) {
    const html = renderTransactionModal({
      state,
      editingExpenseId: null,
      draft: { entryType },
    });

    assert.ok(html.includes('id="expense-form"'));
    assert.ok(html.includes(`data-value="${entryType}"`));
    assert.ok(html.includes("Saldo tersedia"));
  }
});

test("editing transfer honors swapped wallets and renders themed date picker", () => {
  const html = renderTransferModal({
    state,
    editingTransferId: "transfer",
    transferDraft: {
      fromWalletId: "ewallet",
      toWalletId: "bank",
      date: "2026-11-15",
      note: "Catatan baru",
    },
    transferDatePickerOpen: true,
    transferDatePickerMonth: "2026-11",
  });

  assert.ok(html.includes('data-select="fromWalletId" data-value="ewallet"'));
  assert.ok(html.includes('data-select="toWalletId" data-value="bank"'));
  assert.ok(html.includes('name="date" value="2026-11-15"'));
  assert.ok(html.includes('data-action="choose-transfer-date"'));
  assert.ok(!html.includes('type="date"'));
  assert.ok(html.includes('value="Catatan baru"'));
});
