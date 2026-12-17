package com.dompetjatah.app.domain

import org.junit.Assert.assertEquals
import java.util.Calendar

/** Clock helpers so the tests read like the JavaScript ones they were ported from. */
fun date(year: Int, month: Int, day: Int): Calendar = Calendar.getInstance().apply {
    clear()
    set(year, month - 1, day)
}

fun wallet(
    id: String,
    amount: Long,
    periods: Int = 0,
    dailyAllowance: Long? = null,
    startDate: String? = null,
    mode: String? = null,
    name: String = "Dompet",
    extra: Map<String, Any?> = emptyMap(),
): Wallet = Wallet(
    id = id,
    name = name,
    amount = amount,
    dailyAllowance = dailyAllowance,
    startDate = startDate,
    periods = periods,
    mode = mode,
    extra = extra,
)

fun entry(
    id: String,
    type: String = TYPE_EXPENSE,
    walletId: String? = "w1",
    amount: Long = 0,
    category: String? = null,
    date: String = "2026-11-07",
    time: String? = "12:00",
    timestamp: String? = null,
    note: String? = null,
    fee: Long? = null,
    fromWalletId: String? = null,
    toWalletId: String? = null,
    linkedTransferId: String? = null,
): Entry = Entry(
    id = id,
    type = type,
    walletId = walletId,
    amount = amount,
    category = category,
    note = note,
    date = date,
    time = time,
    timestamp = timestamp ?: "${date}T${time ?: "12:00"}:00",
    fee = fee,
    fromWalletId = fromWalletId,
    toWalletId = toWalletId,
    linkedTransferId = linkedTransferId,
)

fun assertEqualsDate(expected: Calendar, actual: Calendar, message: String = "") {
    assertEquals("$message date key", Dates.key(expected), Dates.key(actual))
}
