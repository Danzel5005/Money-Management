import { FONT_SCALE, FONT_STEPS } from "./ui.js";
import { FONT_KEY, THEME_KEY, ui } from "./store.js";

/**
 * Theme and text size: the two preferences that live outside the main state
 * because they must be readable before the app renders.
 */

export const loadTheme = () => {
  try {
    const saved = localStorage.getItem(THEME_KEY);
    return saved === "light" || saved === "dark" ? saved : "system";
  } catch (error) {
    return "system";
  }
};

/** Applies the stored choice. "system" removes the override so the OS decides. */
export function applyTheme(theme) {
  const root = document.documentElement;
  if (theme === "light" || theme === "dark") root.setAttribute("data-theme", theme);
  else root.removeAttribute("data-theme");
  const meta = document.querySelector('meta[name="theme-color"]');
  if (meta) {
    const dark = theme === "dark" || (theme === "system" && window.matchMedia("(prefers-color-scheme: dark)").matches);
    meta.setAttribute("content", dark ? "#121914" : "#f6f7f4");
  }
}

export function setTheme(theme) {
  ui.theme = theme;
  try {
    localStorage.setItem(THEME_KEY, theme);
  } catch (error) {
    console.error("Pilihan tema tidak dapat disimpan.", error);
  }
  applyTheme(theme);
}

export const loadFont = () => {
  try {
    const saved = localStorage.getItem(FONT_KEY);
    return FONT_STEPS.some((step) => step.value === saved) ? saved : "md";
  } catch (error) {
    return "md";
  }
};

// One token scales every --text-* step, so the whole scale moves together and
// no component needs its own size.
export function applyFont(font) {
  document.documentElement.style.setProperty("--font-scale", String(FONT_SCALE[font] || 1));
}

export function setFont(font) {
  ui.font = FONT_STEPS.some((step) => step.value === font) ? font : "md";
  try {
    localStorage.setItem(FONT_KEY, ui.font);
  } catch (error) {
    console.error("Pilihan ukuran teks tidak dapat disimpan.", error);
  }
  applyFont(ui.font);
}

export function initAppearance() {
  ui.theme = loadTheme();
  ui.font = loadFont();
  applyTheme(ui.theme);
  applyFont(ui.font);
  if (window.matchMedia) {
    window.matchMedia("(prefers-color-scheme: dark)").addEventListener("change", () => {
      if (ui.theme === "system") applyTheme("system");
    });
  }
}
