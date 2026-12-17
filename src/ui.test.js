import test from "node:test";
import assert from "node:assert/strict";
import { permissionStatus, renderFontChoice, renderThemeChoice, sidebarSwipeTarget, FONT_SCALE, FONT_STEPS } from "./ui.js";

test("sidebar collapses on a horizontal left swipe and opens on a right swipe", () => {
  assert.equal(sidebarSwipeTarget(false, -80, 10), true);
  assert.equal(sidebarSwipeTarget(true, 80, 10), false);
});

test("sidebar ignores short, vertical, and redundant swipes", () => {
  assert.equal(sidebarSwipeTarget(false, -40, 0), null);
  assert.equal(sidebarSwipeTarget(false, -80, 60), null);
  assert.equal(sidebarSwipeTarget(false, 80, 0), null);
  assert.equal(sidebarSwipeTarget(true, -80, 0), null);
});

test("status izin memberi hasil yang sama untuk kedua sumber izin", () => {
  assert.deepEqual(permissionStatus({ notificationsAllowed: true }), {
    text: "Sudah diizinkan", className: "permission-ok", allowed: true,
  });
  assert.deepEqual(permissionStatus({ notificationsAllowed: false }), {
    text: "Belum diizinkan", className: "permission-warn", allowed: false,
  });
  assert.deepEqual(permissionStatus(null), {
    text: "Memeriksa izin…", className: "permission-warn", allowed: false,
  });
  assert.deepEqual(permissionStatus({ checkFailed: true }), {
    text: "Status izin tidak tersedia", className: "permission-warn", allowed: false,
  });
});

test("pilihan tema menandai pilihan yang sedang aktif", () => {
  const html = renderThemeChoice("dark");
  assert.match(html, /aria-checked="true" data-ac-theme="dark"/);
  assert.match(html, /aria-checked="false" data-ac-theme="light"/);
});

test("settings menampilkan lima ukuran teks dengan sedang sebagai default", () => {
  const html = renderThemeChoice("system", "lg");
  assert.match(html, /aria-checked="true"[^>]*data-ac-font="lg"/);
  assert.equal((html.match(/data-ac-font=/g) || []).length, 5);
  assert.match(html, /Ukuran teks<\/span><b>Besar<\/b>/);
});

test("ukuran teks menjaga langkah sedang sebagai skala 1", () => {
  assert.equal(FONT_STEPS.length, 5);
  assert.equal(FONT_SCALE.md, 1);
  assert.deepEqual([...FONT_STEPS.map((step) => step.value)], Object.keys(FONT_SCALE));
  const scales = FONT_STEPS.map((step) => FONT_SCALE[step.value]);
  assert.deepEqual(scales, [...scales].sort((a, b) => a - b), "skala harus naik dari kecil ke besar");
});

test("pilihan ukuran teks menandai pilihan aktif dan memakai nilai yang dikenal", () => {
  const html = renderFontChoice("xl");
  assert.match(html, /is-active" type="button" role="radio" aria-checked="true"[^>]*data-ac-font="xl"/);
  assert.equal((html.match(/aria-checked="false"/g) || []).length, 4);
  assert.match(html, /font-size:21\.3px/, "pratinjau ikut skala terbesar");
});
