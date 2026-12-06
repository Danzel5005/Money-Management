import { getWalletDailyAllowance, getWalletDisplay, getWalletStatus, getWorstStatus, toDateKey } from "./budget.js";
import { dateLabel, escapeHTML, expenseRow, icon, monthLabel, rupiah, selectField, statusBadge } from "./ui.js";

const sumAmount = (entries) => entries.reduce((sum, entry) => sum + entry.amount, 0);

export function renderHome(view) {
  const { state, today, homeBudget: budget, selectedWalletId , showWalletBalances, greeting } = view;
  const scoped = budget.wallets;
  const ids = new Set(scoped.map((wallet) => wallet.id));
  const entries = state.expenses.filter((entry) => entry.type === "transfer"
    ? ids.has(entry.fromWalletId) || ids.has(entry.toWalletId)
    : ids.has(entry.walletId));
  const recentExpenses = entries.filter((item) => item.type === "expense").sort((a, b) => b.timestamp.localeCompare(a.timestamp)).slice(0, 4);
  const recentIncome = entries.filter((item) => item.type === "income").sort((a, b) => b.timestamp.localeCompare(a.timestamp)).slice(0, 4);
  const spentPercent = budget.totalSpent / Math.max(budget.totalBalance + budget.totalSpent - budget.totalIncome, 1);
  // Pilihan dompet memakai daftar penuh agar dompet lain tetap bisa dipilih saat scope menyempit.
  const allWallets = view.allWallets;
  const walletChoices = [{ value: "all", label: "Semua Dompet" }, ...allWallets.map((wallet) => ({ value: wallet.id, label: wallet.name }))];
  const selectedWallet = allWallets.find((wallet) => wallet.id === selectedWalletId) || scoped[0];
  const display = getWalletDisplay(selectedWallet);
  const fill = selectedWallet.dailyAllowance > 0 ? Math.min(100, Math.round(selectedWallet.spentToday / selectedWallet.dailyAllowance * 100)) : 0;
  const overBudgetWarning = scoped
    .filter((wallet) => wallet.status === "over")
    .map((wallet) => `<span><b>[${escapeHTML(wallet.name)}]</b> Kamu keluar jatah. Uangmu sekarang cukup untuk sekitar ${wallet.remainingDays} hari lagi.</span>`)
    .join("<br>");

  return `<div class="page-heading"><div class="greeting"><p class="eyebrow">RINGKASAN DOMPET</p><div class="greeting-line"><h1>${escapeHTML(greeting.header)}</h1><button class="icon-button pencil-button" type="button" data-action="edit-greeting" aria-label="Ubah teks sambutan">${icon("edit", 17)}</button></div><p class="muted">${escapeHTML(greeting.footer)}</p></div><div class="page-heading-actions">${selectField("homeWalletId", view.homeWalletId, walletChoices, { ariaLabel: "Pilih dompet untuk Beranda", className: "heading-select" })}<button class="text-button" data-action="settings">${icon("edit", 16)} Atur dompet</button></div></div>
    ${overBudgetWarning ? `<div class="alert alert-over"><span class="alert-icon">!</span><p>${overBudgetWarning}</p></div>` : ""}
    <div class="dashboard-grid">
      <section class="card balance-card">
        <div class="card-topline">
          <span class="card-label">
            SALDO ${view.homeWalletId === "all" ? "TOTAL" : "DOMPET"}</span>
            <span class="balance-icon">${icon("wallet", 18)}</span>
    </div>

    <div class="balance-value">
      ${rupiah(budget.totalBalance)}
    </div>

    <div class="balance-meta">
      <span class="positive-dot">
        </span>${budget.remainingDays ? `Cukup sekitar <b>${budget.remainingDays} hari lagi</b>` : "Jatah harian sudah terpakai"}
    </div>

    <div class="balance-divider"></div>
    <div class="balance-foot">
      <span>${scoped.length} dompet</span>
      <span>Perkiraan habis 
        ${dateLabel(budget.expectedExhaustionDate, { day: "numeric", month: "short", year: "numeric" })}</span>
    </div>
    
    <div class="balance-progress">
      <i style="width:${Math.max(0, 100 - spentPercent * 100)}%"></i>
    </div>
    <button class="balance-wallet-toggle" type="button" data-action="toggle-wallet-balances">
        ${showWalletBalances ? "Sembunyikan rincian dompet" : "Lihat sisa tiap dompet"}</button>${showWalletBalances ? `<div class="wallet-balance-list wallet-balance-detail">${scoped.map((wallet) => `<div><span>${escapeHTML(wallet.name)}</span><b>${rupiah(wallet.balance)}</b>${statusBadge(wallet.status)}</div>`).join("")}</div>` : ""}</section>
      <section class="card quota-card"><div class="card-topline"><label class="quota-wallet-label"><span class="card-label">JATAH HARI INI</span>${selectField("selectedWalletId", selectedWallet.id, allWallets.map((wallet) => ({ value: wallet.id, label: wallet.name })), { ariaLabel: "Pilih dompet untuk melihat jatah harian" })}</label>${statusBadge(display.status)}</div><div class="quota-value">${rupiah(display.amount)}<small> ${display.isBalanceLimited ? "saldo" : "sisa"}</small></div><div class="quota-spent"><span>Jatah ${rupiah(selectedWallet.dailyAllowance)} Terpakai ${rupiah(selectedWallet.spentToday)}</span><b>${fill}%</b></div><div class="quota-track"><i class="fill-${display.status}" style="width:${fill}%"></i></div><div class="quota-foot"><span>${display.isBalanceLimited ? `Sisa jatah ${rupiah(selectedWallet.remainingToday)}` : display.label === "Lebih" ? `Melebihi ${rupiah(Math.abs(selectedWallet.remainingToday))}` : `Sisa ${rupiah(selectedWallet.remainingToday)}`}</span><span>${dateLabel(today, { day: "numeric", month: "short" })}</span></div><div class="quota-days">Perkiraan dompet ini cukup <b>${selectedWallet.remainingDays} hari lagi</b></div></section>
      <section class="card overview-card">
      <div class="section-title"><h2>Jatah per dompet</h2><span class="period-chip">${scoped.length} dompet</span>
      </div>${scoped.map((wallet) => { const item = getWalletDisplay(wallet); return `<div class="wallet-quota-row"><div class="wallet-quota-head"><b>${escapeHTML(wallet.name)}</b>${statusBadge(item.status)}</div>
            <div class="wallet-quota-values">
                <p><b>Jatah ${rupiah(wallet.dailyAllowance)}</b></p>
                <p><b>Pakai ${rupiah(wallet.spentToday)}</b></p>
                <p><b>Sisa ${rupiah(item.amount)}</b></p>
            </div>
      </div>`; }).join("")}<div class="overview-row"><span>Total pengeluaran</span><b>${rupiah(budget.totalSpent)}</b></div><div class="overview-row"><span>Total pemasukan</span><b>${rupiah(budget.totalIncome)}</b></div><div class="overview-row"><span>Kondisi hari ini</span>${statusBadge(budget.status)}</div></section>
      <section class="card recent-card"><div class="section-title"><h2>Pengeluaran terbaru</h2><button class="link-button" data-view="reports">Lihat semua ${icon("arrow", 15)}</button></div>${recentExpenses.length ? `<div class="expense-list compact-list">${recentExpenses.map((entry) => expenseRow(entry, state.wallets)).join("")}</div>` : `<div class="empty-inline"><span class="empty-icon">${icon("wallet", 21)}</span><div><b>Belum ada pengeluaran</b><small>Catat yang pertama, biar jatahmu terpantau.</small></div></div>`}</section>
      <section class="card recent-card"><div class="section-title"><h2>Pemasukan terbaru</h2><button class="link-button" data-view="reports">Lihat semua ${icon("arrow", 15)}</button></div>${recentIncome.length ? `<div class="expense-list compact-list">${recentIncome.map((entry) => expenseRow(entry, state.wallets)).join("")}</div>` : `<div class="empty-inline"><span class="empty-icon">${icon("wallet", 21)}</span><div><b>Belum ada pemasukan</b><small>Pemasukan yang kamu catat akan tampil di sini.</small></div></div>`}</section>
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
    cells.push(`<button class="calendar-day ${expenses.length ? `day-${status}` : ""} ${isToday ? "is-today" : ""} ${isSelected ? "is-selected" : ""} ${key > todayKey ? "is-future" : ""} ${inBalancePeriod ? "is-balance-period" : ""}" data-date="${key}" aria-label="${day} ${monthLabel(calendarDate)}${expenses.length ? `, ${rupiah(total)}` : ""}${inBalancePeriod ? ", periode saldo bertahan" : ""}" aria-pressed="${isSelected}">${day}${expenses.length ? `<i></i>` : ""}</button>`);
  }
  const selectedExpenses = (byDate.get(selectedKey) || []).sort((a, b) => b.timestamp.localeCompare(a.timestamp));

  return `<div class="page-heading"><div><p class="eyebrow">JEJAK PENGELUARAN</p><h1>Kalender</h1><p class="muted">Lihat status belanja dan perkiraan periode saldo bertahan.</p></div></div>
    <div class="calendar-layout"><section class="card calendar-card"><div class="calendar-head"><button class="icon-button" data-action="prev-month" aria-label="Bulan sebelumnya">${icon("left")}</button><h2>${monthLabel(calendarDate)}</h2><button class="icon-button" data-action="next-month" aria-label="Bulan berikutnya">${icon("right")}</button></div><div class="calendar-grid calendar-weekdays">${week.map((day) => `<span>${day}</span>`).join("")}</div><div class="calendar-grid">${cells.join("")}</div><div class="calendar-legend"><span><i class="legend-safe"></i>Aman</span><span><i class="legend-near"></i>Hampir habis</span><span><i class="legend-over"></i>Keluar jatah</span><span><i class="legend-empty"></i>Habis</span><span><i class="legend-balance-period"></i>Periode saldo bertahan</span></div></section>
      <section class="card selected-day-card"><p class="eyebrow">RINCIAN HARI</p><h2>${dateLabel(new Date(`${selectedKey}T12:00:00`), { weekday: "long", day: "numeric", month: "long", year: "numeric" })}</h2><div class="selected-total"><span>Total pengeluaran</span><b>${rupiah(sumAmount(selectedExpenses))}</b></div>${selectedExpenses.length ? `<div class="expense-list">${selectedExpenses.map((entry) => expenseRow(entry, state.wallets)).join("")}</div>` : `<div class="empty-inline"><span class="empty-icon">${icon("calendar", 20)}</span><div><b>Belum ada catatan</b><small>Hari ini masih jadi kesempatan baru.</small></div></div>`}</section>
    </div>`;
}

export function renderReports(view) {
  const { state, today , reportBudget: budget, reportType = "all" } = view;
  const monthKey = toDateKey(today).slice(0, 7);
  const todayKey = toDateKey(today);
  const ids = new Set(budget.wallets.map((wallet) => wallet.id));
  const allEntries = state.expenses.filter((entry) => entry.type === "transfer"
    ? ids.has(entry.fromWalletId) || ids.has(entry.toWalletId)
    : ids.has(entry.walletId));
  const expenseEntries = allEntries.filter((entry) => entry.type === "expense");
  const incomeEntries = allEntries.filter((entry) => entry.type === "income");
  const monthExpenses = expenseEntries.filter((entry) => entry.date.startsWith(monthKey));
  const monthIncome = incomeEntries.filter((entry) => entry.date.startsWith(monthKey));
  const yearExpenses = expenseEntries.filter((entry) => entry.date.startsWith(String(today.getFullYear())));
  const yearIncome = incomeEntries.filter((entry) => entry.date.startsWith(String(today.getFullYear())));
  const categories = state.categories.expense.map((category) => ({
    category,
    total: monthExpenses.filter((expense) => expense.category === category).reduce((sum, expense) => sum + expense.amount, 0),
  })).filter((item) => item.total > 0).sort((a, b) => b.total - a.total);
  const maxCategory = Math.max(1, ...categories.map((item) => item.total));
  const weekDays = Array.from({ length: 7 }, (_, index) => {
    const date = new Date(today);
    date.setDate(today.getDate() - 6 + index);
    const key = toDateKey(date);
    return { date, total: expenseEntries.filter((expense) => expense.date === key).reduce((sum, expense) => sum + expense.amount, 0) };
  });
  const maxDay = Math.max(1, ...weekDays.map((day) => day.total));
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
    <section class="report-stat-group"><h2>Pengeluaran</h2><div class="report-stats"><section class="card stat-card"><span>Hari ini</span><b>${rupiah(sumAmount(expenseEntries.filter((entry) => entry.date === todayKey)))}</b><small>${dateLabel(today, { day: "numeric", month: "long" })}</small></section><section class="card stat-card"><span>Bulan ini</span><b>${rupiah(sumAmount(monthExpenses))}</b><small>${monthLabel(today)}</small></section><section class="card stat-card"><span>Tahun ini</span><b>${rupiah(sumAmount(yearExpenses))}</b><small>${today.getFullYear()}</small></section></div></section>
    <section class="report-stat-group income-report-group"><h2>Pemasukan</h2><div class="report-stats"><section class="card stat-card"><span>Hari ini</span><b>${rupiah(sumAmount(incomeEntries.filter((entry) => entry.date === todayKey)))}</b><small>${dateLabel(today, { day: "numeric", month: "long" })}</small></section><section class="card stat-card"><span>Bulan ini</span><b>${rupiah(sumAmount(monthIncome))}</b><small>${monthLabel(today)}</small></section><section class="card stat-card"><span>Tahun ini</span><b>${rupiah(sumAmount(yearIncome))}</b><small>${today.getFullYear()}</small></section></div></section>
    <div class="report-grid"><section class="card chart-card"><div class="section-title"><div><h2>Pengeluaran mingguan</h2><p class="muted">7 hari terakhir</p></div><span class="chart-total">${rupiah(weekDays.reduce((sum, day) => sum + day.total, 0))}</span></div><div class="bar-chart">${weekDays.map(({ date, total }) => `<div class="bar-column"><div class="bar-rail"><i style="height:${total ? Math.max(6, total / maxDay * 100) : 0}%"></i></div><span>${new Intl.DateTimeFormat("id-ID", { weekday: "short" }).format(date)}</span></div>`).join("")}</div></section>
    <section class="card chart-card category-card"><div class="section-title"><div><h2>Per kategori</h2><p class="muted">${monthLabel(today)}</p></div></div>${categories.length ? `<div class="category-list">${categories.map(({ category, total }) => `<div class="category-item"><div><span>${escapeHTML(category)}</span><b>${rupiah(total)}</b></div><div class="category-track"><i style="width:${total / maxCategory * 100}%"></i></div></div>`).join("")}</div>` : `<div class="empty-inline"><span class="empty-icon">${icon("chart", 20)}</span><div><b>Belum ada data bulan ini</b><small>Ringkasan kategori muncul setelah kamu mencatat.</small></div></div>`}</section></div>
    <section class="card per-wallet-card"><div class="section-title">
    <div>
      <h2>Per dompet</h2>
        <p class="muted">Jatah, pengeluaran, dan sisa tiap dompet.</p>
    </div>
    <span class="period-chip">${budget.wallets.length} dompet</span></div>${budget.wallets.map((wallet) => { const item = getWalletDisplay(wallet); return `<div class="wallet-quota-row"><div class="wallet-quota-head"><b>${escapeHTML(wallet.name)}</b>${statusBadge(item.status)}</div><div class="wallet-quota-values"><p><b>Jatah ${rupiah(wallet.dailyAllowance)}</b></p><p><b>Pakai ${rupiah(wallet.spentToday)}</b></p><p><b>${item.label} ${rupiah(item.amount)}</b></p></div></div>`; }).join("")}</section>
    <section class="card all-expenses"><div class="section-title"><div><h2>Ekspor laporan PDF</h2><p class="muted">Pilih rentang tanggal laporan.</p></div></div><div class="report-filter"><label class="filter-label">Rentang${selectField("reportRange", view.reportRange, [{ value: "today", label: "Hari ini" }, { value: "month", label: "Bulan ini" }, { value: "custom", label: "Tanggal khusus" }], { ariaLabel: "Rentang laporan" })}</label>${view.reportRange === "custom" ? `<label class="filter-date">Dari<input type="date" name="reportFrom" value="${view.reportFrom}"></label><label class="filter-date">Sampai<input type="date" name="reportTo" value="${view.reportTo}"></label>` : ""}<button class="primary-button" type="button" data-action="export-pdf">Ekspor PDF</button></div></section>
    <section class="card all-expenses"><div class="section-title"><h2>Semua transaksi</h2><span class="period-chip">${visibleTransactions.length} catatan</span></div><div class="transaction-filter-chips"><button type="button" data-report-type="all" class="${reportType === "all" ? "active" : ""}">Semua</button><button type="button" data-report-type="expense" class="${reportType === "expense" ? "active" : ""}">Pengeluaran</button><button type="button" data-report-type="income" class="${reportType === "income" ? "active" : ""}">Pemasukan</button><button type="button" data-report-type="transfer" class="${reportType === "transfer" ? "active" : ""}">Transfer</button></div>${shown.length ? `<div class="expense-list">${shown.map((entry) => expenseRow(entry, state.wallets)).join("")}</div>${visibleTransactions.length > shown.length ? `<button class="outline-button load-more" type="button" data-action="load-more">Tampilkan ${Math.min(30, visibleTransactions.length - shown.length)} lagi</button>` : ""}` : `<div class="empty-inline"><span class="empty-icon">${icon("wallet", 20)}</span><div><b>Belum ada transaksi</b><small>Catatanmu akan tampil di sini.</small></div></div>`}</section>`;
}

