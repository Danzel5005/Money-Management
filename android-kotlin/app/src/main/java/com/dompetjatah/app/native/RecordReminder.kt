package com.dompetjatah.app.native

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.dompetjatah.app.data.DocumentStore
import com.dompetjatah.app.data.Profiles
import com.dompetjatah.app.domain.AppState
import com.dompetjatah.app.domain.Dates
import com.dompetjatah.app.domain.LoadResult
import com.dompetjatah.app.t
import java.util.Calendar
import kotlin.random.Random

/** "Udah catat belum?": up to twice a day at a random time, quiet once something is recorded. */
class RecordReminder : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        // Only our own alarm has no action, and it is one profile's; the others are a restart or a clock change.
        if (intent.action == null) Profiles.ofIntent(context, intent)?.let { check(it, intent) }
        else Profiles.allContexts(context).forEach { check(it, intent) }
    }

    private fun check(context: Context, intent: Intent) {
        val state = (DocumentStore(context).load() as? LoadResult.Loaded)?.state ?: return
        if (intent.action == null && wanted(state, Dates.key(Dates.now()))) {
            postReminder(context, CHANNEL, t("Pengingat mencatat"), Profiles.slot(context, NOTIFICATION), t("Udah catat belum?"), t("Jajan sekecil apa pun, catat dulu biar jatahmu nggak ngarang."))
        }
        sync(context, state)
    }

    companion object {
        private const val CHANNEL = "catat"
        private const val NOTIFICATION = 42

        /** Half-days, in minutes: 10.00 to 15.30 and 15.30 to 21.00. */
        private val SLOTS = listOf(600 until 930, 930 until 1260)

        private fun wanted(state: AppState, today: String) =
            state.notifications.enabled && state.wallets.isNotEmpty() && state.expenses.none { it.date == today }

        /** The next time to ask. The day seeds the draw, so scheduling again never moves it. */
        fun nextAt(now: Calendar): Calendar = (0..1).asSequence().flatMap { ahead ->
            val day = Dates.startOfDay(Dates.addDays(now, ahead))
            SLOTS.asSequence().map { slot ->
                val minute = slot.random(Random("${Dates.key(day)}-${slot.first}".hashCode()))
                (day.clone() as Calendar).apply { set(Calendar.HOUR_OF_DAY, minute / 60); set(Calendar.MINUTE, minute % 60) }
            }
        }.first { it.timeInMillis > now.timeInMillis }

        fun sync(context: Context, state: AppState) {
            val manager = context.getSystemService(AlarmManager::class.java) ?: return
            val alarm = PendingIntent.getBroadcast(
                context,
                Profiles.slot(context, NOTIFICATION),
                Intent(context, RecordReminder::class.java).putExtra(Profiles.EXTRA, Profiles.idOf(context)),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            if (!wanted(state, Dates.key(Dates.now()))) {
                context.getSystemService(android.app.NotificationManager::class.java)?.cancel(Profiles.slot(context, NOTIFICATION))
            }
            if (!state.notifications.enabled || state.wallets.isEmpty()) manager.cancel(alarm)
            else manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextAt(Dates.now()).timeInMillis, alarm)
        }
    }
}
