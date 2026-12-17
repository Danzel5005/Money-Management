// Composition root.
//
// Nothing here draws anything and nothing here decides anything: every concern
// lives in its own module, and this file only starts them in the right order.
// Reading top to bottom: wire the screen, wire the input, then paint once and
// refresh whatever depends on the OS.

import "./fonts.css";
import "./style.css";

import { app } from "./dom.js";
import { initAppearance } from "./appearance.js";
import { setRenderers } from "./repaint.js";
import { render } from "./shell.js";
import { rerenderModalInPlace } from "./modal-shell.js";

import { bindClicks } from "./actions.js";
import { bindSubmits } from "./submits.js";
import { bindPageGestures, cancelPageDrag } from "./gestures.js";
import { bindInboxSwipes } from "./inbox-swipe.js";
import { bindSheetGesture } from "./sheet.js";
import { bindBackNavigation } from "./back.js";

import { autoCaptureAvailable, loadAutoCapture } from "./auto-capture-flow.js";
import { refreshPermission, syncNotifications } from "./notifications.js";
import { restoreBackupFile } from "./backup-flow.js";
import { updateExpenseValidation, updateTransferValidation } from "./forms.js";
import { setAfterSave, ui } from "./store.js";
import { toDateKey } from "./budget.js";

// ---------------------------------------------------------------------------
// Keeping "today" honest: a long-running app must roll over at midnight, and a
// device that slept through midnight must roll over when it wakes.
// ---------------------------------------------------------------------------

function refreshToday() {
  const current = new Date();
  if (toDateKey(current) !== toDateKey(ui.today)) {
    ui.today = current;
    ui.calendarDate = new Date(ui.today.getFullYear(), ui.today.getMonth(), 1);
    syncNotifications();
    render();
  }
}

document.addEventListener("visibilitychange", () => {
  if (document.hidden) return;
  refreshToday();
  refreshPermission();
  loadAutoCapture({ silent: true });
});
window.addEventListener("focus", () => {
  refreshToday();
  refreshPermission();
  loadAutoCapture({ silent: true });
});
setInterval(refreshToday, 60_000);

// ---------------------------------------------------------------------------
// Input events shared by several views, belonging to none of them.
// ---------------------------------------------------------------------------

app.addEventListener("input", (event) => {
  if (event.target.closest(".modal-card form")) ui.modalDirty = true;
  if (event.target.matches("[data-currency-input]")) {
    const digits = String(event.target.value).replace(/\D/g, "");
    event.target.value = digits ? new Intl.NumberFormat("id-ID").format(Number(digits)) : "";
  }
  if (event.target.closest("#expense-form") && event.target.name === "amount") updateExpenseValidation();
  if (event.target.closest("#transfer-form") && ["amount", "fee", "note", "date"].includes(event.target.name)) updateTransferValidation();
});

app.addEventListener("change", (event) => {
  if (event.target.name === "reportFrom") ui.reportFrom = event.target.value;
  if (event.target.name === "reportTo") ui.reportTo = event.target.value;
  if (event.target.id === "backup-file") restoreBackupFile(event.target);
});

// ---------------------------------------------------------------------------
// Start.
// ---------------------------------------------------------------------------

initAppearance();
setAfterSave(syncNotifications);
setRenderers({ render, rerenderModalInPlace });

bindClicks();
bindSubmits();
bindPageGestures();
bindInboxSwipes({ onTouchStart: cancelPageDrag });
bindSheetGesture();
bindBackNavigation();

render();
refreshPermission();
syncNotifications();
if (autoCaptureAvailable()) {
  loadAutoCapture({ silent: true }).then(() => render());
  // Debug tooling only exists in debug builds; the release bridge rejects it.
  ui.autoCaptureDebugEnabled = Boolean(globalThis.__AUTO_CAPTURE_DEBUG__);
}
