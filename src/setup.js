import { app } from "./dom.js";
import { icon } from "./ui.js";

/**
 * First run: the only screen shown before any dompet exists.
 *
 * It is deliberately a single form — one dompet, one balance, one daily
 * allowance — because nothing else in the app is useful without them.
 */
export function renderSetup() {
  app.innerHTML = `
    <main class="setup-shell">
      <div class="setup-card">
        <a class="brand setup-brand" href="#"><span class="brand-mark">${icon("wallet", 21)}</span><span>dompet<span class="brand-soft">jatah</span></span></a>
        <p class="eyebrow">MULAI DENGAN RENCANA</p>
        <h1>Uangmu, punya<br>arah yang jelas.</h1>
        <p class="setup-copy">Buat Dompet Utama dan tentukan jatah harian agar saldomu terpantau.</p>
        <form id="setup-form" class="form-stack">
          <label>Nama dompet<input name="name" value="Dompet Utama" maxlength="32" required></label>
          <label>Saldo awal<div class="money-input"><span>Rp</span><input name="amount" type="text" inputmode="numeric" data-currency-input placeholder="3.000.000" required></div></label>
          <label>Jatah harian <span class="optional">(opsional)</span><div class="money-input"><span>Rp</span><input name="dailyAllowance" type="text" inputmode="numeric" data-currency-input placeholder="100.000"></div></label>
          <p class="form-error" aria-live="polite"></p>
          <button class="primary-button" type="submit">Buat dompet <span>${icon("arrow", 18)}</span></button>
        </form>
        <p class="privacy-note">${icon("wallet", 15)} Disimpan di perangkatmu, tanpa perlu akun.</p>
      </div>
      <div class="setup-art"><div class="art-halo"></div><div class="art-card art-card-back"><span>JATAH HARIAN</span><b>Rp100.000</b><small>Masih di jalurmu</small></div><div class="art-card art-card-front"><span>SALDO TERSISA</span><b>Rp2.800.000</b><div class="art-progress"><i></i></div><small>${icon("chart", 14)} Cukup untuk 28 hari lagi</small></div><div class="art-orbit orbit-one"></div><div class="art-orbit orbit-two"></div><div class="art-dot"></div></div>
    </main>`;
}
