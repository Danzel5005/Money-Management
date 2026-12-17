// Captures deterministic DOM + screenshots of every screen/state before and after
// the refactor, so "no behaviour change" is provable rather than asserted.
//
// Usage: node tools/parity/capture.mjs <outDir>
// Compare: node tools/parity/compare.mjs <beforeDir> <afterDir>

import { chromium } from "playwright";
import { mkdir, writeFile } from "node:fs/promises";
import path from "node:path";

const outDir = path.resolve(process.argv[2] || "tools/parity/out");
const BASE = process.env.PARITY_BASE || "http://127.0.0.1:5173/";

const day = (offset) => {
  const d = new Date();
  d.setDate(d.getDate() + offset);
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
};

const SEED = {
  wallets: [
    { id: "w1", name: "Dompet Utama", amount: 3000000, dailyAllowance: 100000, startDate: day(-20) },
    { id: "w2", name: "Dompet Jajan", amount: 750000, dailyAllowance: 25000, startDate: day(-20) },
    { id: "w3", name: "Dompet Darurat", amount: 5000000, dailyAllowance: 0, startDate: day(-20) },
  ],
  expenses: [
    { id: "e1", type: "expense", walletId: "w1", amount: 25000, category: "Makanan", note: "Makan siang", date: day(0), time: "12:30", timestamp: `${day(0)}T12:30:00` },
    { id: "e2", type: "expense", walletId: "w2", amount: 15000, category: "Transportasi", note: "", date: day(0), time: "08:10", timestamp: `${day(0)}T08:10:00` },
    { id: "e3", type: "expense", walletId: "w1", amount: 120000, category: "Belanja", note: "Belanja bulanan", date: day(-1), time: "17:00", timestamp: `${day(-1)}T17:00:00` },
    { id: "e4", type: "income", walletId: "w1", amount: 500000, category: "Bonus", note: "", date: day(-2), time: "09:00", timestamp: `${day(-2)}T09:00:00` },
    { id: "e5", type: "transfer", fromWalletId: "w1", toWalletId: "w2", amount: 200000, fee: 2500, note: "isi e-wallet", date: day(-3), time: "10:00", timestamp: `${day(-3)}T10:00:00`, createdAt: `${day(-3)}T10:00:00.000Z` },
    { id: "e6", type: "expense", walletId: "w1", amount: 2500, category: "Biaya Admin", note: "Biaya admin transfer", date: day(-3), time: "10:00", timestamp: `${day(-3)}T10:00:00`, linkedTransferId: "e5" },
    { id: "e7", type: "expense", walletId: "w3", amount: 900000, category: "Tagihan", note: "Servis motor", date: day(-8), time: "11:00", timestamp: `${day(-8)}T11:00:00` },
    { id: "e8", type: "expense", walletId: "w1", amount: 40000, category: "Hiburan", note: "", date: day(-12), time: "20:00", timestamp: `${day(-12)}T20:00:00` },
    { id: "e9", type: "expense", walletId: "w1", amount: 30000, category: "Makanan", note: "", date: day(-40), time: "12:00", timestamp: `${day(-40)}T12:00:00` },
  ],
  categories: { expense: ["Makanan", "Transportasi", "Belanja", "Tagihan", "Hiburan", "Lainnya", "Biaya Admin"], income: ["Gaji", "Bonus", "Lainnya"], specialExpense: ["Tagihan"] },
  notifications: { enabled: true, times: ["10:00", "15:00", "19:00", "23:00"] },
  greeting: { header: "", footer: "" },
  homeWalletId: "all",
  reportWalletId: "all",
  sidebarCollapsed: false,
};

const EMPTY = { wallets: [], expenses: [], categories: { expense: [], income: [], specialExpense: [] } };

const UUID_RE = /[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}/g;

let counter = 0;
const snapshot = async (page, name) => {
  console.log("snap " + name);
  counter += 1;
  const label = `${String(counter).padStart(2, "0")}-${name}`;
  const dom = await page.evaluate(() => {
    // Normalise volatile bits so two runs compare cleanly.
    const clone = document.body.cloneNode(true);
    clone.querySelectorAll(".toast").forEach((n) => n.classList.remove("visible"));
    clone.querySelectorAll("*").forEach((n) => n.removeAttribute("style"));
    return clone.innerHTML;
  });
  // The row created by the test uses the real clock, so mask just that one value.
  const stable = dom
    .replace(UUID_RE, "<uuid>")
    .replace(/\?t=\d+/g, "")
    .replace(/\d{2}\.\d{2}(?= · Dompet Utama · gaji sampingan)/, "<jam>")
    .replace(/\d{2}:\d{2}(?=:00)/, "<jam>");
  await writeFile(path.join(outDir, `${label}.html`), stable);
  await page.screenshot({ path: path.join(outDir, `${label}.png`), fullPage: false });
  return label;
};

const closeAll = async (page) => {
  for (let i = 0; i < 4; i += 1) {
    if ((await page.locator(".modal-backdrop").count()) === 0) break;
    await page.keyboard.press("Escape");
    await page.waitForTimeout(300);
  }
};

const tap = async (page, selector) => {
  await page.locator(selector).first().click();
  await page.waitForTimeout(380);
};

const run = async () => {
  await mkdir(outDir, { recursive: true });
  const browser = await chromium.launch();
  const results = [];
  const pageErrors = [];

  const seedPage = async ({ state, theme, font, viewport = { width: 412, height: 915 } }) => {
    const context = await browser.newContext({ viewport, reducedMotion: "reduce" });
    const page = await context.newPage();
    pageErrors.length = 0;
    page.on("pageerror", (error) => {
      pageErrors.push(error.message);
      console.error("PAGEERROR", error.message);
    });
    await page.addInitScript(
      ([s, t, f]) => {
        localStorage.setItem("dompet-jatah-v1", JSON.stringify(s));
        localStorage.setItem("dompet-jatah-theme", t);
        localStorage.setItem("dompet-jatah-font", f);
      },
      [state, theme, font],
    );
    page.on("dialog", (d) => d.accept());
    await page.goto(BASE);
    await page.waitForTimeout(450);
    return page;
  };

  // --- Empty install: onboarding -------------------------------------------
  {
    const page = await seedPage({ state: EMPTY, theme: "light", font: "md" });
    results.push(await snapshot(page, "setup"));
    await page.close();
  }

  // --- Seeded app, light ---------------------------------------------------
  {
    const page = await seedPage({ state: SEED, theme: "light", font: "md" });
    results.push(await snapshot(page, "beranda"));
    await tap(page, ".settings-button");
    results.push(await snapshot(page, "atur"));
    await closeAll(page);
    await tap(page, '.bottom-item[data-view="calendar"]');
    results.push(await snapshot(page, "kalender"));
    await tap(page, '.bottom-item[data-view="reports"]');
    results.push(await snapshot(page, "laporan"));
    await tap(page, '.bottom-item[data-view="inbox"]');
    results.push(await snapshot(page, "inbox"));
    await tap(page, '.bottom-item[data-view="home"]');
    results.push(await snapshot(page, "beranda-again"));
    await page.close();
  }

  // --- Dark theme ----------------------------------------------------------
  {
    const page = await seedPage({ state: SEED, theme: "dark", font: "md" });
    results.push(await snapshot(page, "beranda-dark"));
    await tap(page, '.bottom-item[data-view="calendar"]');
    results.push(await snapshot(page, "kalender-dark"));
    await tap(page, '.bottom-item[data-view="reports"]');
    results.push(await snapshot(page, "laporan-dark"));
    await page.close();
  }

  // --- Font steps ----------------------------------------------------------
  for (const font of ["xs", "sm", "lg", "xl"]) {
    const page = await seedPage({ state: SEED, theme: "light", font });
    results.push(await snapshot(page, `beranda-font-${font}`));
    await page.close();
  }

  // --- Landscape -----------------------------------------------------------
  {
    const page = await seedPage({ state: SEED, theme: "light", font: "md", viewport: { width: 915, height: 412 } });
    results.push(await snapshot(page, "beranda-landscape"));
    await page.close();
  }

  // --- Modals --------------------------------------------------------------
  {
    const page = await seedPage({ state: SEED, theme: "light", font: "md" });
    await tap(page, '.fab');
    results.push(await snapshot(page, "modal-pilih-transaksi"));
    await tap(page, '[data-action="open-expense"]');
    results.push(await snapshot(page, "modal-pengeluaran"));
    await page.locator('#expense-form [name="amount"]').fill("15000");
    await tap(page, '[data-action="select-toggle"][data-name="walletId"]');
    results.push(await snapshot(page, "modal-pengeluaran-select-dompet"));
    await tap(page, '[data-action="select-choose"][data-name="walletId"]');
    await closeAll(page);
    await tap(page, '.fab');
    await tap(page, '[data-action="open-transfer"]');
    results.push(await snapshot(page, "modal-transfer"));
    await page.locator('#transfer-form [name="amount"]').fill("50000");
    await tap(page, '[data-quick-amount="10000"]');
    results.push(await snapshot(page, "modal-transfer-quick"));
    await tap(page, '[data-action="toggle-transfer-date"]');
    results.push(await snapshot(page, "modal-transfer-tanggal"));
    await closeAll(page);
    await tap(page, ".settings-button");
    await tap(page, '[data-action="edit-wallet"]');
    results.push(await snapshot(page, "modal-dompet-form"));
    await tap(page, '[data-action="cancel-wallet-form"]');
    await tap(page, '[data-action="manage-categories"]');
    results.push(await snapshot(page, "modal-kategori"));
    await tap(page, '[data-action="add-category"]');
    results.push(await snapshot(page, "modal-kategori-form"));
    await tap(page, '[data-action="back-categories"]');
    await tap(page, '[data-action="back-wallets"]');
    await tap(page, '[data-action="open-backup"]');
    results.push(await snapshot(page, "modal-backup"));
    await closeAll(page);
    await tap(page, '[data-action="edit-greeting"]');
    results.push(await snapshot(page, "modal-sambutan"));
    await closeAll(page);
    await tap(page, ".settings-button");
    await tap(page, '[data-action="open-time-picker"]');
    results.push(await snapshot(page, "modal-time-picker"));
    await closeAll(page);
    await page.close();
  }

  // --- Confirmation flow ---------------------------------------------------
  {
    const page = await seedPage({ state: SEED, theme: "light", font: "md" });
    await page.locator('[data-edit="e1"]').first().click();
    await page.waitForTimeout(380);
    results.push(await snapshot(page, "modal-edit-transaksi"));
    await tap(page, '[data-action="delete-expense"]');
    results.push(await snapshot(page, "modal-konfirmasi-hapus"));
    await closeAll(page);
    await page.close();
  }

  // --- Interaction results: add expense persists ---------------------------
  {
    const page = await seedPage({ state: SEED, theme: "light", font: "md" });
    await tap(page, '.fab');
    await tap(page, '[data-action="open-income"]');
    await page.locator('#expense-form [name="amount"]').fill("123000");
    await page.locator('#expense-form [name="note"]').fill("gaji sampingan");
    await page.locator('#expense-form button[type="submit"]').click();
    await page.waitForTimeout(380);
    results.push(await snapshot(page, "setelah-tambah-pemasukan"));
    const stored = await page.evaluate(() => JSON.parse(localStorage.getItem("dompet-jatah-v1")));
    const last = stored.expenses[stored.expenses.length - 1];
    await writeFile(
      path.join(outDir, "state-after-income.json"),
      JSON.stringify(
        {
          count: stored.expenses.length,
          last: {
            type: last.type,
            walletId: last.walletId,
            amount: last.amount,
            category: last.category,
            note: last.note,
            date: last.date,
            hasTime: /^\d{2}:\d{2}$/.test(last.time),
            timestampShape: /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:00$/.test(last.timestamp),
          },
        },
        null,
        2,
      ),
    );
    await page.close();
  }

  // --- Power-user state: 6 wallets, over budget ----------------------------
  {
    const big = {
      ...SEED,
      wallets: [
        ...SEED.wallets,
        { id: "w4", name: "Investasi", amount: 1000000, dailyAllowance: 5000, startDate: day(-3) },
        { id: "w5", name: "Kos", amount: 0, dailyAllowance: 0, startDate: day(-10) },
        { id: "w6", name: "Dana Darurat", amount: 9000000, dailyAllowance: 10000, startDate: day(-2) },
      ],
      expenses: [
        ...SEED.expenses,
        { id: "x1", type: "expense", walletId: "w4", amount: 950000, category: "Belanja", note: "", date: day(0), time: "13:00", timestamp: `${day(0)}T13:00:00` },
        { id: "x2", type: "expense", walletId: "w2", amount: 900000, category: "Hiburan", note: "", date: day(0), time: "14:00", timestamp: `${day(0)}T14:00:00` },
      ],
    };
    const page = await seedPage({ state: big, theme: "light", font: "md" });
    results.push(await snapshot(page, "beranda-over-budget"));
    await tap(page, '[data-action="wallet-stack-open"]');
    await page.waitForTimeout(400);
    results.push(await snapshot(page, "beranda-dompet-terbuka"));
    await tap(page, '[data-action="wallet-stack-pick"][data-id="w2"]');
    await page.waitForTimeout(500);
    results.push(await snapshot(page, "beranda-dompet-terpilih"));
    await page.close();
  }

  // --- Settings interactions that write preferences ------------------------
  // These live outside the page markup, so a broken handler still renders a
  // correct snapshot; the assertions below are what actually catch a regression.
  {
    const page = await seedPage({ state: SEED, theme: "light", font: "md" });
    await tap(page, ".settings-button");
    await tap(page, '[data-ac-theme="dark"]');
    const theme = await page.evaluate(() => ({
      attr: document.documentElement.getAttribute("data-theme"),
      stored: localStorage.getItem("dompet-jatah-theme"),
    }));
    await writeFile(path.join(outDir, "settings-theme.json"), JSON.stringify(theme, null, 2));
    await tap(page, '[data-ac-theme="light"]');
    await tap(page, '[data-ac-font="lg"]');
    const font = await page.evaluate(() => ({
      stored: localStorage.getItem("dompet-jatah-font"),
      scale: getComputedStyle(document.documentElement).getPropertyValue("--font-scale").trim(),
    }));
    await writeFile(path.join(outDir, "settings-font.json"), JSON.stringify(font, null, 2));
    await tap(page, '[data-action="toggle-notifications"]');
    const notify = await page.evaluate(() => JSON.parse(localStorage.getItem("dompet-jatah-v1")).notifications);
    await writeFile(path.join(outDir, "settings-notify-toggle.json"), JSON.stringify(notify, null, 2));
    await page.close();
  }

  // --- Notifications schedule editing -------------------------------------
  {
    const page = await seedPage({ state: SEED, theme: "light", font: "md" });
    await tap(page, ".settings-button");
    await tap(page, '[data-action="open-time-picker"]');
    await tap(page, '[data-action="time-preset"][data-value="06:00"]');
    await tap(page, '[data-action="confirm-time-picker"]');
    const times = await page.evaluate(() => JSON.parse(localStorage.getItem("dompet-jatah-v1")).notifications.times);
    await writeFile(path.join(outDir, "settings-times.json"), JSON.stringify(times, null, 2));
    await tap(page, '[data-action="reset-times"]');
    const reset = await page.evaluate(() => JSON.parse(localStorage.getItem("dompet-jatah-v1")).notifications);
    await writeFile(path.join(outDir, "settings-times-reset.json"), JSON.stringify(reset, null, 2));
    await page.close();
  }

  // --- Reports interactions ------------------------------------------------
  {
    const page = await seedPage({ state: SEED, theme: "light", font: "md" });
    await tap(page, '.bottom-item[data-view="reports"]');
    await tap(page, '[data-action="report-period"][data-period="month"]');
    results.push(await snapshot(page, "laporan-bulan"));
    await tap(page, '[data-action="report-period"][data-period="year"]');
    results.push(await snapshot(page, "laporan-tahun"));
    await tap(page, '[data-report-type="income"]');
    results.push(await snapshot(page, "laporan-filter-pemasukan"));
    await tap(page, '[data-report-type="transfer"]');
    results.push(await snapshot(page, "laporan-filter-transfer"));
    await tap(page, '[data-action="select-toggle"][data-name="reportWalletId"]');
    results.push(await snapshot(page, "laporan-select-dompet"));
    await page.close();
  }

  // --- Calendar month navigation ------------------------------------------
  {
    const page = await seedPage({ state: SEED, theme: "light", font: "md" });
    await tap(page, '.bottom-item[data-view="calendar"]');
    await tap(page, '[data-action="prev-month"]');
    results.push(await snapshot(page, "kalender-bulan-lalu"));
    await tap(page, '[data-action="next-month"]');
    results.push(await snapshot(page, "kalender-bulan-ini"));
    await page.locator(".calendar-day").nth(3).click();
    await page.waitForTimeout(380);
    results.push(await snapshot(page, "kalender-tanggal-terpilih"));
    await page.close();
  }

  await browser.close();
  await writeFile(path.join(outDir, "_manifest.json"), JSON.stringify(results, null, 2));
  if (pageErrors.length) {
    console.error(`\n${pageErrors.length} uncaught page error(s): ${[...new Set(pageErrors)].join(" | ")}`);
    process.exit(1);
  }
  console.log(`captured ${results.length} states into ${outDir}`);
};

run().catch((error) => {
  console.error(error);
  process.exit(1);
});







