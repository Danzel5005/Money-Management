import { DailyNotifications, isNativePlatform } from "./native.js";
import { buildNotificationSnapshot, toDateKey } from "./budget.js";
import { app, showToast } from "./dom.js";
import { render } from "./repaint.js";
import { autoCapture, currentBudget, state, ui } from "./store.js";
import { permissionStatus } from "./ui.js";
import { autoCaptureAvailable } from "./auto-capture-flow.js";

/**
 * Daily reminders: the permission status shown in Atur, and the snapshot the
 * alarm reads when the app is not running.
 */

export function syncNotifications() {
  if (!isNativePlatform() || !state.wallets.length) return;
  const budget = currentBudget();
  const snapshot = buildNotificationSnapshot(budget.wallets, toDateKey(new Date()));
  DailyNotifications.updateSnapshot({
    wallets: snapshot.wallets,
    dateKey: snapshot.dateKey,
    times: state.notifications.times,
    enabled: state.notifications.enabled,
  }).catch((error) => console.error("Jadwal notifikasi tidak dapat diperbarui.", error));
}

// Notifikasi and Auto-catat show one shared status: a dialog must never claim
// one is allowed and the other is not.
export function settingsPermission() {
  if (!ui.notifyPermission) return null;
  if (!autoCaptureAvailable()) return ui.notifyPermission;
  if (autoCapture.error) return { checkFailed: true };
  if (!autoCapture.loaded || !autoCapture.permission) return null;
  return {
    notificationsAllowed: Boolean(ui.notifyPermission.notificationsAllowed && autoCapture.permission.granted),
  };
}

export function refreshPermissionLabels() {
  const status = permissionStatus(settingsPermission());
  app.querySelectorAll("[data-permission-label], [data-ac-permission-label]").forEach((label) => {
    label.textContent = status.text;
    label.classList.toggle("permission-ok", status.allowed);
    label.classList.toggle("permission-warn", !status.allowed);
  });
}

export async function refreshPermission() {
  try {
    if (isNativePlatform()) {
      ui.notifyPermission = await DailyNotifications.getStatus();
    } else if (typeof Notification !== "undefined") {
      ui.notifyPermission = { notificationsAllowed: Notification.permission === "granted", exactAlarmAllowed: true };
    } else {
      ui.notifyPermission = { notificationsAllowed: false, exactAlarmAllowed: false };
    }
  } catch (error) {
    console.error("Status izin notifikasi tidak dapat dibaca.", error);
    ui.notifyPermission = { notificationsAllowed: false, exactAlarmAllowed: false };
  }
  refreshPermissionLabels();
  const button = app.querySelector('[data-action="request-notifications"]');
  if (button) button.hidden = Boolean(ui.notifyPermission.notificationsAllowed);
  return ui.notifyPermission;
}

export async function requestNotifications() {
  try {
    if (!isNativePlatform()) {
      if (typeof Notification === "undefined") {
        showToast("Peramban ini tidak mendukung notifikasi.");
      } else {
        const permission = await Notification.requestPermission();
        ui.notifyPermission = { notificationsAllowed: permission === "granted", exactAlarmAllowed: true };
        showToast(permission === "granted" ? "Izin notifikasi aktif." : "Izin notifikasi belum diberikan.");
      }
      await refreshPermission();
      if (ui.modalType === "wallets") render();
      return;
    }
    const result = await DailyNotifications.requestPermissions();
    ui.notifyPermission = result;
    if (!result.notificationsAllowed) {
      // Sudah ditolak permanen: satu-satunya jalan adalah pengaturan sistem.
      await DailyNotifications.openSettings();
      showToast("Aktifkan izin notifikasi di pengaturan sistem.");
    } else if (!result.exactAlarmAllowed) {
      showToast("Notifikasi aktif. Aktifkan alarm tepat pada pengaturan Android.");
    } else {
      showToast("Izin notifikasi dan alarm aktif.");
    }
  } catch (error) {
    console.error("Izin notifikasi tidak dapat diminta.", error);
    showToast("Pengaturan notifikasi tidak dapat dibuka.");
  }
  await refreshPermission();
  if (ui.modalType === "wallets") render();
}
