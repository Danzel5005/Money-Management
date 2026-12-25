package com.dompetjatah.app.domain

import com.dompetjatah.app.t
import org.json.JSONObject
import java.util.Calendar

/** Something to save for, either set aside inside a wallet or with a wallet of its own. */
data class Goal(
    val id: String,
    val name: String,
    val target: Long,
    val walletId: String,
    /** The whole balance of the wallet is the savings; [saved] is unused. */
    val separate: Boolean,
    /** Set aside inside the wallet; the balance itself never changes. */
    val saved: Long = 0L,
    val deadline: String? = null,
    val extra: Map<String, Any?> = emptyMap(),
) {
    fun collected(state: AppState): Long =
        if (!separate) saved
        else state.wallets.firstOrNull { it.id == walletId }?.let { getWalletBalance(it, state.expenses).coerceAtLeast(0L) } ?: 0L

    fun toJson(): JSONObject {
        val json = JSONObject()
        for ((key, value) in extra) putValue(json, key, value)
        json.put("id", id)
        json.put("name", name)
        json.put("target", target)
        json.put("walletId", walletId)
        json.put("separate", separate)
        json.put("saved", saved)
        if (deadline != null) json.put("deadline", deadline)
        return json
    }

    companion object {
        private val KNOWN = setOf("id", "name", "target", "walletId", "separate", "saved", "deadline")

        fun listFrom(json: JSONObject): List<Goal> = json.optJSONArray("goals").toObjectList().map { raw ->
            Goal(
                id = raw.optString("id").ifEmpty { newId() },
                name = raw.optString("name"),
                target = raw.optLong("target", 0L).coerceAtLeast(0L),
                walletId = raw.optString("walletId"),
                separate = raw.optBoolean("separate", false),
                saved = raw.optLong("saved", 0L).coerceAtLeast(0L),
                deadline = raw.optStringOrNull("deadline")?.takeIf { Dates.parseKey(it) != null },
                extra = extras(raw, KNOWN),
            )
        }
    }
}

/** Money inside this wallet that is meant for something else. */
fun setAside(goals: List<Goal>, walletId: String): Long =
    goals.filter { !it.separate && it.walletId == walletId }.sumOf { it.saved }

/** The part of a balance that is free to spend. Spending into savings leaves nothing, not a debt. */
fun freeBalance(balance: Long, setAside: Long): Long = if (setAside <= 0) balance else maxOf(balance - setAside, minOf(balance, 0L))

/** How much of [amount] would come out of the savings; only a warning, never a refusal. */
fun savingsUsed(state: AppState, walletId: String?, balance: Long, amount: Long): Long {
    val aside = setAside(state.goals, walletId ?: return 0L)
    return if (aside <= 0 || amount > balance) 0L else (amount - freeBalance(balance, aside)).coerceIn(0L, aside)
}

/** Why [goal] can not be saved, or null. */
fun goalProblem(state: AppState, goal: Goal): String? {
    val wallet = state.wallets.firstOrNull { it.id == goal.walletId }
    val others = state.goals.filter { it.id != goal.id && it.walletId == goal.walletId }
    val before = state.goals.firstOrNull { it.id == goal.id }?.saved ?: 0L
    return when {
        goal.name.isBlank() -> t("Isi nama target.")
        !Money.isSafe(goal.target) || goal.target <= 0 -> t("Isi jumlah yang ingin dikumpulkan.")
        wallet == null -> t("Pilih dompetnya dulu.")
        others.any { it.separate } || (goal.separate && others.isNotEmpty()) -> t("Dompet ini sudah dipakai target lain.")
        goal.saved < 0 -> t("Nominalnya melebihi yang sudah disisihkan.")
        goal.saved > before && goal.saved + others.sumOf { it.saved } > getWalletBalance(wallet, state.expenses) ->
            t("Nominalnya melebihi saldo yang masih bebas di {0}.", wallet.name)
        else -> null
    }
}

/** What to put away each month to be done in time; null without a deadline ahead or once it is reached. */
fun monthlySuggestion(target: Long, collected: Long, deadline: String?, today: Calendar): Long? {
    val end = deadline?.let { Dates.parseKey(it) } ?: return null
    if (collected >= target || Dates.key(end) < Dates.key(today)) return null
    val months = (end.get(Calendar.YEAR) - today.get(Calendar.YEAR)) * 12 + end.get(Calendar.MONTH) - today.get(Calendar.MONTH) -
        (if (end.get(Calendar.DAY_OF_MONTH) < today.get(Calendar.DAY_OF_MONTH)) 1 else 0)
    val parts = maxOf(months, 1)
    return (target - collected + parts - 1) / parts
}
