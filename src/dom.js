/**
 * The app root and the two things every module needs from it: a toast, and a
 * reference to the element all rendering replaces.
 *
 * Kept tiny on purpose — it is imported by nearly everything, so it must never
 * import a screen, a modal or the store.
 */

export const app = document.querySelector("#app");

export function showToast(message, { undo = false } = {}) {
  const toast = app.querySelector(".toast");
  if (!toast) return;
  toast.innerHTML = `${escapeHTML(message)}${undo ? '<button type="button" data-action="undo-last">Urungkan</button>' : ""}`;
  toast.classList.add("visible");
  setTimeout(() => toast.classList.remove("visible"), 2800);
}

// Local copy of escapeHTML: importing ui.js here would make every screen pull in
// the whole design system through the toast.
const escapeHTML = (value = "") => String(value).replace(/[&<>"']/g, (character) => ({
  "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;",
}[character]));
