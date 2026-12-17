import { formatRupiah, getWalletDisplay } from "./budget.js";

export const labels = {
  safe: ["Aman", "✓"],
  near: ["Hampir habis", "!"],
  over: ["Keluar jatah", "↗"],
  empty: ["Habis", "◼"],
};

const ICONS = {
  home: '<path d="m3 10 9-7 9 7v10a1 1 0 0 1-1 1h-5v-6h-6v6H4a1 1 0 0 1-1-1z"/>',
  calendar: '<rect x="3" y="5" width="18" height="16" rx="2"/><path d="M16 3v4M8 3v4M3 11h18"/>',
  chart: '<path d="M4 19V5M4 19h17M8 15l4-4 3 2 5-7"/>',
  settings: '<circle cx="12" cy="12" r="3"/><path d="m19.4 15 .1.1 1.4 1.1-1.4 2.4-1.7-.7a7.6 7.6 0 0 1-1.5.9l-.3 1.8h-2.8l-.3-1.8a7.6 7.6 0 0 1-1.5-.9l-1.7.7-1.4-2.4 1.4-1.1a7.8 7.8 0 0 1 0-1.8l-1.4-1.1 1.4-2.4 1.7.7a7.6 7.6 0 0 1 1.5-.9l.3-1.8h2.8l.3 1.8a7.6 7.6 0 0 1 1.5.9l1.7-.7 1.4 2.4-1.4 1.1a7.8 7.8 0 0 1 0 1.8Z"/>',
  plus: '<path d="M12 5v14M5 12h14"/>',
  arrow: '<path d="m9 18 6-6-6-6"/>',
  left: '<path d="m15 18-6-6 6-6"/>',
  right: '<path d="m9 18 6-6-6-6"/>',
  close: '<path d="m18 6-12 12M6 6l12 12"/>',
  wallet: '<rect x="3" y="5" width="18" height="15" rx="2"/><path d="M3 9h18m-5 5h.01"/>',
  trash: '<path d="M3 6h18m-2 0-.9 14H5.9L5 6m4 0V4h6v2m-5 4v6m4-6v6"/>',
  edit: '<path d="m15 5 4 4M4 20l4-.8L19 8a2.1 2.1 0 0 0-3-3L5 16z"/>',
  chevron: '<path d="m6 9 6 6 6-6"/>',
  check: '<path d="m4 12 5 5L20 6"/>',
  clock: '<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/>',
  bell: '<path d="M18 8a6 6 0 1 0-12 0c0 6-2 7-2 7h16s-2-1-2-7"/><path d="M13.7 20a2 2 0 0 1-3.4 0"/>',
  swap: '<path d="m7 7-4 4 4 4M3 11h14M17 17l4-4-4-4m4 4H7"/>',
};

export function icon(name, size = 20) {
  return `<svg width="${size}" height="${size}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${ICONS[name]}</svg>`;
}

export const rupiah = (value) => `${value < 0 ? "-" : ""}${formatRupiah(value)}`;
export function sidebarSwipeTarget(collapsed, dx, dy) {
  if (Math.abs(dx) < 56 || Math.abs(dx) < Math.abs(dy) * 1.5) return null;
  const nextCollapsed = dx < 0;
  return nextCollapsed === collapsed ? null : nextCollapsed;
}
export const escapeHTML = (value = "") => String(value).replace(/[&<>"']/g, (character) => ({
  "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;",
}[character]));
export const parseCurrencyInput = (value) => Number(String(value ?? "").replace(/\D/g, ""));
export const formatCurrencyInput = (value) => {
  const amount = parseCurrencyInput(value);
  return amount ? new Intl.NumberFormat("id-ID").format(amount) : "";
};
export const dateLabel = (value, options = { day: "numeric", month: "long", year: "numeric" }) =>
  new Intl.DateTimeFormat("id-ID", options).format(value);
export const monthLabel = (value) => new Intl.DateTimeFormat("id-ID", { month: "long", year: "numeric" }).format(value);
export const timeLabel = (value) => new Intl.DateTimeFormat("id-ID", { hour: "2-digit", minute: "2-digit" }).format(value);

// Satu aturan untuk semua label izin, supaya baris Notifikasi dan Auto-catat
// tidak pernah menampilkan status yang berbeda di dialog yang sama.
export function permissionStatus(permission) {
  if (permission === null || permission === undefined) return { text: "Memeriksa izin…", className: "permission-warn", allowed: false };
  if (permission.checkFailed) return { text: "Status izin tidak tersedia", className: "permission-warn", allowed: false };
  const allowed = Boolean(permission.notificationsAllowed ?? permission.granted);
  return { text: allowed ? "Sudah diizinkan" : "Belum diizinkan", className: allowed ? "permission-ok" : "permission-warn", allowed };
}

export function statusBadge(status) {
  const [text, symbol] = labels[status];
  return `<span class="status status-${status}"><span aria-hidden="true">${symbol}</span>${text}</span>`;
}

// Six gradients live in CSS as --wallet-1..6; this only picks one. Hashing the id
// keeps a dompet's colour stable when other dompet are added or removed.
export function walletGradient(id = "") {
  let hash = 0;
  for (let i = 0; i < id.length; i += 1) hash = (hash * 31 + id.charCodeAt(i)) >>> 0;
  return `var(--wallet-${(hash % 6) + 1})`;
}

const monogram = (name = "") => {
  const words = String(name).trim().split(/\s+/).filter(Boolean);
  const letters = words.length > 1 ? words[0][0] + words[1][0] : String(words[0] || "?").slice(0, 2);
  return escapeHTML(letters.toUpperCase());
};

/**
 * "Dompet saya": one card per dompet, collapsed into a stack that fans open.
 * The stack only exists with more than one dompet — a single card is just a card.
 * Peeks are decorative plates, never focusable or announced.
 */
export function walletStack(view) {
  const { allWallets, homeWalletId, showWalletBalances } = view;
  if (!allWallets.length) return "";
  const byId = new Map(allWallets.map((wallet) => [wallet.id, wallet]));
  const frontId = homeWalletId !== "all" && byId.has(homeWalletId) ? homeWalletId : allWallets[0].id;
  // Front card first, the rest keep their stored order behind it.
  const ordered = [byId.get(frontId), ...allWallets.filter((wallet) => wallet.id !== frontId)].filter(Boolean);
  const extra = Math.max(0, ordered.length - 4);
  const multi = ordered.length > 1;
  const expanded = showWalletBalances && multi;

  const card = (wallet, index) => {
    const display = getWalletDisplay(wallet);
    const selected = wallet.id === frontId;
    const balance = wallet.balance;
    const face = `--wallet-face: ${walletGradient(wallet.id)}`;
    const monogramMark = `<span class="wallet-monogram" aria-hidden="true">${monogram(wallet.name)}</span>`;

    if (expanded) {
      // Every visible header carries its wallet totals; the final card also shows its allowance details.
      const cardLabel = walletCardLabel(wallet, display, selected ? ", terpilih, semua dompet terbuka" : "");
      return `<button type="button" class="wallet-card is-fan${selected ? " is-front" : ""}"
        style="${face}" data-action="wallet-stack-pick" data-id="${escapeHTML(wallet.id)}"
        aria-pressed="${selected}"${selected ? ' aria-expanded="true"' : ""} aria-label="${cardLabel}">
        <span class="wallet-fan-head"><span class="wallet-card-name"><b>${escapeHTML(wallet.name)}</b><span class="wallet-card-balance${balance < 0 ? " is-negative" : ""}">${rupiah(balance)}</span></span>${monogramMark}${walletCardTotals(wallet)}</span>
        ${index === allWallets.length - 1 ? `<span class="wallet-fan-body">${walletCardDetails({ wallet, display })}</span>` : ""}
      </button>`;
    }

    // Collapsed: one real card. Everything else is a painted plate behind it.
    if (index > 0) return "";
    const cardLabel = walletCardLabel(wallet, display, multi ? ". Ketuk untuk melihat semua dompet." : "");
    return `<button type="button" class="wallet-card is-front" style="${face}"
      data-action="${multi ? "wallet-stack-open" : "wallet-stack-pick"}" data-id="${escapeHTML(wallet.id)}"
      ${multi ? 'aria-expanded="false"' : `aria-pressed="${selected}"`} aria-label="${cardLabel}">
      <span class="wallet-card-top"><span class="wallet-card-name"><b>${escapeHTML(wallet.name)}</b><span class="wallet-card-balance${balance < 0 ? " is-negative" : ""}">${rupiah(balance)}</span></span>${monogramMark}</span>
      ${walletCardFoot({ wallet, display })}
    </button>`;
  };

  // Decor plates for the collapsed stack: pure geometry, no text, no focus.
  const peeks = !expanded && multi
    ? [1, 2, 3].slice(0, Math.min(3, ordered.length - 1)).map((depth) => {
      const wallet = ordered[depth];
      return `<span class="wallet-peek is-behind-${depth}" aria-hidden="true" style="--wallet-face: ${walletGradient(wallet.id)}"></span>`;
    }).join("")
    : "";

  return `<section class="wallet-stack-section" data-wallet-stack-section aria-labelledby="wallet-stack-title">
    <div class="wallet-stack-head">
      <h2 id="wallet-stack-title">Dompet saya</h2>
      <span class="wallet-stack-count">${ordered.length} dompet${extra ? ` · +${extra}` : ""}</span>
    </div>
    <div class="wallet-stack${expanded ? " is-expanded" : multi ? " is-stacked" : ""}" data-wallet-stack id="wallet-stack-list">${card(ordered[0], 0)}${expanded ? ordered.slice(1).map((wallet, index) => card(wallet, index + 1)).join("") : ""}${peeks}</div>
  </section>`;
}

function walletCardFoot({ wallet, display }) {
  return `<span class="wallet-card-foot">
    ${walletCardTotals(wallet)}
    ${walletCardDetails({ wallet, display })}
  </span>`;
}

function walletCardTotals(wallet) {
  return `<span class="wallet-card-totals"><span>Pengeluaran <b>${rupiah(wallet.totalSpent)}</b></span><span>Pemasukan <b>${rupiah(wallet.totalIncome)}</b></span></span>`;
}

function walletCardDetails({ wallet, display }) {
  const [statusText, statusSymbol] = labels[display.status];
  const allowanceLeft = display.isBalanceLimited ? wallet.balance : wallet.remainingToday;
  return `<span class="wallet-card-detail">${walletFootText({ wallet, display, allowanceLeft })}</span>
    <span class="wallet-card-status"><span class="status status-${display.status}"><span aria-hidden="true">${statusSymbol}</span>${statusText}</span></span>`;
}

function walletCardLabel(wallet, display, suffix = "") {
  const [statusText] = labels[display.status];
  const allowanceLeft = display.isBalanceLimited ? wallet.balance : wallet.remainingToday;
  return `${escapeHTML(wallet.name)}, saldo ${rupiah(wallet.balance)}, total pengeluaran ${rupiah(wallet.totalSpent)}, total pemasukan ${rupiah(wallet.totalIncome)}, cukup ${wallet.remainingDays} hari, sisa jatah ${rupiah(allowanceLeft)}, ${statusText}${suffix}`;
}

function walletFootText({ wallet, display, allowanceLeft = display.isBalanceLimited ? wallet.balance : wallet.remainingToday }) {
  return `Cukup <b>${wallet.remainingDays} hari</b> · sisa jatah <b>${rupiah(allowanceLeft)}</b>`;
}

export function expenseRow(expense, wallets) {
  if (expense.type === "transfer") {
    const from = wallets.find((item) => item.id === expense.fromWalletId);
    const to = wallets.find((item) => item.id === expense.toWalletId);
    const date = new Date(`${expense.date}T${expense.time || "12:00"}`);
    return `<article class="expense-row transfer-row"><span class="category-mark transfer-mark">${icon("swap", 18)}</span><span class="expense-info"><b>${escapeHTML(from?.name || "Dompet")} → ${escapeHTML(to?.name || "Dompet")}</b><small>${dateLabel(date, { day: "numeric", month: "short", year: "numeric" })} · Transfer${expense.note ? ` · ${escapeHTML(expense.note)}` : ""}${expense.fee ? ` · Biaya ${rupiah(expense.fee)}` : ""}</small></span><b class="expense-amount transfer-amount">${rupiah(expense.amount)}</b><button class="row-edit" data-edit-transfer="${expense.id}" aria-label="Edit transfer">${icon("edit", 16)}</button></article>`;
  }
  const date = new Date(`${expense.date}T${expense.time || "12:00"}`);
  const wallet = wallets.find((item) => item.id === expense.walletId);
  const initial = escapeHTML((expense.category || "L").slice(0, 1).toUpperCase());
  const isIncome = expense.type === "income";
  return `<article class="expense-row"><span class="category-mark category-${escapeHTML(expense.category)}">${initial}</span><span class="expense-info"><b>${escapeHTML(expense.category)}</b><small>${dateLabel(date, { day: "numeric", month: "short", year: "numeric" })} · ${timeLabel(date)} · ${escapeHTML(wallet?.name || "Dompet")}${expense.note ? ` · ${escapeHTML(expense.note)}` : ""}</small></span><b class="expense-amount ${isIncome ? "income-amount" : ""}">${isIncome ? "+" : "-"}${rupiah(expense.amount)}</b><button class="row-edit" data-edit="${expense.id}" aria-label="Edit transaksi">${icon("edit", 16)}</button></article>`;
}

export function modalShell(title, eyebrow, content) {
  return `<div class="modal-backdrop" data-action="close-modal"><section class="modal-card" role="dialog" aria-modal="true" aria-labelledby="modal-title"><div class="modal-head"><div><p class="eyebrow">${eyebrow}</p><h2 id="modal-title">${title}</h2></div><button class="icon-button" data-action="close-modal" aria-label="Tutup">${icon("close")}</button></div>${content}</section></div>`;
}

// Satu komponen select kustom untuk seluruh app; tidak ada select native lagi.
export function selectField(name, value, options, { label, ariaLabel, className = "" } = {}) {
  const current = options.find((option) => String(option.value) === String(value)) || options[0];
  return `<div class="select-field ${className}" data-select="${name}" data-value="${escapeHTML(String(value))}">
    <button type="button" class="select-trigger" data-action="select-toggle" data-name="${name}" aria-haspopup="listbox" aria-expanded="false" aria-label="${escapeHTML(ariaLabel || label || name)}"><span>${escapeHTML(current?.label ?? "")}</span>${icon("chevron", 15)}</button>
    <div class="select-menu" role="listbox" aria-label="${escapeHTML(ariaLabel || label || name)}">${options.map((option) => `<button type="button" class="select-option ${String(option.value) === String(value) ? "is-selected" : ""}" role="option" aria-selected="${String(option.value) === String(value)}" data-action="select-choose" data-name="${name}" data-value="${escapeHTML(option.value)}">${escapeHTML(option.label)}${String(option.value) === String(value) ? icon("check", 15) : ""}</button>`).join("")}</div>
  </div>`;
}

export function choiceField(name, value, options, { ariaLabel, className = "", optionClass = "chip" } = {}) {
  return `<div class="select-field ${className}" data-select="${name}" data-value="${escapeHTML(String(value))}" role="group" aria-label="${escapeHTML(ariaLabel || name)}">${options.map((option) => {
    const selected = String(option.value) === String(value);
    return `<button type="button" class="${optionClass} choice-option${selected ? " is-selected" : ""}" data-choice-option data-action="select-choose" data-name="${escapeHTML(name)}" data-value="${escapeHTML(String(option.value))}" aria-pressed="${selected}">${escapeHTML(option.label)}</button>`;
  }).join("")}</div>`;
}
/**
 * A themed time control. Replaces <input type="time"> so the picker matches the
 * app instead of the platform widget.
 */
export function timeField({ value, target, key, label }) {
  return `<button class="time-value" type="button" data-action="open-time-picker" data-target="${target}" data-key="${escapeHTML(key || "")}" aria-label="${escapeHTML(label)}: ${escapeHTML(value)}, ketuk untuk mengubah">${escapeHTML(value)}</button>`;
}

/**
 * Two scroll columns with scroll snapping, so a flick lands on a value and the
 * selected row stays visible. Preset shortcuts cover the common reminder times.
 */
export function renderTimePicker(picker) {
  const hour = picker.time.slice(0, 2);
  const minute = picker.time.slice(3, 5);
  const column = (kind, label, count, selected) => `<div class="time-column" role="listbox" aria-label="${label}" data-column="${kind}">
    ${Array.from({ length: count }, (_, index) => {
      const value = String(index).padStart(2, "0");
      const active = value === selected;
      return `<button class="time-option ${active ? "is-selected" : ""}" type="button" role="option" aria-selected="${active}" data-action="pick-time" data-kind="${kind}" data-value="${value}">${value}</button>`;
    }).join("")}
  </div>`;
  return `<div class="time-picker" role="group" aria-label="Pilih jam pengingat">
    <div class="time-picker-head"><span class="time-picker-value" aria-live="polite">${escapeHTML(picker.time)}</span><span class="time-picker-hint">WIB</span></div>
    <div class="time-picker-columns">
      <div class="time-picker-col"><span class="time-col-label">Jam</span>${column("hour", "Jam", 24, hour)}</div>
      <div class="time-picker-col"><span class="time-col-label">Menit</span>${column("minute", "Menit", 60, minute)}</div>
    </div>
    <div class="time-picker-presets">
      ${["06:00", "12:00", "18:00", "21:00"].map((preset) => `<button class="time-preset" type="button" data-action="time-preset" data-value="${preset}">${preset}</button>`).join("")}
    </div>
    <div class="time-picker-actions">
      <button class="outline-button" type="button" data-action="close-time-picker">Batal</button>
      <button class="primary-button" type="button" data-action="confirm-time-picker">Pakai ${escapeHTML(picker.time)}</button>
    </div>
  </div>`;
}

/** Three-way theme choice: follow the device, or force light/dark. */
export function renderThemeChoice(theme, font = "md") {
  const options = [
    { value: "system", label: "Ikuti perangkat" },
    { value: "light", label: "Terang" },
    { value: "dark", label: "Gelap" },
  ];
  return `<div class="settings-card">
    <h4 class="ac-subtitle">Tampilan</h4>
    <div class="theme-choice" role="radiogroup" aria-label="Pilih tema tampilan">
      ${options.map((option) => `<button class="theme-option ${theme === option.value ? "is-active" : ""}" type="button" role="radio" aria-checked="${theme === option.value}" data-ac-theme="${option.value}">${escapeHTML(option.label)}</button>`).join("")}
    </div>
    <div class="settings-inline"><span>Ukuran teks</span><b>${escapeHTML(fontLabel(font))}</b></div>
    ${renderFontChoice(font)}
  </div>`;
}

/** Five steps of the type scale. Medium is the size the app ships with. */
export const FONT_SCALE = { xs: 0.85, sm: 0.93, md: 1, lg: 1.12, xl: 1.25 };

export const FONT_STEPS = [
  { value: "xs", label: "Sangat kecil" },
  { value: "sm", label: "Kecil" },
  { value: "md", label: "Sedang" },
  { value: "lg", label: "Besar" },
  { value: "xl", label: "Sangat besar" },
];

export const fontLabel = (font) => FONT_STEPS.find((step) => step.value === font)?.label || "Sedang";

export function renderFontChoice(font = "md") {
  return `<div class="font-choice" role="radiogroup" aria-label="Pilih ukuran teks">
    ${FONT_STEPS.map((step) => `<button class="font-option ${font === step.value ? "is-active" : ""}" type="button" role="radio" aria-checked="${font === step.value}" aria-label="Ukuran teks ${escapeHTML(step.label)}" title="${escapeHTML(step.label)}" data-ac-font="${step.value}"><span style="font-size:${(17 * FONT_SCALE[step.value]).toFixed(1)}px">Aa</span></button>`).join("")}
  </div>`;
}
