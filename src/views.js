import { getWalletDailyAllowance, getWalletDisplay, getWalletStatus, getWorstStatus, toDateKey } from "./budget.js";
import { dateLabel, escapeHTML, expenseRow, icon, monthLabel, rupiah, selectField, statusBadge, walletStack } from "./ui.js";

const sumAmount = (entries) => entries.reduce((sum, entry) => sum + entry.amount, 0);

export function renderHome(view) {
  const { state, calendarBudget: allBudget, greeting } = view;
  // Beranda selalu meringkas seluruh dompet; filter dompet hanya ada di Laporan.
  const entries = state.expenses;
  const recentExpenses = entries.filter((item) => item.type === "expense").sort((a, b) => b.timestamp.localeCompare(a.timestamp)).slice(0, 4);
  const recentIncome = entries.filter((item) => item.type === "income").sort((a, b) => b.timestamp.localeCompare(a.timestamp)).slice(0, 4);
  const spentPercent = allBudget.totalSpent / Math.max(allBudget.totalBalance + allBudget.totalSpent - allBudget.totalIncome, 1);
  const allWallets = view.allWallets;
  const overBudgetWarning = allWallets
    .filter((wallet) => wallet.status === "over")
    .map((wallet) => `<span><b>[${escapeHTML(wallet.name)}]</b> Kamu keluar jatah. Uangmu sekarang cukup untuk sekitar ${wallet.remainingDays} hari lagi.</span>`)
    .join("<br>");

  return `<div class="page-heading"><div class="greeting"><p class="eyebrow">RINGKASAN DOMPET</p><div class="greeting-line"><h1>${escapeHTML(greeting.header)}</h1><button class="icon-button pencil-button" type="button" data-action="edit-greeting" aria-label="Ubah teks sambutan">${icon("edit", 17)}</button></div><p class="muted">${escapeHTML(greeting.footer)}</p></div><div class="page-heading-actions"><button class="text-button" data-action="settings">${icon("edit", 16)} Atur dompet</button></div></div>
    ${overBudgetWarning ? `<div class="alert alert-over"><span class="alert-icon">!</span><p>${overBudgetWarning}</p></div>` : ""}
    <div class="dashboard-grid">
      <section class="card balance-card">
        <div class="card-topline">
          <span class="card-label">TOTAL SALDO</span>
            <span class="balance-icon">${icon("wallet", 18)}</span>
    </div>

    <div class="balance-value">
      ${rupiah(allBudget.totalBalance)}
    </div>

    <div class="balance-meta">
      <span class="positive-dot">
        </span>${allBudget.remainingDays ? `Cukup sekitar <b>${allBudget.remainingDays} hari lagi</b>` : "Jatah harian sudah terpakai"}
    </div>

    <div class="balance-divider"></div>
    <div class="balance-foot">
      <span>${allWallets.length} dompet</span>
      <span>Perkiraan habis 
        ${dateLabel(allBudget.expectedExhaustionDate, { day: "numeric", month: "short", year: "numeric" })}</span>
    </div>
    
    <div class="balance-progress">
      <i style="width:${Math.max(0, 100 - spentPercent * 100)}%"></i>
    </div></section>
      <div class="dashboard-full">${walletStack(view)}</div>
      <section class="card recent-card"><div class="section-title"><h2>Pengeluaran terbaru</h2><button class="link-button" data-view="reports">Lihat semua ${icon("arrow", 15)}</button></div>${recentExpenses.length ? `<div class="expense-list compact-list">${recentExpenses.map((entry) => expenseRow(entry, state.wallets)).join("")}</div>` : `<div class="empty-inline"><span class="empty-icon">${icon("wallet", 21)}</span><div><b>Belum ada pengeluaran</b><small>Catat yang pertama, biar jatahmu terpantau.</small></div></div><button class="link-button empty-action" type="button" data-action="open-expense">Catat pengeluaran pertama</button>`}</section>
      <section class="card recent-card"><div class="section-title"><h2>Pemasukan terbaru</h2><button class="link-button" data-view="reports">Lihat semua ${icon("arrow", 15)}</button></div>${recentIncome.length ? `<div class="expense-list compact-list">${recentIncome.map((entry) => expenseRow(entry, state.wallets)).join("")}</div>` : `<div class="empty-inline"><span class="empty-icon">${icon("wallet", 21)}</span><div><b>Belum ada pemasukan</b><small>Pemasukan yang kamu catat akan tampil di sini.</small></div></div><button class="link-button empty-action" type="button" data-action="open-income">Catat pemasukan pertama</button>`}</section>
    </div>`;
}

export function renderCalendar(view) {
  const { state, today, calendarDate, calendarBudget } = view;
  const year = calendarDate.getFullYear();
  const month = calendarDate.getMonth();
  const firstDay = new Date(year, month, 1).getDay();
  const days = new Date(year, month + 1, 0).getDate();
  const monthKey = `${year}-${String(month + 1).padStart(2, "0")}`;
  const selectedKey = state.selectedDate || toDateKey(today);
  const todayKey = toDateKey(today);
  const expectedEndKey = toDateKey(calendarBudget.expectedExhaustionDate);
  const week = ["Min", "Sen", "Sel", "Rab", "Kam", "Jum", "Sab"];
  const special = state.categories.specialExpense || [];
  const statusNames = { safe: "Aman", near: "Hampir habis", over: "Keluar jatah", empty: "Habis" };

  // Saldo kumulatif per dompet dihitung sekali (bukan per sel) agar kalender tetap ringan.
  const deltasByWallet = new Map(state.wallets.map((wallet) => [wallet.id, new Map()]));
  for (const entry of state.expenses) {
    if (entry.type === "transfer") {
      const from = deltasByWallet.get(entry.fromWalletId);
      const to = deltasByWallet.get(entry.toWalletId);
      if (from) from.set(entry.date, (from.get(entry.date) || 0) - entry.amount);
      if (to) to.set(entry.date, (to.get(entry.date) || 0) + entry.amount);
      continue;
    }
    const bucket = deltasByWallet.get(entry.walletId);
    if (!bucket) continue;
    bucket.set(entry.date, (bucket.get(entry.date) || 0) + (entry.type === "income" ? entry.amount : -entry.amount));
  }
  const balanceAt = (wallet, key) => {
    let balance = wallet.amount;
    for (const [date, delta] of deltasByWallet.get(wallet.id)) if (date <= key) balance += delta;
    return balance;
  };
  const byDate = new Map();
  for (const entry of state.expenses) {
    if (entry.type !== "expense") continue;
    const bucket = byDate.get(entry.date);
    if (bucket) bucket.push(entry);
    else byDate.set(entry.date, [entry]);
  }
  const cells = [];
  for (let blank = 0; blank < firstDay; blank += 1) cells.push('<span class="calendar-blank"></span>');
  for (let day = 1; day <= days; day += 1) {
    const key = `${monthKey}-${String(day).padStart(2, "0")}`;
    const expenses = byDate.get(key) || [];
    const total = sumAmount(expenses);
    const dayDate = new Date(year, month, day);
    const status = getWorstStatus(state.wallets.map((wallet) => {
      const allowance = getWalletDailyAllowance(wallet, dayDate);
      const quotaSpent = expenses
        .filter((item) => item.walletId === wallet.id && !special.includes(item.category))
        .reduce((sum, item) => sum + item.amount, 0);
      return getWalletStatus(balanceAt(wallet, key), allowance - quotaSpent, quotaSpent, allowance);
    }));
    const isToday = key === todayKey;
    const isSelected = key === selectedKey;
    const inBalancePeriod = calendarBudget.remaining > 0 && key >= todayKey && key <= expectedEndKey;
    const statusDescription = expenses.length ? statusNames[status] : key > todayKey ? "Belum terjadi" : "Tidak ada transaksi";
    cells.push(`<button class="calendar-day ${expenses.length ? `day-${status}` : ""} ${isToday ? "is-today" : ""} ${isSelected ? "is-selected" : ""} ${key > todayKey ? "is-future" : ""} ${inBalancePeriod ? "is-balance-period" : ""}" data-date="${key}" aria-label="${day} ${monthLabel(calendarDate)}, ${statusDescription}${expenses.length ? `, pengeluaran ${rupiah(total)}` : ""}${inBalancePeriod ? ", periode saldo bertahan" : ""}" aria-pressed="${isSelected}">${day}${expenses.length ? `<i class="calendar-status-dot status-dot-${status}" aria-hidden="true"></i>` : ""}</button>`);
  }
  const selectedExpenses = (byDate.get(selectedKey) || []).sort((a, b) => b.timestamp.localeCompare(a.timestamp));

  return `<div class="page-heading"><div><p class="eyebrow">JEJAK PENGELUARAN</p><h1>Kalender</h1><p class="muted">Lihat status belanja dan perkiraan periode saldo bertahan.</p></div></div>
    <div class="calendar-layout"><section class="card calendar-card"><div class="calendar-head"><button class="icon-button" data-action="prev-month" aria-label="Bulan sebelumnya">${icon("left")}</button><h2>${monthLabel(calendarDate)}</h2><button class="icon-button" data-action="next-month" aria-label="Bulan berikutnya">${icon("right")}</button></div><div class="calendar-grid calendar-weekdays">${week.map((day) => `<span>${day}</span>`).join("")}</div><div class="calendar-grid">${cells.join("")}</div><div class="calendar-legend"><span><i class="legend-safe"></i>Aman</span><span><i class="legend-near"></i>Hampir habis</span><span><i class="legend-over"></i>Keluar jatah</span><span><i class="legend-empty"></i>Habis</span><span><i class="legend-balance-period"></i>Periode saldo bertahan</span></div></section>
      <section class="card selected-day-card"><p class="eyebrow">RINCIAN HARI</p><h2>${dateLabel(new Date(`${selectedKey}T12:00:00`), { weekday: "long", day: "numeric", month: "long", year: "numeric" })}</h2><div class="selected-total"><span>Total pengeluaran</span><b>${rupiah(sumAmount(selectedExpenses))}</b></div>${selectedExpenses.length ? `<div class="expense-list">${selectedExpenses.map((entry) => expenseRow(entry, state.wallets)).join("")}</div>` : `<div class="empty-inline"><span class="empty-icon">${icon("calendar", 20)}</span><div><b>Belum ada catatan</b><small>Mulai pantau hari ini dengan mencatat transaksi.</small></div></div><button class="outline-button" type="button" data-action="add-expense">Catat transaksi</button>`}</section>
    </div>`;
}

export function renderReports(view) {
  const { state, today, reportBudget: budget, reportType = "all", reportPeriod = "week" } = view;
  const monthKey = toDateKey(today).slice(0, 7);
  const todayKey = toDateKey(today);
  const ids = new Set(budget.wallets.map((wallet) => wallet.id));
  const allEntries = state.expenses.filter((entry) => entry.type === "transfer"
    ? ids.has(entry.fromWalletId) || ids.has(entry.toWalletId)
    : ids.has(entry.walletId));
  const expenseEntries = allEntries.filter((entry) => entry.type === "expense");
  const incomeEntries = allEntries.filter((entry) => entry.type === "income");
  const periodStart = new Date(today);
  if (reportPeriod === "week") periodStart.setDate(today.getDate() - 6);
  else if (reportPeriod === "month") periodStart.setDate(1);
  else periodStart.setMonth(0, 1);
  const periodStartKey = toDateKey(periodStart);
  const inPeriod = (entry) => entry.date >= periodStartKey && entry.date <= todayKey;
  const periodExpenses = expenseEntries.filter(inPeriod);
  const periodIncome = incomeEntries.filter(inPeriod);
  const categories = state.categories.expense.map((category) => ({
    category,
    total: periodExpenses.filter((expense) => expense.category === category).reduce((sum, expense) => sum + expense.amount, 0),
  })).filter((item) => item.total > 0).sort((a, b) => b.total - a.total);
  const chartItems = reportPeriod === "year"
    ? Array.from({ length: today.getMonth() + 1 }, (_, index) => {
      const date = new Date(today.getFullYear(), index, 1);
      const key = toDateKey(date).slice(0, 7);
      return { label: new Intl.DateTimeFormat("id-ID", { month: "short" }).format(date), total: periodExpenses.filter((entry) => entry.date.startsWith(key)).reduce((sum, entry) => sum + entry.amount, 0) };
    })
    : reportPeriod === "month"
      ? Array.from({ length: Math.ceil(today.getDate() / 7) }, (_, index) => {
        const from = index * 7 + 1;
        const to = Math.min(from + 6, today.getDate());
        return { label: `${from}–${to}`, total: periodExpenses.filter((entry) => {
          const day = Number(entry.date.slice(-2));
          return day >= from && day <= to;
        }).reduce((sum, entry) => sum + entry.amount, 0) };
      })
      : Array.from({ length: 7 }, (_, index) => {
        const date = new Date(today);
        date.setDate(today.getDate() - 6 + index);
        const key = toDateKey(date);
        return { label: new Intl.DateTimeFormat("id-ID", { weekday: "short" }).format(date), total: periodExpenses.filter((entry) => entry.date === key).reduce((sum, entry) => sum + entry.amount, 0) };
      });
  const maxChartValue = Math.max(1, ...chartItems.map((item) => item.total));
  const periodLabel = { week: "7 hari terakhir", month: monthLabel(today), year: String(today.getFullYear()) }[reportPeriod] || "7 hari terakhir";
  const walletChoices = [{ value: "all", label: "Semua Dompet" }, ...view.allWallets.map((wallet) => ({ value: wallet.id, label: wallet.name }))];
  // Daftar transaksi dibatasi agar tetap ringan saat catatan bertambah banyak.
  const visibleTransactions = [...allEntries].filter((entry) =>
    reportType === "all" ||
    (reportType === "income" && entry.type === "income") ||
    (reportType === "expense" && entry.type === "expense") ||
    (reportType === "transfer" && entry.type === "transfer")
  ).sort((a, b) => b.timestamp.localeCompare(a.timestamp));
  const shown = visibleTransactions.slice(0, view.listLimit);

  return `<div class="page-heading"><div><p class="eyebrow">KENALI POLA BELANJAMU</p><h1>Laporan</h1><p class="muted">Ringkasan pengeluaran yang bantu kamu ambil kendali.</p></div><div class="page-heading-actions">${selectField("reportWalletId", view.reportWalletId, walletChoices, { ariaLabel: "Pilih dompet untuk laporan", className: "heading-select" })}</div></div>
    <div class="report-period" role="group" aria-label="Periode laporan">${[
      { value: "week", label: "7 hari" }, { value: "month", label: "Bulan ini" }, { value: "year", label: "Tahun ini" },
    ].map(({ value, label }) => `<button type="button" class="${reportPeriod === value ? "is-selected" : ""}" data-action="report-period" data-period="${value}" data-id="${value}" aria-pressed="${reportPeriod === value}">${label}</button>`).join("")}</div>
    <div class="report-stats"><section class="card stat-card"><span>Pengeluaran · ${escapeHTML(periodLabel)}</span><b>${rupiah(sumAmount(periodExpenses))}</b></section><section class="card stat-card"><span>Pemasukan · ${escapeHTML(periodLabel)}</span><b>${rupiah(sumAmount(periodIncome))}</b></section></div>
    <section class="card chart-card report-chart"><div class="section-title"><div><h2>Pengeluaran</h2><p class="muted">${escapeHTML(periodLabel)}</p></div><span class="chart-total">${rupiah(sumAmount(periodExpenses))}</span></div><div class="bar-chart" role="img" aria-label="Grafik pengeluaran: ${chartItems.map(({ label, total }) => `${escapeHTML(label)} ${rupiah(total)}`).join(", ")}">${chartItems.map(({ label, total }) => `<div class="bar-column" aria-hidden="true"><div class="bar-rail"><i style="height:${total ? Math.max(6, total / maxChartValue * 100) : 0}%"></i></div><span>${escapeHTML(label)}</span></div>`).join("")}</div></section>
    <section class="card chart-card category-card"><div class="section-title"><div><h2>Kategori terbanyak</h2><p class="muted">${escapeHTML(periodLabel)}</p></div></div>${categories.length ? `<ol class="category-list">${categories.map(({ category, total }) => `<li class="category-item"><span>${escapeHTML(category)}</span><b>${rupiah(total)}</b></li>`).join("")}</ol>` : `<div class="empty-inline"><span class="empty-icon">${icon("chart", 20)}</span><div><b>Belum ada pengeluaran</b><small>Catat transaksi untuk mulai melihat pola.</small></div></div><button class="outline-button" type="button" data-action="add-expense">Catat transaksi</button>`}</section>
    <section class="card per-wallet-card"><div class="section-title">
    <div>
      <h2>Per dompet</h2>
        <p class="muted">Jatah, pengeluaran, dan sisa tiap dompet.</p>
    </div>
    <span class="period-chip">${budget.wallets.length} dompet</span></div>${budget.wallets.map((wallet) => { const item = getWalletDisplay(wallet); return `<div class="wallet-quota-row"><div class="wallet-quota-head"><b>${escapeHTML(wallet.name)}</b>${statusBadge(item.status)}</div><div class="wallet-quota-values"><p><b>Jatah ${rupiah(wallet.dailyAllowance)}</b></p><p><b>Pakai ${rupiah(wallet.spentToday)}</b></p><p><b>${item.label} ${rupiah(item.amount)}</b></p></div></div>`; }).join("")}</section>
    <section class="card all-expenses"><div class="section-title"><div><h2>Ekspor laporan PDF</h2><p class="muted">Pilih rentang tanggal laporan.</p></div></div><div class="report-filter"><label class="filter-label">Rentang${selectField("reportRange", view.reportRange, [{ value: "today", label: "Hari ini" }, { value: "month", label: "Bulan ini" }, { value: "custom", label: "Tanggal khusus" }], { ariaLabel: "Rentang laporan" })}</label>${view.reportRange === "custom" ? `<label class="filter-date">Dari<input type="date" name="reportFrom" value="${view.reportFrom}"></label><label class="filter-date">Sampai<input type="date" name="reportTo" value="${view.reportTo}"></label>` : ""}<button class="primary-button" type="button" data-action="export-pdf">Ekspor PDF</button></div></section>
    <section class="card all-expenses"><div class="section-title"><h2>Semua transaksi</h2><span class="period-chip">${visibleTransactions.length} catatan</span></div><div class="transaction-filter-chips"><button type="button" data-report-type="all" class="${reportType === "all" ? "active" : ""}" aria-pressed="${reportType === "all"}">Semua</button><button type="button" data-report-type="expense" class="${reportType === "expense" ? "active" : ""}" aria-pressed="${reportType === "expense"}">Pengeluaran</button><button type="button" data-report-type="income" class="${reportType === "income" ? "active" : ""}" aria-pressed="${reportType === "income"}">Pemasukan</button><button type="button" data-report-type="transfer" class="${reportType === "transfer" ? "active" : ""}" aria-pressed="${reportType === "transfer"}">Transfer</button></div>${shown.length ? `<div class="expense-list">${shown.map((entry) => expenseRow(entry, state.wallets)).join("")}</div>${visibleTransactions.length > shown.length ? `<button class="outline-button load-more" type="button" data-action="load-more">Tampilkan ${Math.min(30, visibleTransactions.length - shown.length)} lagi</button>` : ""}` : `<div class="empty-inline"><span class="empty-icon">${icon("wallet", 20)}</span><div><b>Belum ada transaksi</b><small>Catatanmu akan tampil di sini.</small></div></div><button class="outline-button" type="button" data-action="add-expense">Catat transaksi</button>`}</section>`;
}

