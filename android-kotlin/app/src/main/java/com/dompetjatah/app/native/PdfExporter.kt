package com.dompetjatah.app.native

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.util.ArrayList

/**
 * PDF report export, ported from `FinanceExportPlugin.java`.
 *
 * Page geometry, column positions, font sizes and row order are unchanged: the
 * file a user shares has to look like the one the previous build produced. Only
 * the transport changed — a Compose screen calls this directly instead of going
 * through a bridge.
 */
object PdfExporter {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val LEFT = 36
    private const val BOTTOM = 800
    private val COLUMN_X = intArrayOf(36, 110, 211, 302, 457)
    private val COLUMN_WIDTH = intArrayOf(68, 96, 86, 148, 100)

    data class Row(
        val type: String,
        val date: String,
        val category: String,
        val wallet: String,
        val note: String,
        val amount: String,
    )

    data class Report(
        val rows: List<Row>,
        val from: String,
        val to: String,
        val walletLabel: String,
        val totalIncome: String,
        val totalExpense: String,
        val difference: String,
    )

    /** Writes the report and returns the file, or null when it could not be written. */
    fun write(context: Context, report: Report): File? {
        val document = PdfDocument()
        val writer = Writer(document)
        return try {
            writer.newPage()
            writer.text("Laporan keuangan", 17f, true)
            writer.next(22)
            writer.text("${report.from} - ${report.to} | ${report.walletLabel}", 9f, false)
            writer.next(28)

            writer.table("Pemasukan", report.rows.filter { it.type == "Pemasukan" })
            writer.table("Pengeluaran", report.rows.filter { it.type != "Pemasukan" })
            writer.ensureRoom(75)
            writer.text("Total pemasukan: ${report.totalIncome}", 10f, true)
            writer.next(18)
            writer.text("Total pengeluaran: ${report.totalExpense}", 10f, true)
            writer.next(18)
            writer.text("Selisih: ${report.difference}", 10f, true)

            val directory = File(context.cacheDir, "shared").apply { mkdirs() }
            val output = File(directory, "laporan-keuangan-${System.currentTimeMillis()}.pdf")
            writer.finish()
            FileOutputStream(output).use { document.writeTo(it) }
            output
        } catch (error: Exception) {
            null
        } finally {
            document.close()
        }
    }

    /** Writes a backup file into the share folder and returns it. */
    fun writeBackup(context: Context, filename: String, data: String): File? = try {
        val directory = File(context.cacheDir, "shared").apply { mkdirs() }
        val output = File(directory, sanitizeFilename(filename))
        FileOutputStream(output).use { it.write(data.toByteArray(Charsets.UTF_8)) }
        output
    } catch (error: Exception) {
        null
    }

    fun share(context: Context, file: File, mime: String, subject: String, chooser: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            clipData = ClipData.newUri(context.contentResolver, subject, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooserIntent = Intent.createChooser(intent, chooser)
        if (context !is android.app.Activity) chooserIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooserIntent)
    }

    private fun sanitizeFilename(value: String): String {
        val cleaned = value.replace(Regex("[^A-Za-z0-9._-]"), "")
        if (cleaned.isEmpty() || cleaned == "." || cleaned == "..") return "dompet-jatah-backup.json"
        return if (cleaned.endsWith(".json")) cleaned else "$cleaned.json"
    }

    /** One open page at a time; [finish] closes whichever page is current. */
    private class Writer(private val document: PdfDocument) {
        private var page: PdfDocument.Page? = null
        private var canvas: Canvas? = null
        private var pageNumber = 0
        var y = 42
            private set

        fun newPage() {
            page?.let { document.finishPage(it) }
            pageNumber += 1
            val created = document.startPage(
                PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create(),
            )
            page = created
            canvas = created.canvas
            y = 42
        }

        fun next(amount: Int) {
            y += amount
        }

        fun ensureRoom(height: Int) {
            if (y + height > BOTTOM) newPage()
        }

        fun finish() {
            page?.let { document.finishPage(it) }
            page = null
            canvas = null
        }

        fun text(value: String, size: Float, bold: Boolean, x: Int = LEFT) {
            canvas?.drawText(value, x.toFloat(), y.toFloat(), paint(size, bold))
        }

        fun table(title: String, rows: List<Row>) {
            ensureRoom(55)
            text(title, 12f, true)
            next(18)
            header()
            for (row in rows) {
                val values = listOf(row.date, row.category, row.wallet, row.note, row.amount)
                val columns = values.mapIndexed { index, value -> wrap(value, COLUMN_WIDTH[index]) }
                val lineCount = maxOf(1, columns.maxOfOrNull { it.size } ?: 1)
                val rowHeight = maxOf(18, lineCount * 11 + 6)
                if (y + rowHeight > BOTTOM) {
                    newPage()
                    header()
                }
                for (line in 0 until lineCount) {
                    for (column in columns.indices) {
                        if (line < columns[column].size) {
                            canvas?.drawText(
                                columns[column][line],
                                COLUMN_X[column].toFloat(),
                                (y + line * 11).toFloat(),
                                paint(8f, false),
                            )
                        }
                    }
                }
                y += rowHeight
            }
            y += 12
        }

        private fun header() {
            ensureRoom(25)
            val headers = arrayOf("Tanggal & jam", "Kategori", "Dompet", "Keterangan", "Nominal")
            val headerPaint = paint(8f, true)
            for (index in headers.indices) {
                canvas?.drawText(headers[index], COLUMN_X[index].toFloat(), y.toFloat(), headerPaint)
            }
            y += 17
            canvas?.drawLine(
                LEFT.toFloat(), (y - 12).toFloat(),
                (PAGE_WIDTH - LEFT).toFloat(), (y - 12).toFloat(), paint(0.7f, false),
            )
        }
    }

    private fun paint(size: Float, bold: Boolean): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF202B25.toInt()
        textSize = size
        typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
    }

    private fun wrap(value: String, width: Int): List<String> {
        val text = value.replace('\n', ' ').trim()
        if (text.isEmpty()) return emptyList()
        val painter = paint(8f, false)
        val lines = ArrayList<String>()
        val line = StringBuilder()
        for (word in text.split(Regex("\\s+"))) {
            val candidate = if (line.isEmpty()) word else "$line $word"
            if (painter.measureText(candidate) <= width || line.isEmpty()) {
                line.setLength(0)
                line.append(candidate)
            } else {
                lines.add(line.toString())
                line.setLength(0)
                line.append(word)
            }
        }
        if (line.isNotEmpty()) lines.add(line.toString())
        return lines
    }
}
