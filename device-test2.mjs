import { chromium } from "playwright";
const browser = await chromium.connectOverCDP("http://127.0.0.1:9333");
const page = browser.contexts()[0].pages()[0];
const ev = (fn, arg) => page.evaluate(fn, arg);

await ev(() => {
  window.__ac = window.Capacitor?.Plugins?.AutoCapture;
  localStorage.setItem("dompet-jatah-v1", JSON.stringify({
    wallets: [{ id: "w1", name: "Dompet Utama", amount: 3000000, dailyAllowance: 100000, startDate: "2026-11-01" }],
    expenses: [], categories: { expense: ["Makanan","Lainnya"], income: ["Gaji","Lainnya"], specialExpense: [] },
    notifications: { enabled: true, times: ["10:00"] }, greeting: { header: "", footer: "" }
  }));
});

// Clean slate for pending rows.
await ev(() => window.__ac.deleteAllPendingTransactions());
await ev(() => window.__ac.setDebugTestEnabled({ enabled: true }));
await ev(() => window.__ac.setMonitoredApp({ packageName: "id.dana", enabled: true }));

// 1. Ignore + restore round trip.
const a = await ev(() => window.__ac.injectTestNotification({ packageName: "id.dana", title: "DANA", text: "Pembayaran Rp31.000 berhasil ke Warung Sederhana" }));
const idA = a.transaction.id;
const ignored = await ev((id) => window.__ac.ignoreTransaction({ id }), idA);
const pendingAfterIgnore = await ev(() => window.__ac.getPendingTransactions());
const restored = await ev((id) => window.__ac.restoreTransaction({ id }), idA);
const pendingAfterRestore = await ev(() => window.__ac.getPendingTransactions());
console.log("1. ignore:", JSON.stringify(ignored), "| pending after ignore:", pendingAfterIgnore.count, "| restore:", JSON.stringify(restored), "| pending after restore:", pendingAfterRestore.count);

// 2. Cross-source duplicate: same amount + type within 2 minutes, different provider.
await ev(() => window.__ac.setMonitoredApp({ packageName: "ovo.id", enabled: true }));
const b1 = await ev(() => window.__ac.injectTestNotification({ packageName: "id.dana", title: "DANA", text: "Pembayaran Rp88.000 berhasil ke Toko Sama" }));
const b2 = await ev(() => window.__ac.injectTestNotification({ packageName: "ovo.id", title: "OVO", text: "Pembayaran Rp88.000 berhasil ke Toko Sama" }));
console.log("2. dana stored:", b1.stored, "dupeFlag:", b1.transaction.possibleDuplicate, "| ovo stored:", b2.stored, "dupeFlag:", b2.transaction.possibleDuplicate, "group:", b2.transaction.duplicateGroupId ? "set" : "none");

const all = await ev(() => window.__ac.getPendingTransactions());
console.log("   pending:", all.count, "flagged:", all.transactions.filter((t) => t.possibleDuplicate).length);

// 3. Update a pending row.
const target = all.transactions.find((t) => !t.possibleDuplicate) || all.transactions[0];
const updated = await ev((id) => window.__ac.updateTransaction({ id, amount: 91000, category: "Makanan" }), target.id);
const reread = await ev(async (id) => (await window.__ac.getPendingTransactions()).transactions.find((t) => t.id === id), target.id);
console.log("3. update:", JSON.stringify(updated), "| new amount:", reread && reread.amount, "| category:", reread && reread.suggestedCategory);

// 4. Delete all pending (destructive op, behind a confirmation in the UI).
const del = await ev(() => window.__ac.deleteAllPendingTransactions());
const afterDel = await ev(() => window.__ac.getPendingTransactions());
console.log("4. deleteAll:", JSON.stringify(del), "| remaining:", afterDel.count);

// 5. Raw logging off by default and purge works.
const perm = await ev(() => window.__ac.getPermissionStatus());
console.log("5. rawLoggingEnabled (default):", perm.rawLoggingEnabled);

// 6. Permission status still reported correctly.
console.log("6. granted:", perm.granted, "| serviceConnected:", perm.serviceConnected);

await browser.close();
