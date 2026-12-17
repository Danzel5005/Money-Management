import { app, showToast } from "./dom.js";
import { rerenderModalInPlace } from "./repaint.js";
import { saveState, state, ui } from "./store.js";

/**
 * Pemilih waktu kustom (pengganti <input type="time">).
 *
 * Re-renders only the picker's own columns while you scroll, so the chosen row
 * stays under your thumb instead of jumping back to the top.
 */

export function openTimePicker(target, key) {
  const current = target === "draft" ? ui.addTimeDraft : key;
  const time = /^\d{2}:\d{2}$/.test(current) ? current : "12:00";
  ui.timePicker = { target, key, time };
  rerenderModalInPlace();
  // Jump the columns to the selected row once the markup exists.
  requestAnimationFrame(() => {
    scrollPickerToSelected();
    app.querySelector(".time-picker")?.scrollIntoView({ block: "nearest" });
  });
}

/** Re-renders the picker columns in place so the scroll position is not lost. */
export function repaintTimePicker() {
  const host = app.querySelector(".time-picker");
  if (!host || !ui.timePicker) return;
  const hours = host.querySelector('[data-column="hour"]');
  const minutes = host.querySelector('[data-column="minute"]');
  const [hour, minute] = ui.timePicker.time.split(":");
  for (const [column, selected] of [[hours, hour], [minutes, minute]]) {
    if (!column) continue;
    column.querySelectorAll(".time-option").forEach((option) => {
      const active = option.dataset.value === selected;
      option.classList.toggle("is-selected", active);
      option.setAttribute("aria-selected", String(active));
    });
    const target = column.querySelector(`[data-value="${selected}"]`);
    if (target) column.scrollTop = target.offsetTop - column.clientHeight / 2 + target.offsetHeight / 2;
  }
  const label = host.querySelector(".time-picker-value");
  if (label) label.textContent = ui.timePicker.time;
  const confirm = host.querySelector('[data-action="confirm-time-picker"]');
  if (confirm) confirm.textContent = `Pakai ${ui.timePicker.time}`;
}

export function scrollPickerToSelected() {
  const host = app.querySelector(".time-picker");
  if (!host || !ui.timePicker) return;
  const [hour, minute] = ui.timePicker.time.split(":");
  for (const [columnName, selected] of [["hour", hour], ["minute", minute]]) {
    const column = host.querySelector(`[data-column="${columnName}"]`);
    const target = column?.querySelector(`[data-value="${selected}"]`);
    if (column && target) column.scrollTop = target.offsetTop - column.clientHeight / 2 + target.offsetHeight / 2;
  }
}

export function pickTime(kind, value) {
  if (!ui.timePicker) return;
  const [hour, minute] = ui.timePicker.time.split(":");
  ui.timePicker.time = kind === "hour" ? `${value}:${minute}` : `${hour}:${value}`;
  repaintTimePicker();
}

export function applyTimePicker() {
  if (!ui.timePicker) return;
  const { target, key, time } = ui.timePicker;
  ui.timePicker = null;
  if (target === "draft") {
    ui.addTimeDraft = time;
  } else {
    state.notifications.times = [...new Set(state.notifications.times.map((item) => (item === key ? time : item)))].sort();
    saveState();
    showToast("Jam pengingat diperbarui.");
  }
  rerenderModalInPlace();
}
