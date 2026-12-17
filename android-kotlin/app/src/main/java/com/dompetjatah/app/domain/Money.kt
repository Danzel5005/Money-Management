package com.dompetjatah.app.domain

import java.util.Locale
import kotlin.math.abs

/** Rupiah formatting, identical to `formatRupiah` + `rupiah` in the web app. */
object Money {
    fun formatRupiah(amount: Long): String = "Rp" + group(abs(amount))

    /** `rupiah()` keeps a leading minus outside the currency prefix: "-Rp250.000". */
    fun rupiah(amount: Long): String = (if (amount < 0) "-" else "") + formatRupiah(amount)

    fun group(value: Long): String {
        val digits = abs(value).toString()
        val builder = StringBuilder()
        for ((index, character) in digits.withIndex()) {
            if (index > 0 && (digits.length - index) % 3 == 0) builder.append('.')
            builder.append(character)
        }
        return builder.toString()
    }

    /** `formatCurrencyInput`: digits only, grouped. Empty for zero, like the web app. */
    fun formatInput(amount: Long): String = if (amount == 0L) "" else group(amount)

    fun formatInput(value: String?): String = formatInput(parseInput(value))

    /** `parseCurrencyInput`: strips every non-digit. */
    fun parseInput(value: String?): Long {
        if (value == null) return 0L
        val digits = value.filter { it in '0'..'9' }
        if (digits.isEmpty()) return 0L
        return digits.toLongOrNull() ?: Long.MAX_VALUE
    }

    /** `Number.isSafeInteger` — the app refuses amounts it cannot add exactly. */
    fun isSafe(amount: Long): Boolean = amount in -9007199254740991L..9007199254740991L

    fun percentLabel(value: Double): String = String.format(Locale.US, "%.0f", value * 100)
}
