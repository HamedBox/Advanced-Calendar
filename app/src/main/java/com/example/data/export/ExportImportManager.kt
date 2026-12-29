package com.example.data.export

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.core.calendar.CalendarSystem
import com.example.core.calendar.SolarHijriCalendar
import com.example.core.format.PersianFormatter
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.repository.AccountingRepository
import com.example.domain.model.TransactionType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class ImportPreviewRow(
    val title: String,
    val amountMinor: Long,
    val type: TransactionType,
    val occurredAt: Long,
    val isDuplicate: Boolean,
    val error: String? = null
)

class ExportImportManager(
    private val context: Context,
    private val accountingRepo: AccountingRepository
) {

    fun getExportsDir(): File {
        return File(context.filesDir, "exports").apply { if (!exists()) mkdirs() }
    }

    private fun loadPersianTypeface(): Typeface {
        return runCatching {
            ResourcesCompat.getFont(context, R.font.vazirmatn) ?: Typeface.DEFAULT
        }.getOrDefault(Typeface.DEFAULT)
    }

    suspend fun exportFinancialReportPdf(
        titleFa: String,
        businessName: String,
        dateRangeLabel: String,
        transactions: List<TransactionEntity>,
        accounts: Map<String, AccountEntity>,
        categories: Map<String, CategoryEntity>,
        calendarSystem: CalendarSystem,
        usePersianDigits: Boolean
    ): File = withContext(Dispatchers.IO) {
        val file = File(getExportsDir(), "hamed_note_report_${System.currentTimeMillis()}.pdf")
        val pdf = PdfDocument()
        val typeface = loadPersianTypeface()

        val pageWidth = 595 // A4
        val pageHeight = 842
        val margin = 36f

        val headerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = Typeface.create(typeface, Typeface.BOLD)
            textSize = 15f
            color = Color.parseColor("#0B4E61")
        }
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = 10f
            color = Color.parseColor("#455A64")
        }
        val rowPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = 9.5f
            color = Color.parseColor("#1A2C32")
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CFD8DC")
            strokeWidth = 1f
        }
        val bgHeaderPaint = Paint().apply {
            color = Color.parseColor("#E8F2F5")
        }

        val totalIncome = transactions.filter {
            !it.isReversed && TransactionType.valueOf(it.type).isOperatingIncome
        }.sumOf { it.amountMinor }
        val totalExpense = transactions.filter {
            !it.isReversed && TransactionType.valueOf(it.type).isOperatingExpense
        }.sumOf { it.amountMinor }

        var pageNumber = 1
        var index = 0
        val rowsPerPage = 24

        do {
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
            val page = pdf.startPage(pageInfo)
            val canvas = page.canvas

            // Title block (RTL aligned)
            drawRtlText(canvas, "$titleFa — $businessName", headerPaint, margin, 32f, (pageWidth - 2 * margin).toInt())
            drawRtlText(canvas, "بازه زمانی: $dateRangeLabel", subPaint, margin, 56f, (pageWidth - 2 * margin).toInt())

            val summaryText = "جمع درآمد: ${PersianFormatter.formatMoney(totalIncome, usePersianDigits = usePersianDigits)}   |   جمع هزینه: ${PersianFormatter.formatMoney(totalExpense, usePersianDigits = usePersianDigits)}"
            drawRtlText(canvas, summaryText, subPaint, margin, 74f, (pageWidth - 2 * margin).toInt())

            var y = 100f
            canvas.drawRect(margin, y, pageWidth - margin, y + 24f, bgHeaderPaint)
            drawRtlText(canvas, "تاریخ        نوع        حساب / دسته‌بندی        عنوان        مبلغ", rowPaint, margin + 4f, y + 6f, (pageWidth - 2 * margin - 8f).toInt())
            y += 28f

            val slice = transactions.drop(index).take(rowsPerPage)
            for (tx in slice) {
                val dateStr = SolarHijriCalendar.formatShortDate(tx.occurredAt, calendarSystem, usePersianDigits)
                val typeLabel = TransactionType.valueOf(tx.type).labelFa
                val accName = accounts[tx.accountId]?.name ?: "-"
                val catName = categories[tx.categoryId]?.name ?: "-"
                val amountStr = PersianFormatter.formatMoney(tx.amountMinor, tx.currency, usePersianDigits)
                val lineText = "$dateStr  |  $typeLabel  |  $accName ($catName)  |  ${tx.title}  |  $amountStr"
                drawRtlText(canvas, lineText, rowPaint, margin + 4f, y, (pageWidth - 2 * margin - 8f).toInt())
                y += 24f
                canvas.drawLine(margin, y - 4f, pageWidth - margin, y - 4f, linePaint)
            }
            index += slice.size

            // Page footer
            val footer = "صفحه ${if (usePersianDigits) PersianFormatter.toPersianDigits(pageNumber.toString()) else pageNumber} — تهیه شده با حامد نوت (آفلاین)"
            drawRtlText(canvas, footer, subPaint, margin, pageHeight - 30f, (pageWidth - 2 * margin).toInt())

            pdf.finishPage(page)
            pageNumber++
        } while (index < transactions.size)

        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        file
    }

    private fun drawRtlText(
        canvas: android.graphics.Canvas,
        text: String,
        paint: TextPaint,
        x: Float,
        y: Float,
        width: Int
    ) {
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(50))
            .setAlignment(Layout.Alignment.ALIGN_OPPOSITE)
            .setIncludePad(false)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }

    suspend fun exportTransactionsCsv(
        transactions: List<TransactionEntity>,
        accounts: Map<String, AccountEntity>,
        categories: Map<String, CategoryEntity>,
        calendarSystem: CalendarSystem
    ): File = withContext(Dispatchers.IO) {
        val file = File(getExportsDir(), "hamed_note_transactions_${System.currentTimeMillis()}.csv")
        val sb = StringBuilder()
        sb.append('\uFEFF') // UTF-8 BOM for Persian Excel compatibility
        sb.appendLine("شناسه,تاریخ,عنوان,نوع,مبلغ,واحد,حساب,دسته‌بندی,روش پرداخت,توضیحات")
        for (tx in transactions) {
            val dateStr = SolarHijriCalendar.formatShortDate(tx.occurredAt, calendarSystem, false)
            val amountStr = PersianFormatter.minorToEditableString(tx.amountMinor)
            val typeStr = TransactionType.valueOf(tx.type).labelFa
            val accName = accounts[tx.accountId]?.name ?: ""
            val catName = categories[tx.categoryId]?.name ?: ""
            sb.appendLine(
                listOf(
                    tx.id,
                    dateStr,
                    escapeCsv(tx.title),
                    escapeCsv(typeStr),
                    amountStr,
                    tx.currency,
                    escapeCsv(accName),
                    escapeCsv(catName),
                    tx.paymentMethod,
                    escapeCsv(tx.description)
                ).joinToString(",")
            )
        }
        file.writeText(sb.toString(), Charsets.UTF_8)
        file
    }

    suspend fun exportTransactionsJson(
        transactions: List<TransactionEntity>,
        accounts: Map<String, AccountEntity>,
        categories: Map<String, CategoryEntity>
    ): File = withContext(Dispatchers.IO) {
        val file = File(getExportsDir(), "hamed_note_transactions_${System.currentTimeMillis()}.json")
        val arr = JSONArray()
        for (tx in transactions) {
            arr.put(JSONObject().apply {
                put("id", tx.id)
                put("title", tx.title)
                put("type", tx.type)
                put("amountMinor", tx.amountMinor)
                put("currency", tx.currency)
                put("account", accounts[tx.accountId]?.name ?: "")
                put("category", categories[tx.categoryId]?.name ?: "")
                put("occurredAt", tx.occurredAt)
                put("description", tx.description)
            })
        }
        file.writeText(arr.toString(2), Charsets.UTF_8)
        file
    }

    /**
     * Generates a genuine OOXML Excel .xlsx workbook with RTL sheetView enabled.
     */
    suspend fun exportTransactionsXlsx(
        transactions: List<TransactionEntity>,
        accounts: Map<String, AccountEntity>,
        categories: Map<String, CategoryEntity>,
        calendarSystem: CalendarSystem
    ): File = withContext(Dispatchers.IO) {
        val file = File(getExportsDir(), "hamed_note_report_${System.currentTimeMillis()}.xlsx")
        val rows = mutableListOf<List<String>>()
        rows.add(listOf("تاریخ", "عنوان", "نوع تراکنش", "مبلغ", "واحد پول", "حساب", "دسته‌بندی", "توضیحات"))
        for (tx in transactions) {
            rows.add(
                listOf(
                    SolarHijriCalendar.formatShortDate(tx.occurredAt, calendarSystem, false),
                    tx.title,
                    TransactionType.valueOf(tx.type).labelFa,
                    PersianFormatter.minorToEditableString(tx.amountMinor),
                    tx.currency,
                    accounts[tx.accountId]?.name ?: "",
                    categories[tx.categoryId]?.name ?: "",
                    tx.description
                )
            )
        }

        ZipOutputStream(FileOutputStream(file)).use { zos ->
            fun addXml(path: String, xml: String) {
                zos.putNextEntry(ZipEntry(path))
                zos.write(xml.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }

            addXml(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                  <Default Extension="xml" ContentType="application/xml"/>
                  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
                  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
                </Types>""".trimIndent()
            )
            addXml(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
                </Relationships>""".trimIndent()
            )
            addXml(
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                  <sheets>
                    <sheet name="گزارش مالی" sheetId="1" r:id="rId1"/>
                  </sheets>
                </workbook>""".trimIndent()
            )
            addXml(
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
                </Relationships>""".trimIndent()
            )

            val sheetBody = StringBuilder()
            sheetBody.append(
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                  <sheetViews><sheetView rightToLeft="1" tabSelected="1" workbookViewId="0"/></sheetViews>
                  <sheetData>""".trimIndent()
            )
            rows.forEachIndexed { rIdx, cols ->
                sheetBody.append("<row r=\"${rIdx + 1}\">")
                cols.forEachIndexed { cIdx, value ->
                    val colLetter = ('A' + cIdx)
                    val cellRef = "$colLetter${rIdx + 1}"
                    val numeric = rIdx > 0 && cIdx == 3 && value.toBigDecimalOrNull() != null
                    if (numeric) {
                        sheetBody.append("<c r=\"$cellRef\"><v>${escapeXml(value)}</v></c>")
                    } else {
                        sheetBody.append("<c r=\"$cellRef\" t=\"inlineStr\"><is><t>${escapeXml(value)}</t></is></c>")
                    }
                }
                sheetBody.append("</row>")
            }
            sheetBody.append("</sheetData></worksheet>")
            addXml("xl/worksheets/sheet1.xml", sheetBody.toString())
        }
        file
    }

    fun parseCsvForImport(
        csvText: String,
        existingTransactions: List<TransactionEntity>
    ): List<ImportPreviewRow> {
        val lines = csvText.replace("\uFEFF", "").lines().filter { it.isNotBlank() }
        if (lines.size <= 1) return emptyList()
        val existingKeys = existingTransactions.map { "${it.title.trim()}|${it.amountMinor}" }.toSet()
        return lines.drop(1).mapNotNull { line ->
            val parts = line.split(",")
            if (parts.size < 5) return@mapNotNull null
            val title = parts[2].trim().trim('"')
            val typeStr = parts[3].trim().trim('"')
            val amountMinor = PersianFormatter.parseAmountToMinor(parts[4])
            val type = TransactionType.entries.firstOrNull { it.labelFa == typeStr || it.name == typeStr }
                ?: TransactionType.EXPENSE
            if (amountMinor == null || amountMinor <= 0L) {
                ImportPreviewRow(title, 0L, type, System.currentTimeMillis(), false, "مبلغ نامعتبر")
            } else {
                val dup = existingKeys.contains("$title|$amountMinor")
                ImportPreviewRow(title, amountMinor, type, System.currentTimeMillis(), dup, null)
            }
        }
    }

    suspend fun commitImportRows(
        rows: List<ImportPreviewRow>,
        spaceId: String,
        accountId: String,
        skipDuplicates: Boolean
    ): Int {
        val valid = rows.filter { it.error == null && (!skipDuplicates || !it.isDuplicate) }
        var imported = 0
        for (r in valid) {
            accountingRepo.recordStandardTransaction(
                spaceId = spaceId,
                accountId = accountId,
                title = r.title.ifBlank { "تراکنش واردشده" },
                type = r.type,
                amountMinor = r.amountMinor,
                occurredAt = r.occurredAt
            )
            imported++
        }
        return imported
    }

    private fun escapeCsv(s: String): String {
        val clean = s.replace("\"", "\"\"")
        return "\"$clean\""
    }

    private fun escapeXml(s: String): String =
        s.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
}
