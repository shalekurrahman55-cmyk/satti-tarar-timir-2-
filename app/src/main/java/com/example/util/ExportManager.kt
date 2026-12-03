package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.model.MonthlyBill
import com.example.model.SalaryRecord
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object ExportManager {

    private fun ensureExportDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun exportTextReportToPdf(
        context: Context,
        fileName: String,
        title: String,
        subtitle: String,
        lines: List<String>
    ): Result<File> = runCatching {
        val dir = ensureExportDir(context)
        val outFile = File(dir, "$fileName.pdf")
        val pdf = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 40f

        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas

        val headerPaint = Paint().apply {
            color = Color.rgb(11, 93, 107)
            textSize = 18f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val subPaint = Paint().apply {
            color = Color.rgb(2, 132, 199)
            textSize = 12f
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.rgb(15, 23, 42)
            textSize = 10.5f
            isAntiAlias = true
        }
        val linePaint = Paint().apply {
            color = Color.rgb(203, 213, 225)
            strokeWidth = 1f
        }

        fun drawHeader(c: android.graphics.Canvas) {
            c.drawText("সাতটি তারার তিমির — Seven Stars Residence", margin, 42f, headerPaint)
            c.drawText(title, margin, 64f, headerPaint)
            c.drawText(subtitle, margin, 82f, subPaint)
            c.drawLine(margin, 92f, pageWidth - margin, 92f, linePaint)
        }

        drawHeader(canvas)
        var y = 114f

        for (rawLine in lines) {
            val wrapped = wrapLine(rawLine, 82)
            for (segment in wrapped) {
                if (y > pageHeight - 50f) {
                    pdf.finishPage(page)
                    pageNum++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                    canvas = page.canvas
                    drawHeader(canvas)
                    y = 114f
                }
                canvas.drawText(segment, margin, y, bodyPaint)
                y += 16f
            }
            y += 2f
        }

        pdf.finishPage(page)
        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()
        outFile
    }

    private fun wrapLine(text: String, maxChars: Int): List<String> {
        if (text.length <= maxChars) return listOf(text)
        val result = mutableListOf<String>()
        var remaining = text
        while (remaining.length > maxChars) {
            val splitAt = remaining.lastIndexOf(' ', maxChars).let { if (it > 10) it else maxChars }
            result.add(remaining.substring(0, splitAt).trim())
            remaining = remaining.substring(splitAt).trim()
        }
        if (remaining.isNotEmpty()) result.add(remaining)
        return result
    }

    fun exportCsv(
        context: Context,
        fileName: String,
        headers: List<String>,
        rows: List<List<String>>
    ): Result<File> = runCatching {
        val dir = ensureExportDir(context)
        val outFile = File(dir, "$fileName.csv")
        val content = buildString {
            appendLine(headers.joinToString(",") { escapeCsv(it) })
            rows.forEach { row ->
                appendLine(row.joinToString(",") { escapeCsv(it) })
            }
        }
        outFile.writeText(content, Charsets.UTF_8)
        outFile
    }

    fun exportJsonBackup(
        context: Context,
        fileName: String,
        jsonContent: String
    ): Result<File> = runCatching {
        val dir = ensureExportDir(context)
        val outFile = File(dir, "$fileName.json")
        outFile.writeText(jsonContent, Charsets.UTF_8)
        outFile
    }

    private fun escapeCsv(value: String): String {
        val clean = value.replace("\"", "\"\"")
        return "\"$clean\""
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    fun printPdfFile(context: Context, pdfFile: File, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, PrintAttributes.Builder().build())
    }

    fun buildBillLines(bill: MonthlyBill): List<String> = listOf(
        "Month: ${bill.monthKey}   |   Floor: ${bill.floorId}   |   Apartment: ${bill.apartmentNo}",
        "Status: ${bill.paymentStatus}   |   Method: ${bill.paymentMethod.ifBlank { "-" }}   |   Date: ${bill.paymentDate.ifBlank { "-" }}",
        "--------------------------------------------------------------------------------",
        "Monthly Rent:             BDT ${bill.rentAmount.toLong()}",
        "Service Charge:           BDT ${bill.serviceCharge.toLong()}",
        "Additional Charges:       BDT ${bill.additionalCharges.toLong()}",
        "Gas (${bill.gasMeterNo}): Prev ${bill.gasPrevReading} -> Curr ${bill.gasCurrReading} (Used ${bill.gasConsumption}) = BDT ${bill.gasBill.toLong()}",
        "Gas Loading: Qty ${bill.gasLoadingQty} | Amount BDT ${bill.gasLoadingAmount.toLong()}",
        "DESCO (${bill.elecMeterNo}): Prev ${bill.elecPrevReading} -> Curr ${bill.elecCurrReading} (Used ${bill.elecConsumption} kWh) = BDT ${bill.elecBill.toLong()}",
        "Garbage Fee:              BDT ${bill.garbageFee.toLong()}",
        "Water Bill:               BDT ${bill.waterBill.toLong()}",
        "Cleaning Fee:             BDT ${bill.cleaningFee.toLong()}",
        "Maintenance Fee:          BDT ${bill.maintenanceFee.toLong()}",
        "Other Charges:            BDT ${bill.otherCharges.toLong()}",
        "--------------------------------------------------------------------------------",
        "TOTAL BILL:               BDT ${bill.totalBill.toLong()}",
        "PAID AMOUNT:              BDT ${bill.paidAmount.toLong()}",
        "OUTSTANDING AMOUNT:       BDT ${bill.outstandingAmount.toLong()}",
        "Notes: ${bill.notes.ifBlank { "-" }}"
    )

    fun buildSalarySlipLines(record: SalaryRecord): List<String> = listOf(
        "Employee: ${record.staffName}   |   Month: ${record.monthKey}",
        "Attendance: Present ${record.presentDays} days  |  Absent ${record.absentDays} days",
        "--------------------------------------------------------------------------------",
        "Base Monthly Salary:      BDT ${record.baseSalary.toLong()}",
        "Bonus Amount:             BDT ${record.bonusAmount.toLong()}",
        "Advance Deducted:         BDT ${record.advanceAmount.toLong()}",
        "--------------------------------------------------------------------------------",
        "NET PAYABLE SALARY:       BDT ${record.netSalary.toLong()}",
        "Payment Status: ${record.paymentStatus}   |   Date: ${record.paymentDate.ifBlank { "-" }}",
        "Notes: ${record.notes.ifBlank { "-" }}"
    )
}
