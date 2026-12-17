import { confidenceLabel, eligibleForBulkAccept, groupByDay, heldBackFromBulk, providerFor, signedAmount, totals } from "./auto-capture.js";
import { dateLabel, escapeHTML, icon, modalShell, rupiah, timeLabel } from "./ui.js";

/**
 * Markup for the Auto-catat inbox, onboarding and settings.
 *
 * Uses the app's existing string-template + data-action convention and existing
 * design tokens only. No new visual language.
 */

const AVATAR_TONE = {
  gopay: "#00aed6", ovo: "#4c3494", dana: "#118eea", shopeepay: "#ee4d2d",
  bca: "#0060af", livin: "#f5a623", brimo: "#0a5aa8", jago: "#f7b500", lain: "#818a83",
};

function avatar(packageName, size = 40) {
  const provider = providerFor(packageName);
  const background = AVATAR_TONE[provider.tone] || AVATAR_TONE.lain;
  const foreground = ["gopay", "dana", "shopeepay", "livin", "jago", "lain"].includes(provider.tone) ? "#101b14" : "#fff";
  return `<span class="ac-avatar" style="--ac-bg:${background};--ac-fg:${foreground};width:${size}px;height:${size}px" aria-hidden="true">${escapeHTML(provider.initial)}</span>`;
}

function typeMark(type) {
  // Shape + wording, never colour alone.
  return type === "income"
    ? `<span class="ac-type ac-type-in">${icon("check", 12)} Masuk</span>`
    : `<span class="ac-type ac-type-out">${icon("arrow", 12)} Keluar</span>`;
}

function card(item, categories) {
  const provider = providerFor(item.sourcePackage);
  const posted = new Date(item.postedAt);
  const category = item.suggestedCategory || "Lainnya";
  return `<article class="ac-card" data-ac-id="${escapeHTML(item.id)}" data-ac-type="${escapeHTML(item.type)}">
    <div class="ac-card-main">
      ${avatar(item.sourcePackage)}
      <div class="ac-card-body">
        <div class="ac-card-top"><b class="ac-merchant">${escapeHTML(item.merchant || provider.label)}</b>${typeMark(item.type)}</div>
        <div class="ac-card-meta"><span>${escapeHTML(provider.label)}</span><span aria-hidden="true">·</span><span>${timeLabel(posted)}</span></div>
        <div class="ac-card-tags">
          <span class="ac-chip">${icon("wallet", 12)} ${escapeHTML(category)}</span>
          <span class="ac-chip ac-chip-quiet">${escapeHTML(confidenceLabel(item.confidence))}</span>
          ${item.possibleDuplicate ? `<span class="ac-chip ac-chip-warn">${icon("bell", 12)} Mungkin duplikat</span>` : ""}
        </div>
      </div>
      <div class="ac-card-side"><b class="ac-amount ${item.type === "income" ? "income-amount" : ""}">${signedAmount(item)}</b></div>
    </div>
    <div class="ac-actions">
      <button class="ac-btn ac-btn-accept" type="button" data-ac-action="accept" data-ac-id="${escapeHTML(item.id)}" aria-label="Konfirmasi ${escapeHTML(provider.label)} ${escapeHTML(item.merchant || "")}">${icon("check", 16)}<span>Konfirmasi</span></button>
      <button class="ac-btn ac-btn-edit" type="button" data-ac-action="edit" data-ac-id="${escapeHTML(item.id)}" aria-label="Ubah transaksi ${escapeHTML(item.merchant || provider.label)}">${icon("edit", 16)}<span>Edit</span></button>
      <button class="ac-btn ac-btn-ignore" type="button" data-ac-action="ignore" data-ac-id="${escapeHTML(item.id)}" aria-label="Abaikan ${escapeHTML(item.merchant || provider.label)}">${icon("close", 16)}<span>Abaikan</span></button>
    </div>
  </article>`;
}

function inboxHeader(rows, heldBack) {
  const summary = totals(rows);
  return `<div class="ac-header card">
    <div class="ac-header-top">
      <div>
        <p class="eyebrow">AUTO-CATAT</p>
        <h1>Perlu dikonfirmasi</h1>
        <p class="muted">${summary.count ? `${summary.count} transaksi menunggu keputusanmu.` : "Tidak ada yang menunggu."}</p>
      </div>
      <div class="ac-header-total">
        <div><span class="ac-total-label">Masuk</span><b class="ac-total-in">${rupiah(summary.incoming)}</b></div>
        <div><span class="ac-total-label">Keluar</span><b class="ac-total-out">${rupiah(summary.outgoing)}</b></div>
      </div>
    </div>
    ${summary.count ? `<div class="ac-bulk">
      <button class="text-button" type="button" data-ac-action="accept-all" ${eligibleForBulkAccept(rows).length ? "" : "disabled"}>${icon("check", 15)} Terima semua (${eligibleForBulkAccept(rows).length})</button>
      ${heldBack.length ? `<span class="ac-bulk-note">${heldBack.length} ditahan karena mungkin duplikat atau perlu dicek.</span>` : ""}
    </div>` : ""}
  </div>`;
}

function skeleton() {
  return `<div class="ac-skeleton" aria-hidden="true">${Array.from({ length: 3 }).map(() => `<div class="ac-card ac-card-skeleton"><div class="ac-card-main"><span class="ac-avatar sk-dot"></span><div class="ac-card-body"><span class="sk-line sk-line-short"></span><span class="sk-line"></span></div></div></div>`).join("")}</div>`;
}

function permissionCallout(status) {
  return `<button class="ac-permission" type="button" data-ac-action="open-permission">
    <span class="ac-permission-icon">${icon("bell", 18)}</span>
    <span><b>Akses notifikasi belum aktif</b><small>Izinkan Dompet Jatah membaca notifikasi agar transaksi tercatat otomatis.</small></span>
    ${icon("right", 16)}
  </button>`;
}

/**
 * The inbox view.
 *
 * @param {{ loading: boolean, transactions: object[], permission: object|null, categories: object }} view
 */
export function renderInbox(view) {
  const { loading, transactions = [], permission, categories = {} } = view;
  const rows = transactions;
  const heldBack = heldBackFromBulk(rows);
  const groups = groupByDay(rows);

  return `<div class="ac-inbox">
    ${inboxHeader(rows, heldBack)}
    ${permission && !permission.granted ? permissionCallout(permission) : ""}
    ${loading
      ? `<p class="sr-only" role="status">Memuat transaksi menunggu konfirmasi.</p>${skeleton()}`
      : `<div class="ac-list">${groups.map((group) => `<section class="ac-group" aria-labelledby="ac-group-${group.key}">
          <h2 class="ac-group-title" id="ac-group-${group.key}">${escapeHTML(group.label)}</h2>
          ${group.items.map((item) => card(item, categories)).join("")}
        </section>`).join("")}</div>`}
    ${!loading && !rows.length ? emptyState() : ""}
  </div>`;
}

function emptyState() {
  return `<div class="ac-empty card">
    <div class="ac-empty-art" aria-hidden="true">${icon("check", 30)}</div>
    <h2>Semua sudah beres</h2>
    <p class="muted">Transaksi dari notifikasi yang kamu aktifkan akan muncul di sini untuk dikonfirmasi.</p>
    <button class="primary-button" type="button" data-ac-action="open-settings">Atur aplikasi yang dipantau</button>
  </div>`;
}

/** Onboarding: explains exactly what is read, stored and never sent. */
export function renderOnboarding(permission, apps) {
  return `<div class="ac-onboarding">
    <div class="card ac-onboard-card">
      <p class="eyebrow">AUTO-CATAT DARI NOTIFIKASI</p>
      <h1>Catat otomatis, tetap kamu yang putuskan</h1>
      <p class="muted">Dompet Jatah bisa membaca notifikasi transaksi dari aplikasi bank dan e-wallet yang kamu pilih, lalu menaruhnya di kotak masuk untuk dikonfirmasi.</p>
      <ul class="ac-points">
        <li>${icon("check", 16)} <span><b>Tidak pernah otomatis tercatat.</b> Setiap transaksi harus kamu terima, ubah, atau abaikan.</span></li>
        <li>${icon("check", 16)} <span><b>Diproses di perangkatmu.</b> Isi notifikasi tidak dikirim ke server mana pun.</span></li>
        <li>${icon("check", 16)} <span><b>Hanya dari aplikasi pilihanmu.</b> Aplikasi lain diabaikan.</span></li>
        <li>${icon("check", 16)} <span><b>Bisa dicabut kapan saja</b> lewat pengaturan akses notifikasi Android.</span></li>
      </ul>
      <div class="ac-notice">
        <b>Yang penting diketahui</b>
        <p>Akses notifikasi diberikan Android untuk seluruh notifikasi perangkat, bukan hanya aplikasi yang kamu pilih. Dompet Jatah menyaring sendiri dan hanya memproses notifikasi dari aplikasi yang kamu aktifkan.</p>
      </div>
      <button class="primary-button" type="button" data-ac-action="open-permission">
        ${permission && permission.granted ? "Akses notifikasi sudah aktif" : "Buka pengaturan akses notifikasi"}
      </button>
      <p class="ac-fineprint">Belum yakin? Kamu bisa memilih aplikasi nanti di Pengaturan.</p>
    </div>
    <div class="card ac-onboard-card">
      <h2>Aplikasi yang dipantau</h2>
      <p class="muted">Pilih aplikasi yang notifikasinya ingin dibaca.</p>
      <div class="ac-app-list">${apps.map((app) => `<div class="ac-app-row">
        <span class="ac-app-name">${avatar(app.packageName, 32)}<span>${escapeHTML(app.label)}</span></span>
        <button class="switch ${app.enabled ? "is-on" : ""}" type="button" role="switch" aria-checked="${app.enabled}" data-ac-app="${escapeHTML(app.packageName)}" aria-label="Pantau ${escapeHTML(app.label)}"><i></i></button>
      </div>`).join("")}</div>
    </div>
  </div>`;
}

/** Modal "Notifikasi dipantau": struktur dan gaya sama dengan modal "Atur". */
export function renderAutoCaptureSettings({ permission, apps, pendingCount, debug }) {
  const granted = Boolean(permission && permission.granted);
  const rawOn = Boolean(permission && permission.rawLoggingEnabled);
  const appRows = apps.map((app) => `<div class="ac-app-row">
        <span class="ac-app-name">${avatar(app.packageName, 28)}<span>${escapeHTML(app.label)}</span></span>
        <button class="switch ${app.enabled ? "is-on" : ""}" type="button" role="switch" aria-checked="${app.enabled}" data-ac-app="${escapeHTML(app.packageName)}" aria-label="Pantau ${escapeHTML(app.label)}"><i></i></button>
      </div>`).join("");
  return modalShell("Notifikasi dipantau", "PENGATURAN", `<div class="settings-section">
    <h3 class="settings-title">${icon("bell", 16)} Akses notifikasi</h3>
    <div class="settings-card">
      <div class="settings-inline"><span>Status izin</span><b class="${granted ? "permission-ok" : "permission-warn"}">${granted ? "Sudah diizinkan" : "Belum diizinkan"}</b></div>
      <button class="settings-action-button" type="button" data-ac-action="open-permission">${granted ? "Kelola akses notifikasi" : "Aktifkan akses notifikasi"}</button>
      <p class="settings-note">${pendingCount} transaksi menunggu konfirmasi.</p>
      <button class="settings-action-button" type="button" data-ac-action="open-inbox">Buka kotak konfirmasi</button>
    </div>
  </div>
  <div class="settings-section">
    <h3 class="settings-title">${icon("wallet", 16)} Aplikasi dipantau</h3>
    <div class="settings-card"><div class="ac-app-list compact">${appRows}</div></div>
  </div>
  <div class="settings-section">
    <h3 class="settings-title">${icon("settings", 16)} Daya tahan baterai</h3>
    <div class="settings-card">
      <p class="settings-note">Beberapa ponsel menghentikan aplikasi di latar belakang. Jika transaksi tidak muncul, izinkan Dompet Jatah berjalan tanpa batas baterai.</p>
      <button class="settings-action-button" type="button" data-ac-action="open-battery">Panduan baterai</button>
    </div>
  </div>
  <div class="settings-section">
    <h3 class="settings-title">${icon("check", 16)} Privasi</h3>
    <div class="settings-card">
      <div class="settings-inline"><span>Simpan teks notifikasi mentah</span><button class="switch ${rawOn ? "is-on" : ""}" type="button" role="switch" aria-checked="${rawOn}" data-ac-action="toggle-raw" aria-label="Simpan teks notifikasi mentah"><i></i></button></div>
      <p class="settings-note">Mati secara default. Jika dinyalakan, teks disimpan maksimal 30 hari untuk membantu pemeriksaan.</p>
    </div>
  </div>
  ${debug ? `<div class="settings-section">
    <h3 class="settings-title">${icon("settings", 16)} Alat debug</h3>
    <div class="settings-card">
      <button class="settings-action-button" type="button" data-ac-action="open-parser-test">Uji parser notifikasi</button>
      <p class="settings-note">Hanya tersedia pada build debug.</p>
    </div>
  </div>` : ""}
  <div class="settings-section">
    <div class="settings-card"><button class="danger-button" type="button" data-ac-action="delete-pending">${icon("trash", 17)} Hapus semua transaksi menunggu</button></div>
    <div class="modal-actions"><button class="outline-button" type="button" data-action="back-wallets">Kembali</button></div>
  </div>`);
}

/** Debug-only parser test panel. */
export function renderParserTest(result, apps) {
  return modalShell("Uji parser", "DEBUG", `<div class="ac-parser-test">
    <p class="settings-note">Hanya untuk build debug. Tempel contoh notifikasi untuk memeriksa apakah parser membacanya.</p>
    <form id="ac-parser-form" class="form-stack">
      <div class="form-control"><span>Aplikasi</span>
        <select name="packageName" aria-label="Pilih aplikasi">${apps.map((app) => `<option value="${escapeHTML(app.packageName)}">${escapeHTML(app.label)}</option>`).join("")}</select>
      </div>
      <label>Judul<input name="title" maxlength="120" placeholder="GoPay"></label>
      <label>Teks<input name="text" maxlength="400" placeholder="Pembayaran Rp25.000 berhasil"></label>
      <button class="primary-button" type="submit">Uji parser</button>
    </form>
    ${result ? `<div class="ac-parser-result"><pre>${escapeHTML(JSON.stringify(result, null, 2))}</pre></div>` : ""}
  </div>`);
}

export { dateLabel };
