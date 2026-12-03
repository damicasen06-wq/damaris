package com.example.util

import com.example.model.TransactionType
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.abs

data class ParsedCsvTransaction(
    val title: String,
    val counterparty: String,
    val amount: Double,
    val type: TransactionType,
    val occurredAtMillis: Long,
    val suggestedCategoryName: String
)

object BankCsvParser {
    private val dateFormats = listOf(
        SimpleDateFormat("yyyy-MM-dd", Locale.US),
        SimpleDateFormat("dd/MM/yyyy", Locale.US),
        SimpleDateFormat("MM/dd/yyyy", Locale.US),
        SimpleDateFormat("dd-MM-yyyy", Locale.US),
        SimpleDateFormat("yyyy/MM/dd", Locale.US)
    )

    private val senderFromDescRegex = Regex(
        """(?:recibido\s+de|transferencia\s+de|dep[oó]sito\s+de|spei\s+de|abono\s+de|ordenante\s*:?|remitente\s*:?|from)\s+([A-ZÁÉÍÓÚÑa-záéíóúñ0-9 ._-]{2,60})""",
        RegexOption.IGNORE_CASE
    )

    fun parse(inputStream: InputStream): List<ParsedCsvTransaction> {
        val lines = BufferedReader(InputStreamReader(inputStream)).use { reader ->
            reader.readLines().map { it.trim() }.filter { it.isNotBlank() }
        }
        if (lines.isEmpty()) return emptyList()

        val delimiter = if (lines.first().count { it == ';' } > lines.first().count { it == ',' }) ';' else ','
        val firstCols = splitCsvLine(lines.first(), delimiter).map { it.lowercase() }

        var dateIdx = firstCols.indexOfFirst { it.contains("fecha") || it.contains("date") }
        var descIdx = firstCols.indexOfFirst {
            it.contains("descrip") || it.contains("concepto") || it.contains("detalle") ||
                it.contains("merchant") || it.contains("title") || it.contains("memo")
        }
        val senderIdx = firstCols.indexOfFirst {
            it.contains("remitente") || it.contains("ordenante") || it.contains("beneficiario") ||
                it.contains("sender") || it.contains("pagador") || it.contains("contraparte") || it.contains("origen")
        }
        var amountIdx = firstCols.indexOfFirst {
            it.contains("monto") || it.contains("importe") || it.contains("amount") || it.contains("valor")
        }
        val debitIdx = firstCols.indexOfFirst { it.contains("cargo") || it.contains("debito") || it.contains("débito") || it.contains("debit") || it.contains("egreso") }
        val creditIdx = firstCols.indexOfFirst { it.contains("abono") || it.contains("credito") || it.contains("crédito") || it.contains("credit") || it.contains("ingreso") }

        val hasHeader = dateIdx >= 0 || descIdx >= 0 || amountIdx >= 0 || debitIdx >= 0 || creditIdx >= 0 || senderIdx >= 0
        if (!hasHeader) {
            dateIdx = 0
            descIdx = 1
            amountIdx = 2
        } else {
            if (dateIdx < 0) dateIdx = 0
            if (descIdx < 0) descIdx = 1
        }

        val startIndex = if (hasHeader) 1 else 0
        val result = mutableListOf<ParsedCsvTransaction>()

        for (i in startIndex until lines.size) {
            val cols = splitCsvLine(lines[i], delimiter)
            if (cols.size < 2) continue

            val rawDate = cols.getOrNull(dateIdx).orEmpty()
            val rawDesc = cols.getOrNull(descIdx).orEmpty().ifBlank { "Movimiento bancario" }
            val explicitSender = if (senderIdx >= 0) cols.getOrNull(senderIdx).orEmpty().trim() else ""

            var signedAmount: Double? = null
            if (amountIdx >= 0) {
                signedAmount = parseNumber(cols.getOrNull(amountIdx).orEmpty())
            } else if (debitIdx >= 0 || creditIdx >= 0) {
                val credit = parseNumber(cols.getOrNull(creditIdx).orEmpty()) ?: 0.0
                val debit = parseNumber(cols.getOrNull(debitIdx).orEmpty()) ?: 0.0
                signedAmount = when {
                    credit > 0.0 -> credit
                    debit != 0.0 -> -abs(debit)
                    else -> null
                }
            }

            if (signedAmount == null || signedAmount == 0.0) continue

            val type = if (signedAmount > 0.0) TransactionType.INCOME else TransactionType.EXPENSE
            val millis = parseDateMillis(rawDate) ?: System.currentTimeMillis()
            val counterparty = explicitSender.ifBlank {
                senderFromDescRegex.find(rawDesc)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            }.take(80)
            val suggested = suggestCategory(rawDesc, type)

            result.add(
                ParsedCsvTransaction(
                    title = rawDesc.take(100),
                    counterparty = counterparty,
                    amount = abs(signedAmount),
                    type = type,
                    occurredAtMillis = millis,
                    suggestedCategoryName = suggested
                )
            )
        }
        return result
    }

    private fun splitCsvLine(line: String, delimiter: Char): List<String> {
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        for (ch in line) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == delimiter && !inQuotes -> {
                    out.add(sb.toString().trim())
                    sb.clear()
                }
                else -> sb.append(ch)
            }
        }
        out.add(sb.toString().trim())
        return out
    }

    private fun parseNumber(raw: String): Double? {
        val cleaned = raw.replace(Regex("[^0-9,.-]"), "")
        if (cleaned.isBlank()) return null
        val normalized = if (cleaned.contains(",") && cleaned.contains(".")) {
            if (cleaned.lastIndexOf(',') > cleaned.lastIndexOf('.')) {
                cleaned.replace(".", "").replace(",", ".")
            } else {
                cleaned.replace(",", "")
            }
        } else if (cleaned.contains(",") && cleaned.substringAfterLast(",").length <= 2) {
            cleaned.replace(",", ".")
        } else {
            cleaned.replace(",", "")
        }
        return normalized.toDoubleOrNull()
    }

    private fun parseDateMillis(raw: String): Long? {
        val clean = raw.trim().take(10)
        for (fmt in dateFormats) {
            try {
                fmt.isLenient = false
                return fmt.parse(clean)?.time
            } catch (_: Exception) {
            }
        }
        return null
    }

    private fun suggestCategory(desc: String, type: TransactionType): String {
        if (type == TransactionType.INCOME) return "Transferencias e Ingresos"
        val lower = desc.lowercase()
        return when {
            lower.containsAny("uber", "didi", "cabify", "metro", "bus", "gasolina", "peaje", "taxi") -> "Transporte"
            lower.containsAny("restaurante", "cafe", "café", "super", "mercado", "rappi", "comida", "almuerzo", "cena", "pan") -> "Comida"
            lower.containsAny("farmacia", "hospital", "clinica", "clínica", "medico", "médico", "salud", "lab") -> "Salud"
            lower.containsAny("netflix", "spotify", "cine", "teatro", "juego", "steam", "hbo", "disney") -> "Entretenimiento"
            lower.containsAny("luz", "agua", "internet", "telefono", "teléfono", "gas", "electric") -> "Servicios"
            lower.containsAny("renta", "alquiler", "hipoteca", "hogar", "mueble") -> "Hogar"
            else -> "Comida"
        }
    }

    private fun String.containsAny(vararg words: String): Boolean = words.any { this.contains(it) }
}
