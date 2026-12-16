import { getTransferBalances, getWalletBalance, getWalletDisplay, toDateKey } from "./budget.js";
import { choiceField, dateLabel, escapeHTML, formatCurrencyInput, icon, modalShell, monthLabel, renderThemeChoice, renderTimePicker, rupiah, selectField, statusBadge, timeField } from "./ui.js";

export function renderTransactionModal(ctx) {
  const { state, editingExpenseId, draft } = ctx;
  const expense = editingExpenseId ? state.expenses.find((item) => item.id === editingExpenseId) : null;
  const entryType = expense?.type || draft.entryType || "expense";
  const walletId = expense?.walletId || draft.walletId || state.wallets[0].id;
  const category = expense?.category || draft.category || state.categories[entryType][0];
  const wallet = state.wallets.find((item) => item.id === walletId) || state.wallets[0];
  const available = getWalletBalance(wallet, state.expenses.filter((entry) => entry.id !== editingExpenseId));
  const amount = Number(draft.amount || 0);
  const fromCapture = Boolean(draft.acId);

  const content = `<form id="expense-form" class="form-stack transaction-form" novalidate>
    <label class="amount-field">Nominal<div class="money-input transaction-amount"><span>Rp</span><input name="amount" type="text" inputmode="numeric" enterkeyhint="done" autocomplete="off" autofocus data-currency-input value="${formatCurrencyInput(expense?.amount ?? draft.amount ?? "")}" placeholder="10.000" required></div></label>
    <fieldset class="transaction-type-field"><legend>Jenis transaksi</legend>${choiceField("entryType", entryType, [{ value: "expense", label: "Pengeluaran" }, { value: "income", label: "Pemasukan" }], { ariaLabel: "Jenis transaksi", className: "segmented-control", optionClass: "segment" })}</fieldset>
    <div class="form-control"><span>Kategori</span>${choiceField("category", category, state.categories[entryType].map((name) => ({ value: name, label: name })), { ariaLabel: "Kategori transaksi", className: "category-chip-field", optionClass: "chip" })}</div>
    <div class="form-control transaction-wallet-field"><span>Dompet</span>${selectField("walletId", walletId, state.wallets.map((item) => ({ value: item.id, label: item.name })), { ariaLabel: "Pilih dompet transaksi", className: "transaction-wallet-select" })}<p class="available-note">Saldo tersedia <b>${rupiah(available)}</b> di ${escapeHTML(wallet.name)}</p></div>
    <label class="note-field"><span>Catatan <span class="optional">(opsional)</span></span><input name="note" maxlength="80" value="${escapeHTML(draft.note ?? expense?.note ?? "")}" placeholder="Contoh: makan siang"></label>
    <p class="form-error" aria-live="polite">${escapeHTML(draft.error || "")}</p>
    <div class="modal-actions">${expense ? `<button class="danger-button" type="button" data-action="delete-expense" data-id="${expense.id}">${icon("trash", 17)} Hapus</button>` : ""}<button class="primary-button" type="submit" ${entryType === "expense" && amount > available ? "disabled" : ""}>${expense ? "Simpan perubahan" : "Simpan transaksi"}</button></div></form>`;
  return modalShell(expense ? "Edit transaksi" : fromCapture ? "Konfirmasi transaksi" : "Catat transaksi", "TRANSAKSI", content);
}

export function renderTransactionChoiceModal() {
  return modalShell("Tambah transaksi", "TRANSAKSI", `<div class="transaction-choice"><button type="button" class="choice-button expense-choice" data-action="open-expense"><span>${icon("wallet", 20)}</span><b>Pengeluaran</b><small>Kurangi saldo dompet</small></button><button type="button" class="choice-button income-choice" data-action="open-income"><span>${icon("wallet", 20)}</span><b>Pemasukan</b><small>Tambah saldo dompet</small></button><button type="button" class="choice-button transfer-choice" data-action="open-transfer"><span>${icon("swap", 22)}</span><b>Transfer</b><small>Pindah antar dompet</small></button></div>`);
}

export function renderTransferModal(ctx) {
  const { state, editingTransferId, transferDraft, transferDatePickerOpen, transferDatePickerMonth } = ctx;
  const transfer = editingTransferId ? state.expenses.find((item) => item.id === editingTransferId && item.type === "transfer") : null;
  const draft = transferDraft || {};
  const fromId = draft.fromWalletId || transfer?.fromWalletId || state.wallets[0]?.id || "";
  const toId = draft.toWalletId || transfer?.toWalletId || state.wallets.find((item) => item.id !== fromId)?.id || "";
  const amount = Number(draft.amount ?? transfer?.amount ?? 0);
  const fee = Number(draft.fee ?? transfer?.fee ?? 0);
  const from = state.wallets.find((item) => item.id === fromId);
  const to = state.wallets.find((item) => item.id === toId);
  const transferEffectEntries = state.expenses.filter((entry) => entry.id !== editingTransferId && entry.linkedTransferId !== editingTransferId);
  const selectedDate = draft.date || transfer?.date || toDateKey(new Date());
  const balances = getTransferBalances(state.wallets, transferEffectEntries, { fromWalletId: fromId, toWalletId: toId, amount, fee });
  const transferError = draft.error || (amount > 0 && !balances.sufficient
    ? `Saldo ${from?.name || "dompet asal"} tidak cukup untuk nominal dan biaya admin.`
    : "");
  const fromOptions = state.wallets.filter((item) => item.id !== toId).map((item) => ({ value: item.id, label: item.name }));
  const toOptions = state.wallets.filter((item) => item.id !== fromId).map((item) => ({ value: item.id, label: item.name }));

  if (state.wallets.length < 2) {
    return modalShell("Tambah dompet kedua", "TRANSFER", `<div class="empty-transfer"><span class="empty-icon">${icon("wallet", 24)}</span><h3>Butuh dua dompet</h3><p>Tambah dompet kedua untuk mulai melakukan transfer.</p><button class="primary-button" type="button" data-action="add-wallet">Tambah dompet kedua</button></div>`);
  }

  return modalShell(transfer ? "Edit transfer" : "Transfer antar dompet", "TRANSFER", `<form id="transfer-form" class="transfer-form" novalidate>
    <div class="transfer-wallets">
      <div class="transfer-wallet-card"><span>DARI</span>${selectField("fromWalletId", fromId, fromOptions, { ariaLabel: "Dompet asal" })}<span class="transfer-balance-label">Saldo saat ini</span><b>${from ? rupiah(balances.fromBalance) : ""}</b></div>
      <button class="swap-button" type="button" data-action="swap-transfer" aria-label="Tukar dompet asal dan tujuan">${icon("swap", 19)}</button>
      <div class="transfer-wallet-card"><span>KE</span>${selectField("toWalletId", toId, toOptions, { ariaLabel: "Dompet tujuan" })}<span class="transfer-balance-label">Saldo saat ini</span><b>${to ? rupiah(balances.toBalance) : ""}</b></div>
    </div>
    <label>Nominal<div class="money-input transfer-money"><span>Rp</span><input name="amount" type="text" inputmode="numeric" data-currency-input value="${formatCurrencyInput(draft.amount ?? transfer?.amount ?? "")}" placeholder="1.500.000" required></div></label>
    <div class="quick-amounts"><button type="button" data-quick-amount="10000">+10rb</button><button type="button" data-quick-amount="50000">+50rb</button><button type="button" data-quick-amount="100000">+100rb</button><button type="button" data-quick-all="true">Semua saldo</button></div>
    <details class="fee-details" ${fee ? "open" : ""}><summary><span>Biaya admin</span><b data-transfer-fee>${rupiah(fee)}</b></summary><label>Biaya admin<div class="money-input"><span>Rp</span><input name="fee" type="text" inputmode="numeric" data-currency-input value="${formatCurrencyInput(fee)}" placeholder="0"></div></label><div class="quick-fees"><button type="button" data-fee="0">Rp0</button><button type="button" data-fee="1000">Rp1.000</button><button type="button" data-fee="2500">Rp2.500</button></div></details>
    <div class="transfer-date-field"><span>Tanggal</span><input type="hidden" name="date" value="${escapeHTML(selectedDate)}"><button class="transfer-date-trigger" type="button" data-action="toggle-transfer-date" aria-haspopup="dialog" aria-expanded="${transferDatePickerOpen}" aria-label="Pilih tanggal transfer">${icon("calendar", 17)}<span>${dateLabel(new Date(`${selectedDate}T12:00:00`), { day: "numeric", month: "long", year: "numeric" })}</span>${icon("chevron", 16)}</button></div>
    ${transferDatePickerOpen ? renderTransferDatePicker(selectedDate, transferDatePickerMonth) : ""}
    <label class="note-field"><span>Catatan <span class="optional">(opsional)</span></span><input name="note" maxlength="80" value="${escapeHTML(draft.note ?? transfer?.note ?? "")}" placeholder="Contoh: isi e-wallet"></label>
    <div class="transfer-preview" aria-live="polite"><span>Saldo sebelum → sesudah transfer</span><b>${escapeHTML(from?.name || "Dompet asal")}: ${rupiah(balances.fromBalance)} → ${rupiah(balances.fromAfter)}<br>${escapeHTML(to?.name || "Dompet tujuan")}: ${rupiah(balances.toBalance)} → ${rupiah(balances.toAfter)}</b></div>
    <p class="form-error" aria-live="polite">${escapeHTML(transferError)}</p>
    <div class="modal-actions">${transfer ? `<button class="danger-button" type="button" data-action="delete-transfer" data-id="${transfer.id}">${icon("trash", 17)} Hapus</button>` : ""}<button class="primary-button" type="submit" ${amount <= 0 || !balances.sufficient ? "disabled" : ""}>${transfer ? "Simpan perubahan" : "Simpan transfer"}</button></div>
  </form>`);
}

function renderTransferDatePicker(value, monthValue) {
  const [year, month] = (monthValue || value).split("-").map(Number);
  const firstDay = new Date(year, month - 1, 1).getDay();
  const days = new Date(year, month, 0).getDate();
  const cells = [
    ...Array.from({ length: firstDay }, () => '<span class="transfer-date-empty"></span>'),
    ...Array.from({ length: days }, (_, index) => {
      const day = index + 1;
      const date = `${year}-${String(month).padStart(2, "0")}-${String(day).padStart(2, "0")}`;
      return `<button type="button" class="transfer-date-day ${date === value ? "is-selected" : ""}" data-action="choose-transfer-date" data-transfer-date="${date}" aria-pressed="${date === value}">${day}</button>`;
    }),
  ];
  return `<div class="transfer-date-picker" role="group" aria-label="Pilih tanggal transfer"><div class="transfer-date-head"><button type="button" data-action="transfer-date-prev" aria-label="Bulan sebelumnya">${icon("left", 17)}</button><b>${monthLabel(new Date(year, month - 1, 1))}</b><button type="button" data-action="transfer-date-next" aria-label="Bulan berikutnya">${icon("right", 17)}</button></div><div class="transfer-date-grid transfer-date-weekdays">${["Min", "Sen", "Sel", "Rab", "Kam", "Jum", "Sab"].map((day) => `<span>${day}</span>`).join("")}</div><div class="transfer-date-grid">${cells.join("")}</div></div>`;
}

export function renderWalletsModal(ctx) {
  const { state, budget, permission } = ctx;
  const rows = budget.wallets.map((wallet) => {
    const item = getWalletDisplay(wallet);
    return `<div class="manage-row">
    <span>
      <b>${escapeHTML(wallet.name)}</b>
        <small>
        Saldo ${rupiah(wallet.balance)}<br>Jatah ${rupiah(wallet.dailyAllowance)}/hari<br>Sisa ${rupiah(item.amount)}
        </small>
    </span>${statusBadge(item.status)}<button class="row-edit" data-action="edit-wallet" data-id="${wallet.id}" aria-label="Ubah dompet">${icon("edit", 16)}</button><button class="row-edit" data-action="delete-wallet" data-id="${wallet.id}" aria-label="Hapus dompet">${icon("trash", 16)}</button></div>`;
  }).join("");
  const permissionText = permission === null ? "Memeriksa izin…" : permission.notificationsAllowed ? "Sudah diizinkan" : "Belum diizinkan";

  return modalShell("Atur", "PENGATURAN", `${renderThemeChoice(ctx.theme)}<div class="settings-section"><div class="manage-list">${rows}</div><div class="settings-button-row"><button class="settings-action-button" type="button" data-action="add-wallet">Tambah dompet</button><button class="settings-action-button" type="button" data-action="manage-categories">Atur kategori</button></div></div>
    <div class="settings-section"><h3 class="settings-title">${icon("bell", 16)} Notifikasi</h3><div class="settings-card"><div class="settings-inline"><span>Status izin</span><b data-permission-label class="${permission?.notificationsAllowed ? "permission-ok" : "permission-warn"}">${permissionText}</b></div><button class="settings-action-button" type="button" data-action="request-notifications" ${permission?.notificationsAllowed ? "hidden" : ""}>Atur Izin Notifikasi</button><div class="settings-inline"><span>Jadwal pengingat</span><button class="switch ${state.notifications.enabled ? "is-on" : ""}" type="button" role="switch" aria-checked="${state.notifications.enabled}" data-action="toggle-notifications"><i></i><span class="sr-only">Aktifkan pengingat harian</span></button></div><div class="time-list">${state.notifications.times.map((time) => `<div class="time-chip">${timeField({ value: time, target: "existing", key: time, label: "Jam pengingat" })}<button class="row-edit" type="button" data-action="remove-time" data-time="${time}" aria-label="Hapus jam ${time}">${icon("close", 14)}</button></div>`).join("") || 
    `<p class="settings-note">Belum ada jam pengingat.</p>`}</div><div class="time-add">${timeField({ value: ctx.addTimeDraft, target: "draft", key: "", label: "Jam pengingat baru" })}<button class="settings-action-button" type="button" data-action="add-time">Tambah jam</button></div>${ctx.timePicker ? renderTimePicker(ctx.timePicker) : ""}<button class="link-button" type="button" data-action="reset-times">Kembalikan ke default</button></div></div>
    <div class="settings-section"><h3 class="settings-title">${icon("calendar", 16)} Kalender</h3><button class="settings-action-button" type="button" data-action="calendar-reminder">${icon("calendar", 17)} Perbarui pengingat kalender</button></div>
    <div class="settings-section"><h3 class="settings-title">${icon("bell", 16)} Auto-catat dari notifikasi</h3><div class="settings-card"><div class="settings-inline"><span>Akses notifikasi</span><b data-ac-permission-label class="${ctx.autoCapturePermission?.granted ? "permission-ok" : "permission-warn"}">${ctx.autoCapturePermission?.granted ? "Sudah diizinkan" : "Belum diizinkan"}</b></div><button class="settings-action-button" type="button" data-ac-action="open-permission">${ctx.autoCapturePermission?.granted ? "Kelola akses notifikasi" : "Aktifkan akses notifikasi"}</button>
    <p class="settings-note">${ctx.autoCapturePending || 0} transaksi menunggu konfirmasi.</p><button class="settings-action-button" type="button" data-ac-action="open-autocapture-settings">Kelola aplikasi dipantau</button></div></div>`);
}

export function renderWalletForm(ctx) {
  const { state, editingWalletId } = ctx;
  const wallet = state.wallets.find((item) => item.id === editingWalletId);
  return modalShell(wallet ? "Ubah dompet" : "Dompet baru", "DOMPET", `<form id="wallet-form" class="form-stack"><label>Nama dompet<input name="name" maxlength="32" value="${escapeHTML(wallet?.name || "")}" required></label><label>Saldo awal<div class="money-input"><span>Rp</span><input name="amount" type="text" inputmode="numeric" data-currency-input value="${formatCurrencyInput(wallet?.amount ?? "")}" required></div></label><label>Jatah harian <span class="optional">(opsional)</span><div class="money-input"><span>Rp</span><input name="dailyAllowance" type="text" inputmode="numeric" data-currency-input value="${formatCurrencyInput(wallet?.dailyAllowance ?? "")}"></div></label><p class="form-error" aria-live="polite"></p><div class="modal-actions"><button class="outline-button" type="button" data-action="cancel-wallet-form">Batal</button><button class="primary-button" type="submit">Simpan dompet</button></div></form>`);
}

export function renderCategoriesModal(ctx) {
  const { state, editingCategoryType } = ctx;
  const rows = state.categories[editingCategoryType].map((name) => `<div class="manage-row"><span><b>${escapeHTML(name)}${editingCategoryType === "expense" && state.categories.specialExpense.includes(name) ? ' <small class="special-category-tag">Khusus</small>' : ""}</b></span><button class="row-edit" data-action="edit-category" data-name="${escapeHTML(name)}" aria-label="Ubah kategori">${icon("edit", 16)}</button><button class="row-edit" data-action="delete-category" data-name="${escapeHTML(name)}" aria-label="Hapus kategori">${icon("trash", 16)}</button></div>`).join("");
  return modalShell("Atur kategori", "KATEGORI", `<div class="category-type">Jenis kategori${selectField("categoryType", editingCategoryType, [{ value: "expense", label: "Pengeluaran" }, { value: "income", label: "Pemasukan" }], { label: "Jenis kategori" })}</div><div class="manage-list">${rows}</div><div class="modal-actions"><button class="outline-button" type="button" data-action="back-wallets">Kembali</button><button class="primary-button" type="button" data-action="add-category">Tambah kategori</button></div>`);
}

export function renderCategoryForm(ctx) {
  const { editingCategoryType, editingCategoryName, state } = ctx;
  const special = editingCategoryType === "expense" ? `<label class="special-category-option"><input name="special" type="checkbox" ${editingCategoryName && state.categories.specialExpense.includes(editingCategoryName) ? "checked" : ""}><span>Kategori khusus<small>Tetap mengurangi saldo dan hari estimasi habis, tetapi tidak mengurangi jatah harian.</small></span></label>` : "";
  return modalShell(editingCategoryName ? "Ubah kategori" : "Kategori baru", "KATEGORI", `<form id="category-form" class="form-stack"><label>Nama kategori<input name="name" maxlength="32" value="${escapeHTML(editingCategoryName || "")}" required></label>${special}<p class="form-error" aria-live="polite"></p><div class="modal-actions"><button class="outline-button" type="button" data-action="back-categories">Batal</button><button class="primary-button" type="submit">Simpan kategori</button></div></form>`);
}

export function renderConfirmation(ctx) {
  const confirmation = ctx.confirmationAction;
  return modalShell(confirmation.title, "KONFIRMASI", `<p class="settings-note">${escapeHTML(confirmation.message)}</p><div class="modal-actions"><button class="outline-button" type="button" data-action="close-modal">Batal</button><button class="${confirmation.danger ? "danger-button" : "primary-button"}" type="button" data-action="confirm">${escapeHTML(confirmation.confirmLabel || "Konfirmasi")}</button></div>`);
}

export function renderGreetingModal(ctx) {
  const { greetingDraft, greetingDefaults } = ctx;
  return modalShell("Teks sambutan", "BERANDA", `<form id="greeting-form" class="form-stack"><label>Header<input name="header" maxlength="60" value="${escapeHTML(greetingDraft.header)}" placeholder="${escapeHTML(greetingDefaults.header)}"></label><label>Footer<input name="footer" maxlength="120" value="${escapeHTML(greetingDraft.footer)}" placeholder="${escapeHTML(greetingDefaults.footer)}"></label>
  <p class="settings-note">Kosongkan untuk memakai teks default.</p><div class="modal-actions"><button class="outline-button" type="button" data-action="reset-greeting">Kembalikan ke default</button><button class="primary-button" type="submit">Simpan</button></div></form>`);
}

