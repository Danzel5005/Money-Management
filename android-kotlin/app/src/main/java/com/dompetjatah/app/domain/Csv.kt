package com.dompetjatah.app.domain

import com.dompetjatah.app.Language
import com.dompetjatah.app.categoryLabel
import com.dompetjatah.app.t

/** Every record, oldest first, as a file that Excel and Google Sheets open directly. */
fun transactionsCsv(state: AppState): String {
    val transfers = state.expenses.filter { it.isTransfer }.map { it.id }.toSet()
    fun wallet(id: String?) = if (id == null) "" else state.wallets.firstOrNull { it.id == id }?.name ?: t("Dompet dihapus")
    val header = listOf(
        t("Tanggal"), if (Language.english) "Time" else "Jam", t("Jenis"), t("Dompet"), t("Dompet tujuan"),
        t("Kategori"), t("Catatan"), t("Nominal"), t("Biaya admin"),
    )
    val rows = state.expenses
        // The fee is already in its transfer's row.
        .filterNot { it.linkedTransferId in transfers }
        .sortedWith(compareBy({ it.date }, { it.time ?: "" }))
        .map { entry ->
            listOf(
                entry.date,
                entry.time.orEmpty(),
                csvType(entry),
                csvText(wallet(if (entry.isTransfer) entry.fromWalletId else entry.walletId)),
                csvText(if (entry.isTransfer) wallet(entry.toWalletId) else ""),
                csvText(if (entry.isTransfer || !entry.isReported) "" else categoryLabel(entry.category ?: "Lainnya")),
                csvText(entry.note.orEmpty()),
                entry.amount.toString(),
                (entry.fee ?: 0L).toString(),
            )
        }
    // The mark at the start tells Excel the text is UTF-8.
    return "\uFEFF" + (listOf(header) + rows).joinToString("") { row -> row.joinToString(";", postfix = "\r\n") }
}

private fun csvType(entry: Entry): String {
    val income = entry.isIncome
    return when {
        entry.isTransfer -> "Transfer"
        entry.kind == KIND_ADJUSTMENT -> if (income) t("Penyesuaian masuk") else t("Penyesuaian keluar")
        entry.kind == KIND_DEBT -> if (income) t("Utang-piutang masuk") else t("Utang-piutang keluar")
        else -> if (income) t("Pemasukan") else t("Pengeluaran")
    }
}

/** A note that starts like a formula must stay a note, or a spreadsheet would run it. */
private fun csvText(value: String): String {
    val safe = if (value.firstOrNull()?.let { it in "=+-@\t\r" } == true) "'$value" else value
    return if (safe.any { it in ";\"\r\n" }) "\"${safe.replace("\"", "\"\"")}\"" else safe
}
