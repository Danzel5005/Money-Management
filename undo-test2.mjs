import { chromium } from "playwright";
const browser = await chromium.connectOverCDP("http://127.0.0.1:9333");
const page = browser.contexts()[0].pages()[0];
const ev = (fn, arg) => page.evaluate(fn, arg);
const sleep = (ms) => page.waitForTimeout(ms);
const ac = () => { window.__ac = window.Capacitor.Plugins.AutoCapture; return true; };

await ev(ac);
const state0 = await ev(async () => ({
  expenses: JSON.parse(localStorage.getItem("dompet-jatah-v1")).expenses.length,
  pending: (await window.__ac.getPendingTransactions()).count,
}));
console.log("before undo -> expenses:", state0.expenses, "| pending:", state0.pending);

const hasUndo = await ev(() => !!document.querySelector(".toast-undo"));
console.log("undo button present:", hasUndo);
if (hasUndo) {
  await ev(() => document.querySelector(".toast-undo").dispatchEvent(new MouseEvent("click", { bubbles: true })));
  await sleep(2800);
  await ev(ac);
  const state1 = await ev(async () => ({
    expenses: JSON.parse(localStorage.getItem("dompet-jatah-v1")).expenses.length,
    pending: (await window.__ac.getPendingTransactions()).count,
  }));
  console.log("after undo  -> expenses:", state1.expenses, "| pending:", state1.pending);
  console.log("UNDO CORRECT:", state1.expenses === state0.expenses - 1 && state1.pending === state0.pending + 1);
}

// Ignore + undo.
await ev(ac);
const ign = await ev(() => {
  const btn = document.querySelector(".ac-card .ac-btn-ignore");
  if (!btn) return false;
  btn.dispatchEvent(new MouseEvent("click", { bubbles: true }));
  return true;
});
await sleep(2400);
const afterIgnore = await ev(async () => ({ pending: (await window.__ac.getPendingTransactions()).count, undo: !!document.querySelector(".toast-undo") }));
console.log("ignore clicked:", ign, "| pending after:", afterIgnore.pending, "| undo offered:", afterIgnore.undo);
if (afterIgnore.undo) {
  await ev(() => document.querySelector(".toast-undo").dispatchEvent(new MouseEvent("click", { bubbles: true })));
  await sleep(2400);
  await ev(ac);
  console.log("after ignore-undo -> pending:", await ev(async () => (await window.__ac.getPendingTransactions()).count));
}
await ev(ac);
await ev(() => window.__ac.deleteAllPendingTransactions());
await browser.close();
