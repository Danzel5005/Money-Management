import { chromium } from "playwright";
const browser = await chromium.connectOverCDP("http://127.0.0.1:9333");
const page = browser.contexts()[0].pages()[0];
const ev = (fn, arg) => page.evaluate(fn, arg);
const sleep = (ms) => page.waitForTimeout(ms);
const ac = "window.__ac = window.Capacitor.Plugins.AutoCapture;";

await ev(() => {
  window.__ac = window.Capacitor.Plugins.AutoCapture;
  localStorage.setItem("dompet-jatah-v1", JSON.stringify({
    wallets: [{ id: "w1", name: "Dompet Utama", amount: 3000000, dailyAllowance: 100000, startDate: "2026-11-01" }],
    expenses: [], categories: { expense: ["Makanan","Lainnya"], income: ["Gaji","Lainnya"], specialExpense: [] },
    notifications: { enabled: true, times: ["10:00"] }, greeting: { header: "", footer: "" }
  }));
});
await ev(() => window.__ac.deleteAllPendingTransactions());
await ev(() => window.__ac.setDebugTestEnabled({ enabled: true }));
await ev(() => window.__ac.setMonitoredApp({ packageName: "com.gojek.gopay", enabled: true }));
await ev(() => window.__ac.injectTestNotification({ packageName: "com.gojek.gopay", title: "GoPay", text: "Pembayaran berhasil sebesar Rp25.000 di Kopi Kenangan" }));
await page.reload({ waitUntil: "networkidle" });
await sleep(2800);
await ev((s) => eval(s), ac);
await ev(() => document.querySelector('.bottom-item[data-view="inbox"]')?.click());
await sleep(1500);

const diag = await ev(() => ({
  hasInbox: !!document.querySelector(".ac-inbox"),
  hasOnboarding: !!document.querySelector(".ac-onboarding"),
  cards: document.querySelectorAll(".ac-card:not(.ac-card-skeleton)").length,
  acceptBtn: !!document.querySelector(".ac-card .ac-btn-accept"),
  empty: !!document.querySelector(".ac-empty"),
  body: document.querySelector(".page-content")?.innerHTML.slice(0, 200),
}));
console.log(JSON.stringify(diag, null, 1));
await page.screenshot({ path: "diag.png" });
await browser.close();
