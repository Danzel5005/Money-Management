package com.dompetjatah.app.native

import com.dompetjatah.app.t
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.dompetjatah.app.DailyAlarmReceiver
import com.dompetjatah.app.R
import com.dompetjatah.app.data.DocumentStore
import com.dompetjatah.app.data.Profiles
import com.dompetjatah.app.domain.Bill
import com.dompetjatah.app.domain.Dates
import com.dompetjatah.app.domain.LoadResult
import com.dompetjatah.app.domain.billNotice
import com.dompetjatah.app.domain.dues
import java.util.Calendar

/**
 * One look at the bills every morning: the day before, the day itself and the
 * day after a due date. Separate from the daily allowance reminders, so turning
 * those off does not silence a bill.
 */
class BillReminder : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        // Only our own alarm has no action, and it is one profile's; a restart concerns them all.
        if (intent.action == null) Profiles.ofIntent(context, intent)?.let { check(it, intent) }
        else Profiles.allContexts(context).forEach { check(it, intent) }
    }

    private fun check(context: Context, intent: Intent) {
        val bills = (DocumentStore(context).load() as? LoadResult.Loaded)?.state?.dues.orEmpty()
        // A phone started after nine missed that alarm.
        val missed = intent.action == Intent.ACTION_BOOT_COMPLETED && Dates.now().get(Calendar.HOUR_OF_DAY) >= HOUR
        if (intent.action == null || missed) notify(context, bills)
        schedule(context, bills)
    }

    companion object {
        private const val CHANNEL = "tagihan"

        /** Clear of the daily reminders (10 to 33) and the update notice (40). */
        private const val NOTIFICATION = 41
        private const val HOUR = 9

        /** After any change: takes back a notice that no longer applies, then sets the next alarm. */
        fun sync(context: Context, bills: List<Bill>) {
            if (billNotice(bills, Dates.key(Dates.now())) == null) {
                context.getSystemService(NotificationManager::class.java)?.cancel(Profiles.slot(context, NOTIFICATION))
            }
            schedule(context, bills)
        }

        private fun schedule(context: Context, bills: List<Bill>) {
            val manager = context.getSystemService(AlarmManager::class.java) ?: return
            val alarm = PendingIntent.getBroadcast(
                context,
                Profiles.slot(context, NOTIFICATION),
                Intent(context, BillReminder::class.java).putExtra(Profiles.EXTRA, Profiles.idOf(context)),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            if (bills.none { it.nextDue() != null }) {
                manager.cancel(alarm)
                return
            }
            val next = Dates.startOfDay(Dates.now()).apply { set(Calendar.HOUR_OF_DAY, HOUR) }
            if (next.timeInMillis <= System.currentTimeMillis()) next.add(Calendar.DAY_OF_MONTH, 1)
            // Inexact: a bill can wait some minutes, so it does not need the exact-alarm permission.
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.timeInMillis, alarm)
        }

        private fun notify(context: Context, bills: List<Bill>) {
            val notice = billNotice(bills, Dates.key(Dates.now())) ?: return
            postReminder(context, CHANNEL, t("Pengingat tagihan"), Profiles.slot(context, NOTIFICATION), notice.title, notice.text)
        }
    }
}

/** One reminder that opens the app in its own profile; silent when notifications are off. */
internal fun postReminder(context: Context, channel: String, channelName: String, id: Int, title: String, text: String) {
    val manager = context.getSystemService(NotificationManager::class.java) ?: return
    if (!DailyAlarmReceiver.notificationsAllowed(context)) return
    if (Build.VERSION.SDK_INT >= 26) {
        manager.createNotificationChannel(NotificationChannel(channel, channelName, NotificationManager.IMPORTANCE_DEFAULT))
    }
    val open = PendingIntent.getActivity(
        context,
        id,
        context.packageManager.getLaunchIntentForPackage(context.packageName)?.putExtra(Profiles.EXTRA, Profiles.idOf(context)) ?: return,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    @Suppress("DEPRECATION")
    val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(context, channel) else Notification.Builder(context)
    manager.notify(
        id,
        builder.setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(Profiles.label(context, title))
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build(),
    )
}
