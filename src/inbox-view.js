import { renderInbox, renderOnboarding } from "./auto-capture-view.js";
import { autoCaptureAvailable } from "./auto-capture-flow.js";
import { autoCapture, state } from "./store.js";
import { escapeHTML, icon } from "./ui.js";

/**
 * The Konfirmasi page: which of its five states to show.
 *
 * Separate from the flow module because it is pure presentation — it reads the
 * loaded state and returns markup, and never changes anything.
 */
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
