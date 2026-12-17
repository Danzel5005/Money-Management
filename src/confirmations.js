import { showToast } from "./dom.js";
import { runAutoCaptureConfirmation } from "./auto-capture-flow.js";
import { getWalletDailyAllowance } from "./budget.js";
import { haptic } from "./interaction.js";
import { render } from "./repaint.js";
import { normaliseState, saveState, state, ui } from "./store.js";

/**
 * What the confirmation sheet does once you tap its primary button.
 *
 * Split out from the click handler because each of these is destructive and
 * deserves to be read on its own: which records move, what is kept, and what is
 * rolled back if saving fails.
 */

export function runConfirmation() {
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
