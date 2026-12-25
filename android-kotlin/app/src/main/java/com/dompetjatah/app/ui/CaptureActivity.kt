package com.dompetjatah.app.ui

import com.dompetjatah.app.t
import com.dompetjatah.app.autocapture.CaptureReason
import com.dompetjatah.app.domain.Dates
import java.util.Calendar

/** One line of "Aktivitas terakhir": what happened to a watched notification. */
data class CaptureActivityRow(val id: Long, val app: String, val postedAt: Long, val reason: String) {

    val outcome: String
        get() = when (reason) {
            CaptureReason.CAPTURED.name -> t("Masuk ke Konfirmasi")
            CaptureReason.DUPLICATE.name -> t("Dilewati: sudah tercatat")
            CaptureReason.OTP.name -> t("Dilewati: kode rahasia")
            CaptureReason.LOGIN.name -> t("Dilewati: info masuk akun")
            CaptureReason.PROMO.name -> t("Dilewati: promosi")
            CaptureReason.DIGEST.name -> t("Dilewati: ringkasan, bukan transaksi")
            CaptureReason.NO_AMOUNT.name -> t("Dilewati: tidak ada nominal")
            CaptureReason.AMBIGUOUS_AMOUNT.name -> t("Dilewati: ada lebih dari satu nominal")
            CaptureReason.NO_DIRECTION.name -> t("Dilewati: tidak jelas masuk atau keluar")
            CaptureReason.EMPTY_TEXT.name -> t("Dilewati: notifikasi kosong")
            else -> t("Gagal dibaca")
        }

    /** "Hari ini 14.05", "Kemarin 09.30" or "3 Des 2026 14.05". */
    fun timeLabel(now: Long): String {
        val posted = Calendar.getInstance().apply { timeInMillis = postedAt }
        val today = Calendar.getInstance().apply { timeInMillis = now }
        val day = when (Dates.key(posted)) {
            Dates.key(today) -> t("Hari ini")
            Dates.key(Dates.addDays(today, -1)) -> t("Kemarin")
            else -> Dates.short(posted)
        }
        return "$day ${Dates.timeLabel(posted.get(Calendar.HOUR_OF_DAY), posted.get(Calendar.MINUTE))}"
    }
}
