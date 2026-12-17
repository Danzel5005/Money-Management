import { app } from "./dom.js";
import { acceptCapture, ignoreCapture } from "./auto-capture-flow.js";

/**
 * Swipe on a confirmation card: right accepts, left ignores.
 *
 * The gesture only claims the touch once it is clearly horizontal, so scrolling
 * the list vertically keeps working. The visible buttons stay an equal
 * alternative for anyone who cannot or does not want to swipe.
 */

const SWIPE_THRESHOLD = 96;

let cardSwipe = null;

function clearCardSwipe({ animate = false } = {}) {
  if (!cardSwipe) return;
  const { card } = cardSwipe;
  card.classList.remove("is-swiping");
  if (animate) {
    card.style.transition = "transform .18s ease, opacity .18s ease";
    card.style.transform = "";
    card.style.opacity = "";
    setTimeout(() => { card.style.transition = ""; }, 200);
  } else {
    card.style.transform = "";
    card.style.opacity = "";
  }
  cardSwipe = null;
}

/** Called by the page gestures so a card swipe never also moves the page. */
export const cancelCardSwipe = () => clearCardSwipe({ animate: true });

export function bindInboxSwipes({ onTouchStart }) {
  app.addEventListener("touchstart", (event) => {
    const card = event.target.closest(".ac-card");
    if (!card || event.touches.length !== 1) return;
    // Cancels the page pager for this gesture.
    onTouchStart();
    cardSwipe = { card, x: event.touches[0].clientX, y: event.touches[0].clientY, dx: 0, horizontal: false };
  }, { passive: true });

  app.addEventListener("touchmove", (event) => {
    if (!cardSwipe || event.touches.length !== 1) return;
    const touch = event.touches[0];
    const dx = touch.clientX - cardSwipe.x;
    const dy = touch.clientY - cardSwipe.y;
    if (!cardSwipe.horizontal) {
      // Only claim the gesture once it is clearly horizontal, so vertical
      // scrolling inside the list keeps working normally.
      if (Math.abs(dx) < 12 || Math.abs(dx) < Math.abs(dy) * 1.2) return;
      cardSwipe.horizontal = true;
      cardSwipe.card.classList.add("is-swiping");
    }
    if (!cardSwipe.horizontal) return;
    if (event.cancelable) event.preventDefault();
    cardSwipe.dx = dx;
    const card = cardSwipe.card;
    card.style.transform = `translateX(${dx}px)`;
    card.style.opacity = String(Math.max(0.35, 1 - Math.abs(dx) / 320));
    card.dataset.swipeIntent = Math.abs(dx) > SWIPE_THRESHOLD ? (dx > 0 ? "accept" : "ignore") : "";
  }, { passive: false });

  app.addEventListener("touchend", () => {
    if (!cardSwipe) return;
    const { card, dx, horizontal } = cardSwipe;
    if (!horizontal || Math.abs(dx) < SWIPE_THRESHOLD) {
      clearCardSwipe({ animate: true });
      return;
    }
    const id = card.dataset.acId;
    clearCardSwipe({ animate: true });
    if (navigator.vibrate) navigator.vibrate(12);
    if (dx > 0) acceptCapture(id);
    else ignoreCapture(id);
  }, { passive: true });

  app.addEventListener("touchcancel", () => clearCardSwipe({ animate: true }), { passive: true });
}
