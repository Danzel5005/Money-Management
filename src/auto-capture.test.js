import test from "node:test";
import assert from "node:assert/strict";
import {
  AUTO_CAPTURE_PROVIDERS, confidenceLabel, dayKey, eligibleForBulkAccept, groupByDay,
  heldBackFromBulk, providerFor, signedAmount, toExpenseEntry, totals,
} from "./auto-capture.js";

const HOUR = 60 * 60 * 1000;
const NOW = new Date("2026-11-30T12:00:00");

const row = (overrides = {}) => ({
  id: "a", sourcePackage: "id.dana", amount: 25000, type: "expense",
  merchant: "Toko A", suggestedCategory: "Makanan", postedAt: NOW.getTime(),
  status: "pending", confidence: 85, possibleDuplicate: false, ...overrides,
});

test("every verified provider has a distinct package name", () => {
  assert.equal(AUTO_CAPTURE_PROVIDERS.length, 8);
  const packages = AUTO_CAPTURE_PROVIDERS.map((item) => item.packageName);
  assert.equal(new Set(packages).size, packages.length);
});

test("provider lookup falls back safely for an unknown package", () => {
  assert.equal(providerFor("id.dana").label, "DANA");
  assert.equal(providerFor("com.unknown.bank").initial, "?");
});

test("groups rows into hari ini, kemarin, and dated sections newest first", () => {
  const rows = [
    row({ id: "today", postedAt: NOW.getTime() }),
    row({ id: "yesterday", postedAt: NOW.getTime() - 24 * HOUR }),
    row({ id: "older", postedAt: NOW.getTime() - 5 * 24 * HOUR }),
  ];
  const groups = groupByDay(rows, NOW);
  assert.deepEqual(groups.map((group) => group.label).slice(0, 2), ["Hari ini", "Kemarin"]);
  assert.equal(groups[0].items[0].id, "today");
  assert.equal(groups[2].label, dayKey(NOW.getTime() - 5 * 24 * HOUR));
});

test("sorts rows inside a day by descending time", () => {
  const rows = [
    row({ id: "early", postedAt: NOW.getTime() - 3 * HOUR }),
    row({ id: "late", postedAt: NOW.getTime() }),
  ];
  assert.deepEqual(groupByDay(rows, NOW)[0].items.map((item) => item.id), ["late", "early"]);
});

test("totals separate incoming from outgoing", () => {
  const result = totals([
    row({ amount: 25000, type: "expense" }),
    row({ amount: 100000, type: "income" }),
    row({ amount: 5000, type: "expense" }),
  ]);
  assert.deepEqual(result, { incoming: 100000, outgoing: 30000, count: 3 });
});

test("bulk accept excludes suspected duplicates and low confidence rows", () => {
  const rows = [
    row({ id: "ok" }),
    row({ id: "dupe", possibleDuplicate: true }),
    row({ id: "unsure", confidence: 40 }),
  ];
  assert.deepEqual(eligibleForBulkAccept(rows).map((item) => item.id), ["ok"]);
  assert.deepEqual(heldBackFromBulk(rows).map((item) => item.id), ["dupe", "unsure"]);
});

test("empty inbox totals are zero, not NaN", () => {
  assert.deepEqual(totals([]), { incoming: 0, outgoing: 0, count: 0 });
});

test("signed amounts match the app direction convention", () => {
  assert.equal(signedAmount({ type: "income", amount: 50000 }), "+Rp50.000");
  assert.equal(signedAmount({ type: "expense", amount: 25000 }), "-Rp25.000");
});

test("accepting produces a shape the existing transaction validator accepts", () => {
  const entry = toExpenseEntry(row({ merchant: "Kopi Kenangan" }), { walletId: "w1", category: "Makanan", now: NOW });
  assert.equal(entry.type, "expense");
  assert.equal(entry.walletId, "w1");
  assert.equal(entry.amount, 25000);
  assert.equal(entry.category, "Makanan");
  assert.equal(entry.note, "Kopi Kenangan");
  assert.equal(entry.date, "2026-11-30");
  assert.match(entry.time, /^\d{2}:\d{2}$/);
  assert.equal(Number.isSafeInteger(entry.amount), true);
});

test("accepted entry keeps the notification time when it differs from now", () => {
  const postedAt = new Date("2026-11-28T07:05:00").getTime();
  const entry = toExpenseEntry(row({ postedAt }), { walletId: "w1", category: "Makanan", now: NOW });
  assert.equal(entry.time, "07:05");
  assert.equal(entry.date, "2026-11-30", "date uses the confirm day, time keeps the notification clock");
});

test("confidence labels stay meaningful at the boundaries", () => {
  assert.equal(confidenceLabel(90), "Yakin");
  assert.equal(confidenceLabel(80), "Yakin");
  assert.equal(confidenceLabel(79), "Cukup yakin");
  assert.equal(confidenceLabel(60), "Cukup yakin");
  assert.equal(confidenceLabel(59), "Perlu dicek");
});
