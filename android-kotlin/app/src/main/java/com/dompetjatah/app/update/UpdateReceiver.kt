package com.dompetjatah.app.update

import com.dompetjatah.app.t
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import com.dompetjatah.app.BuildConfig
import com.dompetjatah.app.DailyAlarmReceiver
import com.dompetjatah.app.R

/** The installer's answers, and the first moment of the new version. */
class UpdateReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            if (installedByItself(context)) announce(context)
            return
        }
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val dialog = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
                Updater.onWaiting()
                if (dialog != null) runCatching { context.startActivity(dialog.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
            // The new version replaces this process; nothing here is left to update.
            PackageInstaller.STATUS_SUCCESS -> Unit
            PackageInstaller.STATUS_FAILURE_ABORTED -> Updater.onWaiting()
            PackageInstaller.STATUS_FAILURE_STORAGE ->
                Updater.fail(t("Ruang penyimpanan tidak cukup untuk memasang pembaruan."))
            PackageInstaller.STATUS_FAILURE_BLOCKED ->
                Updater.fail(t("Pemasangan diblokir oleh Android atau Play Protect."))
            else -> Updater.fail(t("Android menolak pembaruan ini. Catatanmu tidak berubah."))
        }
    }

    /** False after an install from a browser or the file manager, which has its own "Buka". */
    private fun installedByItself(context: Context): Boolean {
        val manager = context.packageManager
        @Suppress("DEPRECATION")
        val installer = if (Build.VERSION.SDK_INT >= 30) manager.getInstallSourceInfo(context.packageName).installingPackageName
        else manager.getInstallerPackageName(context.packageName)
        return installer == context.packageName
    }

    /** Android 17 reopens the app by itself; where it stays closed, this is the way back. */
    private fun announce(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (!DailyAlarmReceiver.notificationsAllowed(context)) return
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, t("Pembaruan aplikasi"), NotificationManager.IMPORTANCE_DEFAULT),
            )
        }
        val open = PendingIntent.getActivity(
            context,
            NOTIFICATION,
            context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        @Suppress("DEPRECATION")
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(context, CHANNEL) else Notification.Builder(context)
        manager.notify(
            NOTIFICATION,
            builder.setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(t("Dompet DEN sudah versi {0}", versionLabel(BuildConfig.VERSION_NAME)))
                .setContentText(t("Ketuk untuk membuka."))
                .setContentIntent(open)
                .setAutoCancel(true)
                .build(),
        )
    }

    companion object {
        private const val CHANNEL = "pembaruan"

        /** Clear of the reminders, which use 10 to 33. */
        private const val NOTIFICATION = 40

        fun clearAnnouncement(context: Context) {
            context.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION)
        }
    }
}
