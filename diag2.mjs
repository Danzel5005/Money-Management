import { chromium } from "playwright";
const browser = await chromium.connectOverCDP("http://127.0.0.1:9333");
const page = browser.contexts()[0].pages()[0];
const sleep = (ms) => page.waitForTimeout(ms);

await page.evaluate(() => {
  window.__ac = window.Capacitor.Plugins.AutoCapture;
  localStorage.setItem("dompet-jatah-v1", JSON.stringify({
    wallets: [{ id: "w1", name: "Dompet Utama", amount: 3000000, dailyAllowance: 100000, startDate: "2026-11-01" }],
    expenses: [], categories: { expense: ["Makanan","Lainnya"], income: ["Gaji","Lainnya"], specialExpense: [] },
    notifications: { enabled: true, times: ["10:00"] }, greeting: { header: "", footer: "" }
  }));
});
await sleep(300);
await page.evaluate(() => window.__ac.deleteAllPendingTransactions());
await page.evaluate(() => window.__ac.setDebugTestEnabled({ enabled: true }));
await page.evaluate(() => window.__ac.setMonitoredApp({ packageName: "com.gojek.gopay", enabled: true }));
await sleep(300);
await page.evaluate(() => window.__ac.injectTestNotification({ packageName: "com.gojek.gopay", title: "GoPay", text: "Pembayaran berhasil sebesar Rp25.000 di Kopi Kenangan" }));
await sleep(300);

await page.reload({ waitUntil: "domcontentloaded" });
await sleep(3500);

await page.evaluate(() => document.querySelector('.bottom-item[data-view="inbox"]')?.click());
await sleep(2000);

const diag = await page.evaluate(() => ({
  hasInbox: !!document.querySelector(".ac-inbox"),
  onboarding: !!document.querySelector(".ac-onboarding"),
  cards: document.querySelectorAll(".ac-card:not(.ac-card-skeleton)").length,
  acceptBtn: !!document.querySelector(".ac-card .ac-btn-accept"),
  empty: !!document.querySelector(".ac-empty"),
  activeView: [...document.querySelectorAll(".bottom-item")].find((b) => b.classList.contains("active"))?.textContent?.trim(),
}));
console.log("DIAG:", JSON.stringify(diag));
await browser.close();
