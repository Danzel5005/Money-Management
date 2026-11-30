import { chromium } from "playwright";
const browser = await chromium.connectOverCDP("http://127.0.0.1:9333");
const page = browser.contexts()[0].pages()[0];
const ev = (fn, arg) => page.evaluate(fn, arg);
const sleep = (ms) => page.waitForTimeout(ms);
const ac = () => { window.__ac = window.Capacitor.Plugins.AutoCapture; return true; };
const errs = [];
page.on("pageerror", (e) => errs.push(e.message));

await ev(() => {
  window.__ac = window.Capacitor.Plugins.AutoCapture;
  localStorage.setItem("dompet-jatah-v1", JSON.stringify({
    wallets: [{ id: "w1", name: "Dompet Utama", amount: 3000000, dailyAllowance: 100000, startDate: "2026-11-01" }],
    expenses: [], categories: { expense: ["Makanan","Lainnya"], income: ["Gaji","Lainnya"], specialExpense: [] },
    notifications: { enabled: true, times: ["10:00"] }, greeting: { header: "", footer: "" }
  }));
  return true;
});
await ev(() => window.__ac.deleteAllPendingTransactions());
await ev(() => window.__ac.setDebugTestEnabled({ enabled: true }));
await ev(() => window.__ac.setMonitoredApp({ packageName: "com.gojek.gopay", enabled: true }));
await ev(() => window.__ac.injectTestNotification({ packageName: "com.gojek.gopay", title: "GoPay", text: "Pembayaran berhasil sebesar Rp25.000 di Kopi Kenangan" }));
await page.reload({ waitUntil: "networkidle" });
await sleep(2800);
await ev(ac);
await ev(() => document.querySelector('.bottom-item[data-view="inbox"]')?.click());
await sleep(1200);

// --- ACCEPT + UNDO ---
const s0 = await ev(async () => ({ expenses: JSON.parse(localStorage.getItem("dompet-jatah-v1")).expenses.length, pending: (await window.__ac.getPendingTransactions()).count }));
await ev(() => document.querySelector(".ac-card .ac-btn-accept").dispatchEvent(new MouseEvent("click", { bubbles: true })));
await sleep(2600);
await ev(ac);
const s1 = await ev(async () => ({ expenses: JSON.parse(localStorage.getItem("dompet-jatah-v1")).expenses.length, pending: (await window.__ac.getPendingTransactions()).count, undo: !!document.querySelector(".toast-undo") }));
console.log("ACCEPT: expenses", s0.expenses, "->", s1.expenses, "| pending", s0.pending, "->", s1.pending, "| undo:", s1.undo);

await ev(() => document.querySelector(".toast-undo").dispatchEvent(new MouseEvent("click", { bubbles: true })));
await sleep(2800);
await ev(ac);
const s2 = await ev(async () => ({ expenses: JSON.parse(localStorage.getItem("dompet-jatah-v1")).expenses.length, pending: (await window.__ac.getPendingTransactions()).count }));
console.log("UNDO:   expenses", s1.expenses, "->", s2.expenses, "| pending", s1.pending, "->", s2.pending);
console.log("UNDO CORRECT:", s2.expenses === s0.expenses && s2.pending === s0.pending);

// --- IGNORE + UNDO ---
const ign = await ev(() => { const b = document.querySelector(".ac-card .ac-btn-ignore"); if (!b) return false; b.dispatchEvent(new MouseEvent("click", { bubbles: true })); return true; });
await sleep(2600);
await ev(ac);
const i1 = await ev(async () => ({ pending: (await window.__ac.getPendingTransactions()).count, undo: !!document.querySelector(".toast-undo"), expenses: JSON.parse(localStorage.getItem("dompet-jatah-v1")).expenses.length }));
console.log("IGNORE: clicked", ign, "| pending ->", i1.pending, "| undo:", i1.undo, "| expenses unchanged:", i1.expenses === s0.expenses);
await ev(() => document.querySelector(".toast-undo").dispatchEvent(new MouseEvent("click", { bubbles: true })));
await sleep(2600);
await ev(ac);
console.log("IGNORE UNDO -> pending:", await ev(async () => (await window.__ac.getPendingTransactions()).count));

// --- EDIT flow ---
await ev(ac);
const editOpened = await ev(() => { const b = document.querySelector('.ac-card .ac-btn-edit'); if (!b) return false; b.dispatchEvent(new MouseEvent("click", { bubbles: true })); return true; });
await sleep(900);
const form = await ev(() => {
  const f = document.querySelector("#expense-form");
  if (!f) return null;
  return { title: document.querySelector("#modal-title")?.textContent, amount: f.querySelector('[name="amount"]')?.value, hasNote: !!f.querySelector('[name="note"]') };
});
console.log("EDIT: opened", editOpened, "| modal:", JSON.stringify(form));

await ev(ac);
await ev(() => window.__ac.deleteAllPendingTransactions());
console.log("page errors:", errs.length ? errs.slice(0, 4) : "none");
await browser.close();
