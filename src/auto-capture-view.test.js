import test from "node:test";
import assert from "node:assert/strict";
import { renderInbox } from "./auto-capture-view.js";

test("kartu konfirmasi memberi aksi berlabel, bukan ikon saja", () => {
  const html = renderInbox({
    loading: false,
    permission: { granted: true },
    transactions: [{
      id: "capture-1",
      sourcePackage: "id.dana",
      amount: 25_000,
      type: "expense",
      merchant: "Kedai",
      suggestedCategory: "Makanan",
      postedAt: new Date("2026-12-16T12:00:00").getTime(),
      confidence: 90,
      possibleDuplicate: false,
    }],
  });

  for (const [action, label] of [["accept", "Konfirmasi"], ["edit", "Edit"], ["ignore", "Abaikan"]]) {
    assert.ok(html.includes(`data-ac-action="${action}"`), `${action} hook harus dipertahankan`);
    assert.ok(html.includes(`<span>${label}</span>`), `${label} harus terlihat`);
  }
  assert.ok(html.includes("--ac-fg:#101b14"), "avatar terang memakai teks gelap yang kontras");
});

test("status memuat kotak konfirmasi diumumkan ke pembaca layar", () => {
  const html = renderInbox({ loading: true, transactions: [], permission: null });
  assert.ok(html.includes('role="status">Memuat transaksi menunggu konfirmasi.'));
});
