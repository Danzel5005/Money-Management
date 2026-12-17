import { CapacitorApp, isNativePlatform } from "./native.js";
import { app } from "./dom.js";
import { collapseWalletStack } from "./wallet-stack.js";
import { closeModal, rerenderModalInPlace } from "./modal-shell.js";
import { closeSelects } from "./select-field.js";
import { render } from "./repaint.js";
import { loadAutoCapture } from "./auto-capture-flow.js";
import { setView } from "./navigation.js";
import { ui } from "./store.js";

/**
 * Android Back, in order: picker -> sheet -> wallet stack -> Beranda -> exit.
 *
 * Returns true when the press was consumed, so the app only closes at the root.
 * The same function drives the physical back button and the Escape key.
 */
export function handleBack() {
  if (app.querySelector(".select-field.is-open")) { closeSelects(); return true; }
  if (ui.timePicker) { ui.timePicker = null; rerenderModalInPlace(); return true; }
  if (ui.transferDatePickerOpen) { ui.transferDatePickerOpen = false; render(); return true; }
  if (ui.modalType) { closeModal(); return true; }
  if (ui.showWalletBalances) { collapseWalletStack(); return true; }
  if (ui.activeView !== "home") { setView("home"); return true; }
  return false;
}

/** Wires the native back button, deep links and the Escape key. */
export function bindBackNavigation() {
  if (isNativePlatform()) {
    CapacitorApp.addListener("backButton", () => {
      if (!handleBack()) CapacitorApp.exitApp();
    });
    const openAutoCaptureInboxFromUrl = (url) => {
      try {
        const target = new URL(url);
        if (target.protocol !== "dompetjatah:" || target.hostname !== "inbox") return;
        setView("inbox");
        loadAutoCapture({ silent: true });
      } catch {
        // Ignore unrelated or malformed app links.
      }
    };
    CapacitorApp.addListener("appUrlOpen", ({ url }) => openAutoCaptureInboxFromUrl(url));
    CapacitorApp.getLaunchUrl()
      .then((launch) => { if (launch?.url) openAutoCaptureInboxFromUrl(launch.url); })
      .catch(() => { /* Launch URL is optional for normal app startup. */ });
  }

  document.addEventListener("keydown", (event) => {
    if (event.key !== "Escape") return;
    if (!handleBack()) return;
    event.preventDefault();
  });
}
