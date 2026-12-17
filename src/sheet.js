import { app } from "./dom.js";
import { closeModal } from "./modal-shell.js";
import { ui } from "./store.js";

/**
 * Drag a sheet down by its header to dismiss it, the way a native sheet works.
 *
 * Only the header starts a drag, so scrolling the sheet's own content is never
 * mistaken for a dismissal, and a short tug snaps back.
 */

const DISMISS_DISTANCE = 120;

let sheetGesture = null;

export function bindSheetGesture() {
  app.addEventListener("touchstart", (event) => {
    sheetGesture = null;
    if (!ui.modalType || !window.matchMedia("(max-width: 760px)").matches || event.touches.length !== 1) return;
    if (!event.target.closest(".modal-head") || event.target.closest("button")) return;
    const card = event.target.closest(".modal-card");
    if (card) sheetGesture = { card, y: event.touches[0].clientY };
  }, { passive: true });

  app.addEventListener("touchmove", (event) => {
    if (!sheetGesture || event.touches.length !== 1) return;
    const delta = Math.max(0, event.touches[0].clientY - sheetGesture.y);
    sheetGesture.card.classList.add("is-dragging");
    sheetGesture.card.style.transform = `translateY(${delta}px)`;
  }, { passive: true });

  app.addEventListener("touchend", (event) => {
    if (!sheetGesture) return;
    const { card, y } = sheetGesture;
    const delta = event.changedTouches[0].clientY - y;
    sheetGesture = null;
    card.classList.remove("is-dragging");
    card.style.transition = "";
    card.style.transform = "";
    if (delta > DISMISS_DISTANCE) closeModal();
  }, { passive: true });

  app.addEventListener("touchcancel", () => {
    if (!sheetGesture) return;
    sheetGesture.card.classList.remove("is-dragging");
    sheetGesture.card.style.transition = "";
    sheetGesture.card.style.transform = "";
    sheetGesture = null;
  }, { passive: true });
}
