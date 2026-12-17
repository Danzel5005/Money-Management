import { render } from "./repaint.js";
import { VIEWS, ui } from "./store.js";

/**
 * Where the app is, and the two things every feature needs to change it:
 * switch page, or ask the user to confirm something.
 *
 * Nothing here imports a feature module, so features can depend on it freely.
 */

export const isPortraitMobile = () =>
  window.matchMedia("(orientation: portrait) and (max-width: 900px)").matches;

export function setView(view, motion = "") {
  if (view === ui.activeView || !VIEWS.includes(view)) return;
  const previous = VIEWS.indexOf(ui.activeView);
  ui.activeView = view;
  render({ motion: motion || (VIEWS.indexOf(view) > previous ? "slide-in-right" : "slide-in-left") });
}

/** Shows the confirmation sheet; `action` decides what runs on confirm. */
export function askConfirmation({ title, message, action, payload = {}, danger = false, confirmLabel }) {
  ui.confirmationAction = { title, message, action, payload, danger, confirmLabel };
  ui.modalType = "confirmation";
  render();
}
