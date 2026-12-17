import { FinanceExport, isNativePlatform } from "./native.js";
import { backupFilename, createBackup, parseBackup, serializeBackup } from "./backup.js";
import { app } from "./dom.js";
import { askConfirmation } from "./navigation.js";
import { state, ui } from "./store.js";

/**
 * Save and restore the whole record as one JSON file.
 *
 * The format belongs to backup.js — this module only gets the bytes to and from
 * the user. Restore always goes through the confirmation sheet first.
 */

export function setBackupStatus(message) {
  ui.backupStatus = message;
  const status = app.querySelector("[data-backup-status]");
  if (status) status.textContent = message;
}

export function downloadBackup() {
  const filename = backupFilename(new Date());
  const data = serializeBackup(createBackup(state));
  if (isNativePlatform()) {
    FinanceExport.saveBackup({ filename, data }).then(() => {
      setBackupStatus("File backup siap dibagikan.");
    }).catch((error) => {
      console.error("Backup tidak dapat disimpan.", error);
      setBackupStatus("Backup tidak dapat disimpan.");
    });
    return;
  }
  try {
    const url = URL.createObjectURL(new Blob([data], { type: "application/json" }));
    const link = document.createElement("a");
    link.href = url;
    link.download = filename;
    document.body.append(link);
    link.click();
    link.remove();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
    setBackupStatus("File backup diunduh.");
  } catch (error) {
    console.error("Backup tidak dapat diunduh.", error);
    setBackupStatus("Backup tidak dapat disimpan.");
  }
}

export async function restoreBackupFile(input) {
  const file = input.files?.[0];
  if (!file) return;
  let text = "";
  try {
    text = await file.text();
  } catch (error) {
    console.error("File backup tidak dapat dibaca.", error);
    setBackupStatus("File backup tidak dapat dibaca.");
    input.value = "";
    return;
  }
  const parsed = parseBackup(text);
  input.value = "";
  if (!parsed.ok) {
    setBackupStatus(parsed.error);
    return;
  }
  ui.backupStatus = "";
  askConfirmation({
    title: "Pulihkan backup?",
    message: "Semua catatan, dompet, dan pengaturan yang ada sekarang akan diganti dengan isi file backup.",
    action: "restore-backup",
    payload: { state: parsed.state },
    danger: true,
    confirmLabel: "Pulihkan",
  });
}
