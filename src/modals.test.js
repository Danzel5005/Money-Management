import test from "node:test";
import assert from "node:assert/strict";
import { renderTransactionModal, renderTransferModal, renderWalletsModal } from "./modals.js";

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
    assert.ok(html.includes(`<input type="hidden" name="entryType" value="${entryType}">`));
    assert.ok(html.includes(`data-value="${state.categories[entryType][0]}"`), "kategori sesuai jenis transaksi");
    assert.ok(html.includes("Saldo tersedia"));
    assert.ok(html.includes('inputmode="numeric" enterkeyhint="done" autocomplete="off" autofocus'));
    assert.ok(html.includes('data-select="category"'));
    assert.ok(html.includes('class="chip choice-option'));
    assert.ok(html.indexOf('name="amount"') < html.indexOf("Kategori"), "nominal harus menjadi kontrol pertama");
  }
});

test("jenis transaksi tidak lagi berupa fieldset; dipilih dari layar pilihan", () => {
  const html = renderTransactionModal({ state, editingExpenseId: null, draft: { entryType: "income" } });
  assert.ok(!html.includes("transaction-type-field"), "fieldset jenis transaksi sudah dihapus");
  assert.ok(!html.includes("segmented-control"), "kontrol segmented tidak dipakai lagi di form");
  assert.ok(!html.includes("Jenis transaksi"), "label jenis transaksi tidak ada lagi");
  assert.ok(html.includes('<input type="hidden" name="entryType" value="income">'), "jenis transaksi dibawa sebagai nilai tersembunyi");
  assert.ok(html.includes("Kategori"), "kategori tetap mengikuti jenis transaksi");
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
  assert.ok(html.includes("Saldo sebelum → sesudah transfer"));
  assert.ok(html.includes('data-transfer-fee'));
});

test("transfer dengan saldo tidak cukup memberi pesan spesifik dan menonaktifkan simpan", () => {
  const html = renderTransferModal({
    state,
    editingTransferId: null,
    transferDraft: { fromWalletId: "bank", toWalletId: "ewallet", amount: 2_000_000, fee: 10_000 },
    transferDatePickerOpen: false,
    transferDatePickerMonth: "2026-12",
  });

  assert.ok(html.includes("Saldo Bank tidak cukup untuk nominal dan biaya admin."));
  assert.match(html, /<button class="primary-button" type="submit" disabled>/);
});

test("label izin Notifikasi dan Auto-catat memakai status gabungan yang sama", () => {
  const html = renderWalletsModal({
    state: { wallets: [], notifications: { enabled: true, times: [] } },
    budget: { wallets: [] },
    permission: { notificationsAllowed: true },
    sharedPermission: { notificationsAllowed: false },
    autoCapturePermission: { granted: false },
    autoCaptureAvailable: true,
    theme: "system",
    font: "md",
    addTimeDraft: "12:00",
  });
  const labels = [...html.matchAll(/<b data-(?:ac-)?permission-label class="[^"]+">([^<]+)<\/b>/g)].map((match) => match[1]);
  assert.deepEqual(labels, ["Belum diizinkan", "Belum diizinkan"]);
  assert.match(html, /<button class="settings-action-button" type="button" data-action="request-notifications" hidden>/);
});
