import { escapeHTML, icon, modalShell } from "./ui.js";

/**
 * Markup for the Backup feature: one section inside the Atur modal and one modal.
 *
 * Follows the app's string-template + data-action convention and uses existing
 * design tokens only. Behaviour (download / restore) is wired elsewhere.
 */

const TYPES = [
  { key: "expense", label: "Pengeluaran" },
  { key: "income", label: "Pemasukan" },
  { key: "transfer", label: "Transfer" },
];

const count = (value) => escapeHTML(new Intl.NumberFormat("id-ID").format(Math.max(0, Number(value) || 0)));

export function renderBackupSection() {
  return `<div class="settings-section">
  <h3 class="settings-title">${icon("clock", 16)} Backup</h3>
  <div class="settings-card">
    <button class="settings-action-button" type="button" data-action="open-backup">Kelola backup</button>
    <p class="settings-note">Backup menyimpan semua catatan transaksi, baik Pengeluaran, Pemasukan, maupun Transfer, beserta tanggal dan jamnya.</p>
  </div>
</div>`;
}

export function renderBackupModal({ summary, status = "" } = {}) {
  const data = summary || {};
  const total = Number(data.total) || 0;
  const counts = Object.fromEntries(TYPES.map((type) => [type.key, Number(data[type.key]) || 0]));
  const firstDate = escapeHTML(data.firstDate || "-");
  const lastDate = escapeHTML(data.lastDate || "-");
  const range = firstDate === lastDate ? firstDate : `${firstDate} – ${lastDate}`;

  // Composition strip: one grow-weighted segment per type. Only drawn once
  // there is something to compare.
  const segments = TYPES
    .filter((type) => counts[type.key] > 0)
    .map((type) => `<i class="backup-bar-seg backup-bar-${type.key}" style="--backup-share:${counts[type.key]}"></i>`)
    .join("");

  return modalShell("Backup catatan", "BACKUP", `<div class="settings-section">
    <h3 class="settings-title">${icon("clock", 16)} Isi backup</h3>
    <div class="backup-summary">
      <div class="backup-summary-head">
        <span class="backup-summary-label">Jumlah catatan</span>
        <b class="backup-summary-total">${count(total)}</b>
      </div>
      ${segments ? `<div class="backup-bar" aria-hidden="true">${segments}</div>` : ""}
      <dl class="backup-types">
        ${TYPES.map((type) => `<div class="backup-type backup-type-${type.key}"><dt>${type.label}</dt><dd>${count(counts[type.key])}</dd></div>`).join("")}
      </dl>
      <dl class="backup-meta">
        <div class="backup-meta-row"><dt>Rentang tanggal</dt><dd>${range}</dd></div>
        <div class="backup-meta-row"><dt>Dompet</dt><dd>${count(data.walletCount)}</dd></div>
      </dl>
    </div>
  </div>
  <div class="settings-section">
    <h3 class="settings-title">${icon("swap", 16)} Simpan dan pulihkan</h3>
    <div class="settings-card">
      <button class="primary-button" type="button" data-action="backup-download">Unduh file backup</button>
      <label class="backup-restore">
        <span class="backup-restore-icon" aria-hidden="true">${icon("arrow", 18)}</span>
        <span class="backup-restore-text"><b>Pulihkan dari file</b><small>Pilih file .json hasil backup sebelumnya.</small></span>
        <input class="backup-file-input" id="backup-file" type="file" accept="application/json,.json" aria-label="Pilih file backup JSON">
      </label>
      <p class="settings-note">Memulihkan akan mengganti catatan yang ada sekarang. Simpan file backup di tempat yang aman.</p>
    </div>
    <p class="backup-status" data-backup-status role="status" aria-live="polite">${escapeHTML(status)}</p>
  </div>`);
}
