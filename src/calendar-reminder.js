import { CapacitorCalendar, isNativePlatform } from "./native.js";
import { showToast } from "./dom.js";
import { currentBudget } from "./store.js";
import { dateLabel, rupiah } from "./ui.js";

/**
 * Device calendar reminder for the day the money is expected to run out.
 *
 * Re-uses the single event with this title instead of adding another one each
 * time the button is pressed, and cleans up duplicates left by older versions.
 */

const TITLE = "Hari terakhir jatah habis";

export async function createCalendarReminder() {
  try {
    if (isNativePlatform()) {
      const { result } = await CapacitorCalendar.requestFullCalendarAccess();
      if (result !== "granted") {
        showToast("Izin kalender belum diberikan.");
        return;
      }
    }
    const budget = currentBudget();
    const startDate = new Date(budget.expectedExhaustionDate);
    startDate.setHours(20, 0, 0, 0);
    const endDate = new Date(startDate.getTime() + 30 * 60 * 1000);
    const reminderDate = dateLabel(startDate, { day: "2-digit", month: "short", year: "numeric" });
    const description = `Saldo saat ini: ${rupiah(budget.totalBalance)}\nJatah harian: ${rupiah(budget.dailyAllowance)}\nPerkiraan habis: ${reminderDate}\nKurangi pengeluaran harian atau tambah pemasukan sebelum tanggal ini.`;
    if (isNativePlatform()) {
      const from = new Date();
      const to = new Date(from);
      to.setFullYear(to.getFullYear() + 10);
      const { result: events } = await CapacitorCalendar.listEventsInRange({ from: from.getTime(), to: to.getTime() });
      const matches = events.filter((event) => event.title === TITLE);
      const existing = matches[0];
      if (existing) {
        await CapacitorCalendar.modifyEvent({ id: existing.id, calendarId: existing.calendarId || undefined, title: TITLE, description, startDate: startDate.getTime(), endDate: endDate.getTime() });
        for (const duplicate of matches.slice(1)) await CapacitorCalendar.deleteEvent({ id: duplicate.id, calendarId: duplicate.calendarId || undefined });
      } else {
        await CapacitorCalendar.createEvent({ title: TITLE, description, startDate: startDate.getTime(), endDate: endDate.getTime() });
      }
      showToast(existing ? "Pengingat kalender diperbarui." : "Pengingat kalender dibuat.");
    } else {
      await CapacitorCalendar.createEvent({ title: TITLE, description, startDate: startDate.getTime(), endDate: endDate.getTime(), autoDownloadIcsFile: true });
      showToast("Berkas pengingat kalender disiapkan.");
    }
  } catch (error) {
    console.error("Pengingat kalender tidak dapat dibuat.", error);
    showToast("Kalender tidak dapat dibuka.");
  }
}
