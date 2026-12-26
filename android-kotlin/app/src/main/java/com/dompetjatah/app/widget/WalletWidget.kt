package com.dompetjatah.app.widget

import com.dompetjatah.app.t
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.dompetjatah.app.MainActivity
import com.dompetjatah.app.R
import com.dompetjatah.app.data.DocumentStore
import com.dompetjatah.app.data.Profiles
import com.dompetjatah.app.domain.Dates
import com.dompetjatah.app.domain.LoadResult
import com.dompetjatah.app.domain.Money
import com.dompetjatah.app.domain.STATUS_EMPTY
import com.dompetjatah.app.domain.STATUS_NEAR
import com.dompetjatah.app.domain.STATUS_OVER
import com.dompetjatah.app.domain.budget
import com.dompetjatah.app.domain.getWalletDisplay

/** What Pengaturan decides for every dompetjatah widget. */
class WidgetPrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("dompet-jatah-widget", Context.MODE_PRIVATE)

    /** Wallet ids shown, in the app's own order; null means every wallet. */
    var walletIds: Set<String>?
        get() = if (prefs.contains(KEY_WALLETS)) prefs.getStringSet(KEY_WALLETS, emptySet())!!.toSet() else null
        set(value) {
            prefs.edit().apply { if (value == null) remove(KEY_WALLETS) else putStringSet(KEY_WALLETS, value) }.apply()
        }

    /** A "Total semua" row above the wallets. */
    var showTotal: Boolean
        get() = prefs.getBoolean(KEY_TOTAL, true)
        set(value) { prefs.edit().putBoolean(KEY_TOTAL, value).apply() }

    /** liquid, hyper or solid. */
    var background: String
        get() = prefs.getString(KEY_BACKGROUND, "liquid")?.takeIf { it in BACKGROUNDS } ?: "liquid"
        set(value) { prefs.edit().putString(KEY_BACKGROUND, if (value in BACKGROUNDS) value else "liquid").apply() }

    companion object {
        private const val KEY_WALLETS = "wallets"
        private const val KEY_TOTAL = "total"
        private const val KEY_BACKGROUND = "background"
        val BACKGROUNDS = listOf("liquid", "hyper", "solid")
    }
}

/**
 * The home screen widget. It reads the saved document itself, so it is right
 * even when the app is closed; the app asks it to redraw after every change.
 * It shows the profile that was open last.
 * The more room it is given, the more wallets it lists.
 */
class WalletWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val rows = loadRows(context)
        for (id in ids) manager.updateAppWidget(id, render(context, rows, manager.getAppWidgetOptions(id)))
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        manager.updateAppWidget(id, render(context, loadRows(context), options))
    }

    data class Row(val name: String, val balance: Long, val days: Int, val allowance: Long, val status: String)

    companion object {
        const val ACTION_ADD = "com.dompetjatah.app.action.ADD_TRANSACTION"

        /** Redraws every placed widget; cheap enough to call after each save. */
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, WalletWidget::class.java))
            if (ids.isEmpty()) return
            runCatching {
                val rows = loadRows(context)
                for (id in ids) manager.updateAppWidget(id, render(context, rows, manager.getAppWidgetOptions(id)))
            }
        }

        /** Asks the launcher to place a widget; false where it cannot (older Android, some launchers). */
        fun requestPin(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
            val manager = context.getSystemService(AppWidgetManager::class.java) ?: return false
            if (!manager.isRequestPinAppWidgetSupported) return false
            return manager.requestPinAppWidget(ComponentName(context, WalletWidget::class.java), null, null)
        }

        fun loadRows(anyContext: Context): List<Row> {
            val context = Profiles.activeContext(anyContext)
            val state = when (val loaded = DocumentStore(context).load()) {
                is LoadResult.Loaded -> loaded.state
                else -> return emptyList()
            }
            if (state.wallets.isEmpty()) return emptyList()
            val budget = state.budget(Dates.now())
            val prefs = WidgetPrefs(context)
            val chosen = prefs.walletIds
            val rows = ArrayList<Row>()
            if (prefs.showTotal) {
                rows += Row(
                    name = t("Total semua"),
                    balance = budget.totalBalance,
                    days = budget.remainingDays,
                    allowance = budget.remainingToday,
                    status = budget.status,
                )
            }
            for (wallet in budget.wallets) {
                if (chosen != null && wallet.id !in chosen) continue
                val display = getWalletDisplay(wallet)
                rows += Row(wallet.name, wallet.balance, wallet.remainingDays, display.amount, display.status)
            }
            return rows
        }

        /** Wide widgets get one line with the status; narrow ones two short lines. */
        private fun detail(row: Row, narrow: Boolean): String =
            if (narrow) t("Cukup {0} hari\nJatah {1}", row.days, Money.rupiah(row.allowance))
            else t("Cukup {0} hari \u00B7 sisa jatah {1} \u00B7 {2}", row.days, Money.rupiah(row.allowance), statusLabel(row.status))

        private fun statusLabel(status: String) = when (status) {
            STATUS_OVER -> t("Keluar jatah")
            STATUS_EMPTY -> t("Habis")
            STATUS_NEAR -> t("Hampir habis")
            else -> t("Aman")
        }

        private fun render(context: Context, rows: List<Row>, options: Bundle?): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_wallets)
            val background = when (WidgetPrefs(Profiles.activeContext(context)).background) {
                "solid" -> R.drawable.widget_bg_solid
                "hyper" -> R.drawable.widget_bg_hyper
                else -> R.drawable.widget_bg_liquid
            }
            views.setInt(R.id.widget_root, "setBackgroundResource", background)

            // Height in dp the launcher gives us; header 36, padding 20, about 44 per row.
            val height = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)?.takeIf { it > 0 }
                ?: options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110) ?: 110
            val width = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 110) ?: 110
            val narrow = width < 240
            val fits = ((height - 56) / (if (narrow) 58 else 42)).coerceAtLeast(1)

            views.setTextViewText(R.id.widget_empty, t("Buka aplikasi untuk membuat dompet."))
            views.setContentDescription(R.id.widget_add, t("Catat transaksi"))
            views.removeAllViews(R.id.widget_rows)
            views.setViewVisibility(R.id.widget_empty, if (rows.isEmpty()) View.VISIBLE else View.GONE)
            for (row in rows.take(fits)) {
                val line = RemoteViews(context.packageName, R.layout.widget_row)
                line.setTextViewText(R.id.row_name, if (narrow && row.name == t("Total semua")) "Total" else row.name)
                line.setTextViewText(R.id.row_balance, Money.rupiah(row.balance))
                line.setTextViewText(R.id.row_detail, detail(row, narrow))
                val tone = when (row.status) {
                    STATUS_OVER, STATUS_EMPTY -> R.color.widget_red
                    STATUS_NEAR -> R.color.widget_amber
                    else -> R.color.widget_muted
                }
                line.setTextColor(R.id.row_detail, context.getColor(tone))
                line.setTextColor(
                    R.id.row_balance,
                    context.getColor(if (row.balance < 0) R.color.widget_red else R.color.widget_ink),
                )
                views.addView(R.id.widget_rows, line)
            }

            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            val open = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            views.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(context, 0, open, flags))
            val add = Intent(context, MainActivity::class.java)
                .setAction(ACTION_ADD)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            views.setOnClickPendingIntent(R.id.widget_add, PendingIntent.getActivity(context, 1, add, flags))
            return views
        }
    }
}
