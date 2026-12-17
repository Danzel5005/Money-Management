import { app } from "./dom.js";

/**
 * Remembers which control had focus before a re-render replaces the DOM, and
 * puts it back afterwards.
 *
 * The whole page is rebuilt as a string on every toggle, so without this, typing
 * a note or holding the amount field would lose the caret on each keystroke.
 */

export function captureFocus() {
  const el = document.activeElement;
  if (!el || el === document.body || !app.contains(el)) return null;
  const field = el.closest("[data-select]");
  const name = el.getAttribute("name");
  const action = el.dataset.action;
  const id = el.dataset.id;
  return {
    name, action, id,
    select: field?.dataset.select || null,
    tag: el.tagName,
    selectionStart: typeof el.selectionStart === "number" ? el.selectionStart : null,
    value: el.value ?? null,
  };
}

export function restoreFocus(focus) {
  if (!focus) return;
  let el = null;
  if (focus.select) el = app.querySelector(`[data-select="${focus.select}"] .select-trigger`);
  else if (focus.name) el = app.querySelector(`[name="${focus.name}"]`);
  else if (focus.action && focus.id) el = app.querySelector(`[data-action="${focus.action}"][data-id="${CSS.escape(focus.id)}"]`);
  else if (focus.action) el = app.querySelector(`[data-action="${focus.action}"]`);
  if (!el) return;
  el.focus({ preventScroll: true });
  if (focus.selectionStart !== null && typeof el.setSelectionRange === "function") {
    try { el.setSelectionRange(focus.selectionStart, focus.selectionStart); } catch { /* not a text input */ }
  }
}
