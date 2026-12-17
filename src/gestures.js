import { app } from "./dom.js";
import { isPortraitMobile, setView, shiftCalendarMonth } from "./navigation.js";
import { render } from "./repaint.js";
import { saveState, state, ui } from "./store.js";
import { sidebarSwipeTarget } from "./ui.js";
import { VIEWS } from "./store.js";

/**
 * Gestures. One gesture, one meaning, decided by where the touch *started*:
 * inside the calendar card it changes month, outside it changes page. A gesture
 * that has clearly gone horizontal swallows the click that follows, so a swipe
 * can never pick a date by accident. Plain taps are untouched.
 */

const SWIPE_AXIS_SLOP = 10;
const SWIPE_MIN_DISTANCE = 56;
const isPortraitQuery = window.matchMedia("(orientation: portrait) and (max-width: 900px)");
const isSidebarSwipeQuery = window.matchMedia("(orientation: landscape) and (min-width: 761px)");

let dragStart = null;
let swipeOnCalendar = false;
let sidebarGesture = null;
let suppressClickUntil = 0;

function resetSwipeVisual() {
  const pager = app.querySelector(".pager");
  if (pager) pager.style.transform = "";
  const card = app.querySelector(".calendar-card");
  if (card) card.style.transform = "";
}

function setSidebarCollapsed(collapsed) {
  if (ui.sidebarCollapsed === collapsed) return;
  ui.sidebarCollapsed = collapsed;
  state.sidebarCollapsed = collapsed;
  saveState();
  render();
}

/** True while a swipe just finished, so the following click can be discarded. */
export const clicksSuppressed = () => Date.now() < suppressClickUntil;

/** Aborts an in-flight page drag, for another gesture that claims the touch. */
export function cancelPageDrag() {
  dragStart = null;
  swipeOnCalendar = false;
}

export function bindPageGestures() {
  app.addEventListener("touchstart", (event) => {
    sidebarGesture = null;
    if (
      event.touches.length !== 1 ||
      ui.modalType ||
      !isSidebarSwipeQuery.matches ||
      !event.target.closest(".sidebar")
    ) return;
    const touch = event.touches[0];
    sidebarGesture = { x: touch.clientX, y: touch.clientY };
  }, { passive: true });

  app.addEventListener("touchend", (event) => {
    if (!sidebarGesture) return;
    const { x, y } = sidebarGesture;
    sidebarGesture = null;
    const touch = event.changedTouches[0];
    const dx = touch.clientX - x;
    const dy = touch.clientY - y;
    const collapse = sidebarSwipeTarget(ui.sidebarCollapsed, dx, dy);
    if (collapse === null) return;
    suppressClickUntil = Date.now() + 400;
    setSidebarCollapsed(collapse);
  }, { passive: true });

  app.addEventListener("touchcancel", () => { sidebarGesture = null; }, { passive: true });

  app.addEventListener("touchstart", (event) => {
    dragStart = null;
    swipeOnCalendar = false;
    if (event.touches.length !== 1 || ui.modalType || !isPortraitMobile()) return;
    // Elemen yang punya geser horizontal sendiri tidak ikut berpindah halaman/bulan.
    if (event.target.closest(".bar-chart, .select-menu, .time-list, .transaction-filter-chips, input")) return;
    swipeOnCalendar = Boolean(event.target.closest(".calendar-card"));
    dragStart = { x: event.touches[0].clientX, y: event.touches[0].clientY, horizontal: false };
  }, { passive: true });

  app.addEventListener("touchmove", (event) => {
    if (!dragStart) return;
    const dx = event.touches[0].clientX - dragStart.x;
    const dy = event.touches[0].clientY - dragStart.y;
    if (!dragStart.horizontal) {
      // Tunggu gerakan cukup besar sebelum memutuskan sumbu; scroll vertikal dilepas.
      if (Math.max(Math.abs(dx), Math.abs(dy)) < SWIPE_AXIS_SLOP) return;
      if (Math.abs(dy) > Math.abs(dx)) {
        dragStart = null;
        swipeOnCalendar = false;
        return;
      }
      dragStart.horizontal = true;
    }
    const target = swipeOnCalendar ? app.querySelector(".calendar-card") : app.querySelector(".pager");
    if (target) target.style.transform = `translateX(${dx * 0.35}px)`;
  }, { passive: true });

  app.addEventListener("touchend", (event) => {
    if (!dragStart) return;
    const { horizontal } = dragStart;
    const touch = event.changedTouches[0];
    const dx = touch.clientX - dragStart.x;
    const dy = touch.clientY - dragStart.y;
    const onCalendar = swipeOnCalendar;
    dragStart = null;
    swipeOnCalendar = false;
    resetSwipeVisual();
    // Sudah jelas menggeser: jangan biarkan "klik" yang menyusul memilih tanggal.
    if (horizontal) suppressClickUntil = Date.now() + 400;
    if (Math.abs(dx) < SWIPE_MIN_DISTANCE || Math.abs(dx) < Math.abs(dy) * 1.5) return;
    if (onCalendar) {
      shiftCalendarMonth(dx < 0 ? 1 : -1);
      return;
    }
    const index = VIEWS.indexOf(ui.activeView);
    const next = dx < 0 ? index + 1 : index - 1;
    if (next < 0 || next >= VIEWS.length) return;
    setView(VIEWS[next], dx < 0 ? "slide-in-right" : "slide-in-left");
  }, { passive: true });

  app.addEventListener("touchcancel", () => {
    dragStart = null;
    swipeOnCalendar = false;
    resetSwipeVisual();
  }, { passive: true });

  // Capture phase: runs before the main click handler and can block it.
  app.addEventListener("click", (event) => {
    const reportChip = event.target.closest("[data-report-type]");
    if (reportChip) {
      ui.reportType = reportChip.dataset.reportType;
      ui.listLimit = 30;
      render();
      return;
    }
    if (Date.now() < suppressClickUntil) {
      event.stopPropagation();
      event.preventDefault();
    }
  }, true);
}
