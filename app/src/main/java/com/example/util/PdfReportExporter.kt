package com.example.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.model.TransactionType
import com.example.viewmodel.DashboardSummary
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.Locale

object PdfReportExporter {

    private const val PAGE_WIDTH = 595 // A4 width in PostScript points (72 dpi)
    private const val PAGE_HEIGHT = 842 // A4 height
    private const val MARGIN = 40f

    fun exportToCacheFile(context: Context, summary: DashboardSummary): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "reporte_${summary.selectedMonthKey}.pdf")
        FileOutputStream(file).use { out ->
            writePdf(summary, out)
        }
        return file
    }

    fun writePdf(summary: DashboardSummary, outputStream: OutputStream) {
        val document = PdfDocument()
        val currency = summary.profile?.currencyCode ?: "USD"
        val userName = summary.profile?.displayName ?: "Usuario"
        val monthLabel = Formatters.monthDisplayName(summary.selectedMonthKey)
        val monthTxs = summary.transactions.filter { it.monthKey == summary.selectedMonthKey }

        val titlePaint = Paint().apply {
            color = Color.parseColor("#0B3B2E")
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subtitlePaint = Paint().apply {
            color = Color.parseColor("#475569")
            textSize = 10.5f
            isAntiAlias = true
        }
        val sectionPaint = Paint().apply {
            color = Color.parseColor("#0F172A")
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#1E293B")
            textSize = 10f
            isAntiAlias = true
        }
        val mutedPaint = Paint().apply {
            color = Color.parseColor("#64748B")
            textSize = 9.5f
            isAntiAlias = true
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }
        val cardFillPaint = Paint().apply {
            color = Color.parseColor("#F1F5F9")
            style = Paint.Style.FILL
        }

        var pageNum = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
        var canvas: Canvas = page.canvas
        var y = MARGIN + 10f

        fun startNewPage() {
            document.finishPage(page)
            pageNum++
            page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
            canvas = page.canvas
            y = MARGIN + 10f
            canvas.drawText("Cuentas Claras • $monthLabel (Pág. $pageNum)", MARGIN, y, mutedPaint)
            y += 20f
        }

        // Header
        canvas.drawText("Cuentas Claras — Reporte Mensual", MARGIN, y, titlePaint)
        y += 18f
        canvas.drawText(
            "Período: $monthLabel  •  Titular: $userName  •  Generado: ${Formatters.fullDate(System.currentTimeMillis())}",
            MARGIN,
            y,
            subtitlePaint
        )
        y += 14f
        canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
        y += 18f

        // KPI Summary Strip
        val boxW = (PAGE_WIDTH - MARGIN * 2 - 24f) / 3f
        val kpis = listOf(
            Triple("Ingresos del mes", Formatters.currency(summary.monthIncome, currency), Color.parseColor("#059669")),
            Triple("Egresos del mes", Formatters.currency(summary.monthExpense, currency), Color.parseColor("#E11D48")),
            Triple("Balance Neto", Formatters.currency(summary.monthNet, currency), Color.parseColor("#0F172A"))
        )
        kpis.forEachIndexed { idx, (label, value, valueColor) ->
            val left = MARGIN + idx * (boxW + 12f)
            canvas.drawRoundRect(RectF(left, y, left + boxW, y + 54f), 8f, 8f, cardFillPaint)
            canvas.drawText(label, left + 10f, y + 18f, mutedPaint)
            val valPaint = Paint(sectionPaint).apply {
                color = valueColor
                textSize = 13f
            }
            canvas.drawText(value, left + 10f, y + 39f, valPaint)
        }
        y += 72f

        // Category Breakdown
        canvas.drawText("Desglose por Categoría y Presupuestos", MARGIN, y, sectionPaint)
        y += 16f
        val activeCategories = summary.categoryBreakdowns.filter { it.spent > 0.0 || it.category.monthlyBudget > 0.0 }
        if (activeCategories.isEmpty()) {
            canvas.drawText("Sin gastos registrados en este período.", MARGIN, y, mutedPaint)
            y += 20f
        } else {
            activeCategories.forEach { item ->
                if (y > PAGE_HEIGHT - 80f) startNewPage()
                val pctText = String.format(Locale.US, "%.1f%%", item.percentageOfTotal * 100f)
                val budgetText = if (item.category.monthlyBudget > 0.0) {
                    " / Límite: ${Formatters.currency(item.category.monthlyBudget, currency)}"
                } else ""
                canvas.drawText(item.category.name, MARGIN, y, bodyPaint)
                canvas.drawText(
                    "${Formatters.currency(item.spent, currency)} ($pctText)$budgetText",
                    MARGIN + 170f,
                    y,
                    bodyPaint
                )
                y += 16f
            }
        }

        y += 12f
        canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
        y += 20f

        // Accounts Summary
        if (y > PAGE_HEIGHT - 100f) startNewPage()
        canvas.drawText("Saldo de Cuentas Vinculadas", MARGIN, y, sectionPaint)
        y += 16f
        summary.accounts.forEach { acc ->
            if (y > PAGE_HEIGHT - 60f) startNewPage()
            canvas.drawText("${acc.name} (${acc.parsedType.labelEs})", MARGIN, y, bodyPaint)
            canvas.drawText(Formatters.currency(acc.balance, currency), PAGE_WIDTH - MARGIN - 110f, y, bodyPaint)
            y += 16f
        }
        canvas.drawText("Patrimonio Total:", MARGIN, y + 4f, sectionPaint.apply { textSize = 11f })
        canvas.drawText(
            Formatters.currency(summary.totalNetBalance, currency),
            PAGE_WIDTH - MARGIN - 110f,
            y + 4f,
            sectionPaint.apply { textSize = 11f }
        )
        y += 26f

        // Detailed Transactions Table
        if (y > PAGE_HEIGHT - 90f) startNewPage()
        canvas.drawText("Detalle de Movimientos (${monthTxs.size})", MARGIN, y, sectionPaint.apply { textSize = 13f })
        y += 16f

        canvas.drawText("Fecha", MARGIN, y, mutedPaint)
        canvas.drawText("Concepto", MARGIN + 55f, y, mutedPaint)
        canvas.drawText("Categoría", MARGIN + 245f, y, mutedPaint)
        canvas.drawText("Cuenta", MARGIN + 345f, y, mutedPaint)
        canvas.drawText("Monto", PAGE_WIDTH - MARGIN - 65f, y, mutedPaint)
        y += 6f
        canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
        y += 14f

        monthTxs.forEach { tx ->
            if (y > PAGE_HEIGHT - 50f) startNewPage()
            val prefix = when (tx.parsedType) {
                TransactionType.INCOME -> "+"
                TransactionType.EXPENSE -> "-"
                TransactionType.TRANSFER -> "⇄"
            }
            val amountColor = when (tx.parsedType) {
                TransactionType.INCOME -> Color.parseColor("#059669")
                TransactionType.EXPENSE -> Color.parseColor("#E11D48")
                TransactionType.TRANSFER -> Color.parseColor("#0284C7")
            }
            val conceptText = if (tx.counterparty.isNotBlank()) {
                "${tx.title} (${tx.counterparty})"
            } else {
                tx.title
            }.take(30)
            canvas.drawText(Formatters.shortDate(tx.occurredAtMillis), MARGIN, y, bodyPaint)
            canvas.drawText(conceptText, MARGIN + 55f, y, bodyPaint)
            canvas.drawText(tx.categoryName.take(15), MARGIN + 245f, y, bodyPaint)
            canvas.drawText(tx.accountName.take(14), MARGIN + 345f, y, bodyPaint)
            val amtPaint = Paint(bodyPaint).apply { color = amountColor }
            canvas.drawText(
                "$prefix${Formatters.currency(tx.amount, currency)}",
                PAGE_WIDTH - MARGIN - 75f,
                y,
                amtPaint
            )
            y += 16f
        }

        document.finishPage(page)
        document.writeTo(outputStream)
        document.close()
    }
}
