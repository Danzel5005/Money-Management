import { FinanceExport, isNativePlatform } from "./native.js";
import { toDateKey } from "./budget.js";
import { showToast } from "./dom.js";
import { state, ui } from "./store.js";
import { dateLabel, escapeHTML, rupiah } from "./ui.js";

/**
 * Report export: the same rows the Laporan screen lists, as a PDF.
 *
 * On Android the native side builds and shares the file; in a browser the same
 * markup is sent to the print dialog, which is the only PDF path available.
 */

export function reportRangeKeys() {
  if (ui.reportRange === "today") {
    const key = toDateKey(ui.today);
    return { from: key, to: key };
  }
  if (ui.reportRange === "month") return { from: `${toDateKey(ui.today).slice(0, 7)}-01`, to: toDateKey(ui.today) };
  return { from: ui.reportFrom, to: ui.reportTo };
}

export function reportEntries() {
  const { from, to } = reportRangeKeys();
  const walletFilter = ui.reportWalletId === "all" ? null : ui.reportWalletId;
  return state.expenses.filter((entry) => entry.date >= from && entry.date <= to && (
    !walletFilter ||
    (entry.type === "transfer"
      ? entry.fromWalletId === walletFilter || entry.toWalletId === walletFilter
      : entry.walletId === walletFilter)
  ));
}

export function exportReportPdf() {
  const entries = reportEntries();
  const timeOf = (entry) => new Date(`${entry.date}T${entry.time || "12:00"}`);
  const rows = entries.map((entry) => ({
    type: entry.type === "income" ? "Pemasukan" : entry.type === "transfer" ? "Transfer" : "Pengeluaran",
    date: `${dateLabel(timeOf(entry), { day: "2-digit", month: "short", year: "numeric" })} ${entry.time || ""}`.trim(),
    category: entry.type === "transfer" ? "Transfer" : entry.category,
    wallet: entry.type === "transfer"
      ? `${state.wallets.find((wallet) => wallet.id === entry.fromWalletId)?.name || "Dompet"} → ${state.wallets.find((wallet) => wallet.id === entry.toWalletId)?.name || "Dompet"}`
      : state.wallets.find((wallet) => wallet.id === entry.walletId)?.name || "Dompet",
    note: entry.note || "-",
    amount: rupiah(entry.amount),
  }));
  const income = entries.filter((entry) => entry.type === "income").reduce((sum, entry) => sum + entry.amount, 0);
  const expense = entries.filter((entry) => entry.type === "expense").reduce((sum, entry) => sum + entry.amount, 0);
  const { from, to } = reportRangeKeys();
  const walletLabel = ui.reportWalletId === "all" ? "Semua Dompet" : state.wallets.find((wallet) => wallet.id === ui.reportWalletId)?.name || "Semua Dompet";
  const report = { rows, from, to, walletLabel, totalIncome: rupiah(income), totalExpense: rupiah(expense), difference: rupiah(income - expense) };
  if (isNativePlatform()) {
    FinanceExport.exportPdf({ report }).catch((error) => {
      console.error("Laporan PDF tidak dapat dibagikan.", error);
      showToast("Laporan PDF tidak dapat dibuat.");
    });
    return;
  }
  const printWindow = window.open("", "_blank");
  if (!printWindow) {
    showToast("Izinkan pop-up untuk menyiapkan PDF.");
    return;
  }
  printWindow.document.write(buildPrintableReport(report));
  printWindow.document.close();
  printWindow.focus();
  printWindow.print();
}

export function buildPrintableReport(report) {
  const table = (type) => report.rows.filter((row) => row.type === type).map((row) => `<tr><td>${escapeHTML(row.date)}</td><td>${escapeHTML(row.category)}</td><td>${escapeHTML(row.wallet)}</td><td>${escapeHTML(row.note)}</td><td>${escapeHTML(row.amount)}</td></tr>`).join("");
  return `<!doctype html><html lang="id"><meta charset="utf-8"><title>Laporan keuangan</title><style>body{font:12px Arial,sans-serif;color:#222}h1{font-size:20px}table{width:100%;border-collapse:collapse;margin:12px 0 24px}th,td{border:1px solid #bbb;padding:6px;text-align:left}th:last-child,td:last-child{text-align:right}.totals{margin-top:24px;text-align:right}</style><h1>Laporan keuangan</h1><p>${escapeHTML(report.from)} - ${escapeHTML(report.to)} · ${escapeHTML(report.walletLabel)}</p><h2>Pemasukan</h2><table><thead><tr><th>Tanggal & jam</th><th>Kategori</th><th>Dompet</th><th>Keterangan</th><th>Nominal</th></tr></thead><tbody>${table("Pemasukan")}</tbody></table><h2>Pengeluaran</h2><table><thead><tr><th>Tanggal & jam</th><th>Kategori</th><th>Dompet</th><th>Keterangan</th><th>Nominal</th></tr></thead><tbody>${table("Pengeluaran")}</tbody></table><h2>Transfer</h2><table><thead><tr><th>Tanggal & jam</th><th>Kategori</th><th>Dompet</th><th>Keterangan</th><th>Nominal</th></tr></thead><tbody>${table("Transfer")}</tbody></table><div class="totals">Total pemasukan: ${report.totalIncome}<br>Total pengeluaran: ${report.totalExpense}<br>Selisih: ${report.difference}</div></html>`;
}
