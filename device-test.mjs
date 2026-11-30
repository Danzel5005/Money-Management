import { chromium } from "playwright";

const browser = await chromium.connectOverCDP("http://127.0.0.1:9333");
const ctx = browser.contexts()[0];
const page = ctx.pages()[0];
console.log("attached to:", await page.title(), "|", page.url());

const evaluate = (fn, arg) => page.evaluate(fn, arg);

// Reach the bridge the same way the app does.
await evaluate(() => {
  window.__ac = window.Capacitor?.Plugins?.AutoCapture || null;
});
const bridgeOk = await evaluate(() => Boolean(window.__ac));
console.log("bridge reachable:", bridgeOk);
if (!bridgeOk) { await browser.close(); process.exit(1); }

// 1. Turn on GoPay monitoring.
const apps = await evaluate(async () => (await window.__ac.getMonitoredApps()).apps);
console.log("apps:", apps.map((a) => `${a.label}:${a.enabled}`).join(", "));
await evaluate(() => window.__ac.setMonitoredApp({ packageName: "com.gojek.gopay", enabled: true }));
const after = await evaluate(async () => (await window.__ac.getMonitoredApps()).apps.find((a) => a.packageName === "com.gojek.gopay").enabled);
console.log("1. gopay enabled after toggle:", after);

// 2. Enable the debug test path and inject a real-shaped notification.
await evaluate(() => window.__ac.setDebugTestEnabled({ enabled: true }));
const injected = await evaluate(() => window.__ac.injectTestNotification({
  packageName: "com.gojek.gopay",
  title: "GoPay",
  text: "Pembayaran berhasil sebesar Rp25.000 di Kopi Kenangan",
}));
console.log("2. injected stored:", injected.stored, JSON.stringify(injected.transaction && { amount: injected.transaction.amount, type: injected.transaction.type, merchant: injected.transaction.merchant, conf: injected.transaction.confidence }));

// 3. Exact duplicate must be rejected.
const dupe = await evaluate(() => window.__ac.injectTestNotification({
  packageName: "com.gojek.gopay",
  title: "GoPay",
  text: "Pembayaran berhasil sebesar Rp25.000 di Kopi Kenangan",
}));
console.log("3. duplicate rejected (stored=false):", dupe.stored === false);

// 4. OTP and promo must not be stored.
const otp = await evaluate(() => window.__ac.injectTestNotification({ packageName: "com.gojek.gopay", title: "GoPay", text: "Kode OTP kamu adalah 123456" }));
const promo = await evaluate(() => window.__ac.injectTestNotification({ packageName: "com.gojek.gopay", title: "GoPay", text: "Promo cashback hingga Rp50.000 untukmu! Klaim sekarang." }));
console.log("4. otp rejected:", otp.stored === false, "| promo rejected:", promo.stored === false);

// 5. Pending list.
const pending = await evaluate(() => window.__ac.getPendingTransactions());
console.log("5. pending count:", pending.count, JSON.stringify(pending.transactions.map((t) => ({ amount: t.amount, type: t.type, label: t.sourceLabel }))));

// 6. Accept twice: exactly one claim succeeds.
const id = pending.transactions[0].id;
const first = await evaluate((id) => window.__ac.acceptTransaction({ id }), id);
const second = await evaluate((id) => window.__ac.acceptTransaction({ id }), id);
console.log("6. accept#1:", first.accepted, "| accept#2:", second.accepted, "| reason:", second.reason);

// 7. Parser test harness.
const parserRun = await evaluate(() => window.__ac.runParserTest({ packageName: "id.dana", title: "DANA", text: "Pembayaran Rp75.500 berhasil ke Toko Berkah" }));
console.log("7. parserTest matched:", parserRun.matched, JSON.stringify(parserRun.transaction && { amount: parserRun.transaction.amount, type: parserRun.transaction.type }));

// 8. Ignore then restore.
const pending2 = await evaluate(() => window.__ac.getPendingTransactions());
let ignoreResult = null, restoreResult = null;
if (pending2.count) {
  const id2 = pending2.transactions[0].id;
  ignoreResult = await evaluate((id) => window.__ac.ignoreTransaction({ id }), id2);
  restoreResult = await evaluate((id) => window.__ac.restoreTransaction({ id }), id2);
}
console.log("8. ignore:", JSON.stringify(ignoreResult), "restore:", JSON.stringify(restoreResult));

// 9. Merchant learning.
await evaluate(() => window.__ac.learnMerchantRule({ merchant: "Kopi Kenangan", category: "Makanan" }));
await evaluate(() => window.__ac.learnMerchantRule({ merchant: "Kopi Kenangan", category: "Makanan" }));
const finalPending = await evaluate(() => window.__ac.getPendingTransactions());
console.log("9. after learning, pending:", finalPending.count);

await browser.close();
