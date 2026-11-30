import { chromium } from "playwright";
const browser = await chromium.connectOverCDP("http://127.0.0.1:9333");
const page = browser.contexts()[0].pages()[0];
const ev = (fn, arg) => page.evaluate(fn, arg);
const sleep = (ms) => page.waitForTimeout(ms);
const errs = [];
page.on("pageerror", (e) => errs.push(e.message));

await ev(() => {
  window.__ac = window.Capacitor?.Plugins?.AutoCapture;
  localStorage.setItem("dompet-jatah-v1", JSON.stringify({
    wallets: [{ id: "w1", name: "Dompet Utama", amount: 3000000, dailyAllowance: 100000, startDate: "2026-11-01" }],
    expenses: [], categories: { expense: ["Makanan","Transportasi","Lainnya"], income: ["Gaji","Lainnya"], specialExpense: [] },
    notifications: { enabled: true, times: ["10:00"] }, greeting: { header: "", footer: "" }
  }));
});
await ev(() => window.__ac.deleteAllPendingTransactions());
await ev(() => window.__ac.setDebugTestEnabled({ enabled: true }));
for (const p of ["com.gojek.gopay","id.dana"]) await ev((p) => window.__ac.setMonitoredApp({ packageName: p, enabled: true }), p);
await ev(() => window.__ac.injectTestNotification({ packageName: "com.gojek.gopay", title: "GoPay", text: "Pembayaran berhasil sebesar Rp25.000 di Kopi Kenangan" }));
await ev(() => window.__ac.injectTestNotification({ packageName: "id.dana", title: "DANA", text: "Dana diterima Rp150.000 dari Budi Santoso" }));

await page.reload({ waitUntil: "networkidle" });
await sleep(2800);
await ev(() => document.querySelector('.bottom-item[data-view="inbox"]')?.click());
await sleep(1200);

const ui = await ev(() => {
  const cards = [...document.querySelectorAll(".ac-card:not(.ac-card-skeleton)")];
  const btns = [...document.querySelectorAll(".ac-card .ac-btn")].map((b) => Math.round(b.getBoundingClientRect().height));
  return {
    cards: cards.length,
    header: (document.querySelector(".ac-header") || {}).textContent?.replace(/\s+/g, " ").trim().slice(0, 100),
    groups: [...document.querySelectorAll(".ac-group-title")].map((g) => g.textContent.trim()),
    avatars: [...document.querySelectorAll(".ac-avatar")].map((a) => a.textContent.trim()),
    minBtn: btns.length ? Math.min(...btns) : 0,
  };
});
console.log("cards:", ui.cards, "| groups:", JSON.stringify(ui.groups), "| avatars:", JSON.stringify(ui.avatars), "| min button h:", ui.minBtn);
console.log("header:", ui.header);

const before = await ev(() => JSON.parse(localStorage.getItem("dompet-jatah-v1")).expenses.length);
await ev(() => document.querySelector(".ac-card .ac-btn-accept").dispatchEvent(new MouseEvent("click", { bubbles: true })));
await sleep(2500);
const accepted = await ev(() => {
  const s = JSON.parse(localStorage.getItem("dompet-jatah-v1"));
  const last = s.expenses[s.expenses.length - 1];
  return {
    count: s.expenses.length,
    entry: last && { type: last.type, amount: last.amount, category: last.category, note: last.note, date: last.date, time: last.time },
    undo: !!document.querySelector(".toast-undo"),
    toastVisible: document.querySelector(".toast")?.classList.contains("visible"),
  };
});
console.log("ACCEPT:", before, "->", accepted.count, "| entry:", JSON.stringify(accepted.entry));
console.log("undo button rendered:", accepted.undo, "| toast visible:", accepted.toastVisible);

if (accepted.undo) {
  await ev(() => document.querySelector(".toast-undo").dispatchEvent(new MouseEvent("click", { bubbles: true })));
  await sleep(2600);
  const undone = await ev(async () => ({
    expenses: JSON.parse(localStorage.getItem("dompet-jatah-v1")).expenses.length,
    pending: (await window.__ac.getPendingTransactions()).count,
  }));
  console.log("UNDO -> expenses:", undone.expenses, "| pending restored:", undone.pending);
}

await ev(() => document.querySelector(".ac-card .ac-btn-ignore")?.dispatchEvent(new MouseEvent("click", { bubbles: true })));
await sleep(2200);
const ignState = await ev(async () => ({
  pending: (await window.__ac.getPendingTransactions()).count,
  undo: !!document.querySelector(".toast-undo"),
}));
console.log("IGNORE -> pending:", ignState.pending, "| undo offered:", ignState.undo);
if (ignState.undo) {
  await ev(() => document.querySelector(".toast-undo").dispatchEvent(new MouseEvent("click", { bubbles: true })));
  await sleep(2200);
  console.log("IGNORE UNDO -> pending:", await ev(async () => (await window.__ac.getPendingTransactions()).count));
}

console.log("page errors:", errs.length ? errs.slice(0, 4) : "none");
await browser.close();
