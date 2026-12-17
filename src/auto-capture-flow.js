// Auto-catat dari notifikasi.
//
// The native side only ever proposes a transaction; nothing is recorded until
// the user accepts it. Every accept re-uses the normal validated record path, so
// the inbox cannot create a transaction the manual form would reject.

import { AutoCapture, isNativePlatform } from "./native.js";
import { toExpenseEntry } from "./auto-capture.js";
import { renderInbox, renderOnboarding } from "./auto-capture-view.js";
import { getWalletBalance } from "./budget.js";
import { showToast } from "./dom.js";
import { haptic } from "./interaction.js";
import { askConfirmation, setView } from "./navigation.js";
import { render } from "./repaint.js";
import { acceptingCaptures, autoCapture, saveState, state, ui } from "./store.js";
import { escapeHTML, icon, rupiah } from "./ui.js";
import { refreshPermissionLabels } from "./notifications.js";

export function autoCaptureAvailable() {
  return isNativePlatform();
}

export async function loadAutoCapture({ silent = false } = {}) {
  if (!autoCaptureAvailable()) return;
  if (!silent) autoCapture.loading = true;
  try {
    const [permission, appsResult, pending] = await Promise.all([
      AutoCapture.getPermissionStatus(),
      AutoCapture.getMonitoredApps(),
      AutoCapture.getPendingTransactions(),
    ]);
    autoCapture.permission = permission;
    autoCapture.apps = appsResult.apps || [];
    autoCapture.transactions = pending.transactions || [];
    autoCapture.pendingCount = pending.count || 0;
    autoCapture.error = "";
    autoCapture.loaded = true;
  } catch (error) {
    console.error("Data auto-catat tidak dapat dibaca.", error);
    autoCapture.error = "Data auto-catat tidak dapat dibaca dari perangkat ini.";
  } finally {
    autoCapture.loading = false;
    refreshPermissionLabels();
    refreshAutoCaptureUi();
  }
}

/** Repaints only the pieces that changed, so the inbox item scroll position survives. */
export function refreshAutoCaptureUi() {
  document.querySelectorAll('[data-view="inbox"]').forEach((button) => {
    const existing = button.querySelector(".nav-badge");
    const count = autoCapture.pendingCount;
    if (!count) { if (existing) existing.remove(); return; }
    const label = count > 99 ? "99+" : String(count);
    if (existing) { existing.textContent = label; return; }
    const span = document.createElement("span");
    span.className = "nav-badge";
    span.setAttribute("aria-label", `${count} transaksi menunggu`);
    span.textContent = label;
    button.appendChild(span);
  });
  if (ui.activeView === "inbox") {
    const container = document.querySelector("#app .page-content");
    if (container) container.innerHTML = `<div class="pager">${renderAutoCaptureView()}</div>`;
  }
}

export function renderAutoCaptureView() {
  const granted = Boolean(autoCapture.permission?.granted);
  const apps = autoCapture.apps.filter((app) => app.enabled);
  if (!autoCaptureAvailable()) {
    // Auto-catat needs the native notification listener; say so instead of spinning.
    return `<div class="ac-inbox"><div class="card ac-empty">
      <div class="ac-empty-art">${icon("bell", 30)}</div>
      <h2>Hanya di aplikasi Android</h2>
      <p class="muted">Auto-catat membaca notifikasi bank dan e-wallet langsung di perangkat. Buka Dompet Jatah versi Android untuk memakainya.</p>
      <button class="primary-button" type="button" data-action="add-expense">Catat transaksi manual</button>
    </div></div>`;
  }
  if (!autoCapture.loaded && !autoCapture.error) return `<div class="ac-inbox">${renderInbox({ loading: true, transactions: [], permission: autoCapture.permission })}</div>`;
  if (autoCapture.error) {
    return `<div class="ac-inbox"><div class="card ac-empty"><h2>Kotak konfirmasi tidak tersedia</h2><p class="muted" role="alert">${escapeHTML(autoCapture.error)}</p><button class="primary-button" type="button" data-action="retry-autocapture">Coba lagi</button></div></div>`;
  }
  // Permission and app selection are part of onboarding, not a separate page.
  if (!granted || !apps.length) return renderOnboarding(autoCapture.permission, autoCapture.apps);
  return renderInbox({
    loading: autoCapture.loading,
    transactions: autoCapture.transactions,
    permission: autoCapture.permission,
    categories: state.categories,
  });
}

export async function toggleMonitoredApp(packageName) {
  const app_ = autoCapture.apps.find((item) => item.packageName === packageName);
  if (!app_) return;
  try {
    await AutoCapture.setMonitoredApp({ packageName, enabled: !app_.enabled });
    app_.enabled = !app_.enabled;
    haptic();
    if (ui.modalType) render();
    else refreshAutoCaptureUi();
    // Turning the first app on should reveal the inbox immediately.
    if (app_.enabled && !autoCapture.transactions.length) loadAutoCapture({ silent: true });
  } catch (error) {
    console.error("Pilihan aplikasi tidak dapat disimpan.", error);
    showToast("Pilihan aplikasi gagal disimpan.");
  }
}

export function handleAutoCaptureAction(action, id) {
  if (action === "accept") return acceptCapture(id);
  if (action === "ignore") return ignoreCapture(id);
  if (action === "edit") return openCaptureEditor(id);
  if (action === "undo") return undoCaptureAction();
  if (action === "accept-all") return acceptAllCaptures();
  if (action === "open-permission") {
    AutoCapture.openNotificationAccessSettings()
      .catch((error) => {
        console.error("Pengaturan akses notifikasi tidak dapat dibuka.", error);
        showToast("Buka Pengaturan > Aplikasi > Akses khusus > Akses notifikasi.");
      });
    return;
  }
  if (action === "open-settings") return openAutoCaptureSettings();
  if (action === "open-autocapture-settings") return openAutoCaptureSettings();
  if (action === "open-inbox") { ui.modalType = ""; setView("inbox"); return; }
  if (action === "open-battery") {
    AutoCapture.openBatterySettings()
      .catch(() => {
        showToast("Buka Pengaturan > Baterai > Optimasi baterai, lalu izinkan Dompet Jatah.");
      });
    return;
  }
  if (action === "toggle-raw") {
    const enabled = !autoCapture.permission?.rawLoggingEnabled;
    AutoCapture.setRawLogging({ enabled })
      .then(() => loadAutoCapture({ silent: true }))
      .then(() => { if (ui.modalType) render(); })
      .catch((error) => console.error("Preferensi teks mentah gagal disimpan.", error));
    return;
  }
  if (action === "delete-pending") {
    askConfirmation({
      title: "Hapus semua transaksi menunggu?",
      message: "Transaksi yang belum dikonfirmasi akan dihapus. Transaksi yang sudah tercatat tidak terpengaruh.",
      action: "delete-pending",
      danger: true,
      confirmLabel: "Hapus semua",
    });
    return;
  }
  if (action === "open-parser-test") { ui.modalType = "parser-test"; render(); return; }
}

export async function runAutoCaptureConfirmation(action) {
  if (action === "delete-pending") {
    try {
      const { deleted } = await AutoCapture.deleteAllPendingTransactions();
      ui.undoAction = null;
      await loadAutoCapture({ silent: true });
      ui.modalType = "";
      render();
      showToast(`${deleted} transaksi menunggu dihapus.`);
    } catch (error) {
      console.error("Transaksi menunggu tidak dapat dihapus.", error);
      showToast("Gagal menghapus transaksi menunggu.");
    }
  }
}

export function openAutoCaptureSettings() {
  ui.modalType = "auto-capture-settings";
  render();
  loadAutoCapture({ silent: true });
}

/**
 * Accepts one capture.
 *
 * The native side claims the row exactly once, then the final transaction is
 * created through the existing validated path and persisted with saveState().
 * If that fails the claim is reverted so the capture is never lost.
 */
export async function acceptCapture(id) {
  // Tap ganda / geser + tap pada baris yang sama tidak boleh berjalan bersamaan.
  if (acceptingCaptures.has(id)) return;
  acceptingCaptures.add(id);
  let saved = false;
  const revert = () => AutoCapture.revertAccept({ id }).catch((error) => console.error("Konfirmasi tidak dapat dikembalikan.", error));
  try {
    const { accepted, transaction } = await AutoCapture.acceptTransaction({ id });
    if (!accepted || !transaction) {
      showToast("Transaksi ini sudah diproses.");
      loadAutoCapture({ silent: true });
      return;
    }
    const walletId = state.wallets[0]?.id;
    if (!walletId) {
      await revert();
      showToast("Buat dompet terlebih dahulu.");
      return;
    }
    const category = resolveAutoCategory(transaction);
    if (!category) {
      await revert();
      showToast("Kategori transaksi tidak tersedia.");
      return;
    }
    const entry = { ...toExpenseEntry(transaction, { walletId, category, now: new Date() }), id: crypto.randomUUID() };

    if (entry.type === "expense") {
      const wallet = state.wallets.find((item) => item.id === walletId);
      const available = getWalletBalance(wallet, state.expenses);
      if (entry.amount > available) {
        await revert();
        showToast("Nominal melebihi saldo " + rupiah(available) + " di " + wallet.name + ". Ubah dulu nominalnya.");
        return;
      }
    }

    const previousExpenses = state.expenses;
    state.expenses = [...state.expenses, entry];
    if (!saveState()) {
      // Gagal menyimpan: batalkan di memori dan kembalikan ke kotak masuk, jangan hilang.
      state.expenses = previousExpenses;
      await revert();
      return;
    }
    saved = true;
    ui.undoAction = { type: "accept", pendingId: id, expenseId: entry.id };

    // Berurutan (bukan bersamaan dengan loadAutoCapture) agar akses database native tidak berebut.
    if (entry.type === "expense") {
      try {
        await AutoCapture.learnMerchantRule({ merchant: entry.note, category });
      } catch (error) {
        console.error("Aturan merchant tidak tersimpan.", error);
      }
    }
    await loadAutoCapture({ silent: true });
    // The toast markup lives inside the re-rendered tree, so render first and
    // show the undo toast afterwards. Showing it first would be wiped by render().
    if (!ui.modalType) render();
    showUndoToast(entry.type === "income" ? "Pemasukan tersimpan." : "Pengeluaran tersimpan.");
  } catch (error) {
    console.error("Transaksi tidak dapat dikonfirmasi.", error);
    if (saved) {
      // Sudah tercatat. Jangan dikembalikan ke kotak masuk (akan terhitung dua kali).
      try {
        await loadAutoCapture({ silent: true });
      } catch (reloadError) {
        console.error("Kotak konfirmasi tidak dapat diperbarui.", reloadError);
      }
      showToast("Transaksi tersimpan.");
    } else {
      await revert();
      showToast("Transaksi gagal disimpan.");
    }
  } finally {
    acceptingCaptures.delete(id);
  }
}

/** Category for a capture: merchant rule, else parser suggestion, else first valid. */
export function resolveAutoCategory(transaction) {
  const list = state.categories[transaction.type] || [];
  if (!list.length) return null;
  const suggested = transaction.suggestedCategory;
  if (suggested && list.includes(suggested)) return suggested;
  return list.includes("Lainnya") ? "Lainnya" : list[0];
}

export async function ignoreCapture(id) {
  try {
    await AutoCapture.ignoreTransaction({ id });
    ui.undoAction = { type: "ignore", pendingId: id };
    await loadAutoCapture({ silent: true });
    if (!ui.modalType) render();
    showUndoToast("Transaksi diabaikan.");
  } catch (error) {
    console.error("Transaksi tidak dapat diabaikan.", error);
    showToast("Gagal mengabaikan transaksi.");
  }
}

export async function undoCaptureAction() {
  if (!ui.undoAction) return;
  const action = ui.undoAction;
  ui.undoAction = null;
  try {
    if (action.type === "accept") {
      // Reverse both sides so the record and the inbox stay consistent.
      state.expenses = state.expenses.filter((entry) => entry.id !== action.expenseId);
      saveState();
      await AutoCapture.restoreTransaction({ id: action.pendingId });
      showToast("Konfirmasi dibatalkan.");
    } else if (action.type === "ignore") {
      await AutoCapture.restoreTransaction({ id: action.pendingId });
      showToast("Transaksi dikembalikan.");
    }
    await loadAutoCapture({ silent: true });
    render();
  } catch (error) {
    console.error("Tindakan tidak dapat dibatalkan.", error);
    showToast("Tidak dapat membatalkan tindakan.");
  }
}

export async function acceptAllCaptures() {
  const eligible = autoCapture.transactions.filter((item) => !item.possibleDuplicate && item.confidence >= 60);
  if (!eligible.length) {
    showToast("Tidak ada transaksi yang aman diterima sekaligus.");
    return;
  }
  let accepted = 0;
  for (const item of eligible) {
    await acceptCapture(item.id);
    accepted += 1;
  }
  showToast(`${accepted} transaksi dikonfirmasi.`);
}

export function showUndoToast(message) {
  const toast = document.querySelector("#app .toast");
  if (!toast) return;
  toast.innerHTML = `<span>${escapeHTML(message)}</span><button class="toast-undo" type="button" data-ac-action="undo">Urungkan</button>`;
  toast.classList.add("visible");
  clearTimeout(showUndoToast.timer);
  showUndoToast.timer = setTimeout(() => {
    toast.classList.remove("visible");
    ui.undoAction = null;
  }, 5000);
}

export function openCaptureEditor(id) {
  const item = autoCapture.transactions.find((row) => row.id === id);
  if (!item) return;
  ui.modalDraft = {
    acId: item.id,
    entryType: item.type,
    amount: item.amount,
    category: resolveAutoCategory(item),
    note: item.merchant || "",
    walletId: state.wallets[0]?.id,
  };
  ui.modalType = "transaction";
  ui.editingExpenseId = null;
  render();
}
