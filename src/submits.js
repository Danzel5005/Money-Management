import { DailyNotifications, isNativePlatform } from "./native.js";
import { AutoCapture } from "./native.js";
import { app, showToast } from "./dom.js";
import { render } from "./repaint.js";
import { selectValue } from "./select-field.js";
import { expenseEntryType } from "./forms.js";
import { loadAutoCapture } from "./auto-capture-flow.js";
import { DEFAULT_GREETING, autoCapture, saveState, state, ui } from "./store.js";
import { getTransferBalances, getWalletBalance, replaceTransferEntries, toDateKey, transferValidation } from "./budget.js";
import { parseCurrencyInput, rupiah } from "./ui.js";

/**
 * Every form submit, and what it writes.
 *
 * Each branch validates before touching state: a transaction is only added once
 * its amount, wallet and category are all valid, and the wallet balance rule is
 * re-checked here even though the button already reflects it — the button state
 * is a hint, this is the guard.
 */
export function bindSubmits() {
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
}
