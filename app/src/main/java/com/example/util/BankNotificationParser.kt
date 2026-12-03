package com.example.util

import com.example.model.TransactionType
import java.util.Locale
import kotlin.math.abs

data class ParsedBankNotification(
    val id: String,
    val bankLabel: String,
    val title: String,
    val counterparty: String,
    val amount: Double,
    val type: TransactionType,
    val occurredAtMillis: Long,
    val rawText: String
)

object BankNotificationParser {

    private val knownBankPackages = mapOf(
        "com.bbva" to "BBVA",
        "mx.com.bbva" to "BBVA",
        "com.santander" to "Santander",
        "mx.bancosantander" to "Santander",
        "com.banorte" to "Banorte",
        "com.citibanamex" to "Citibanamex",
        "com.nu.production" to "Nu",
        "com.nu" to "Nu",
        "com.mercadopago" to "Mercado Pago",
        "com.nequi" to "Nequi",
        "co.com.bancolombia" to "Bancolombia",
        "com.davivienda" to "Davivienda",
        "com.bcp" to "Yape / BCP",
        "pe.com.interbank" to "Interbank",
        "ar.com.galicia" to "Banco Galicia",
        "com.brubank" to "Brubank",
        "ar.com.uala" to "Ualá",
        "com.paypal" to "PayPal",
        "com.transferwise" to "Wise",
        "com.revolut" to "Revolut",
        "com.chase" to "Chase",
        "com.infonow.bofa" to "Bank of America",
        "com.wf.wellsfargomobile" to "Wells Fargo",
        "com.scotiabank" to "Scotiabank",
        "com.hsbc" to "HSBC"
    )

    private val incomeKeywords = listOf(
        "recibiste", "te transfirieron", "transferencia recibida", "depósito recibido",
        "deposito recibido", "depósito", "deposito", "abono recibido", "abono a tu cuenta",
        "te envió", "te envio", "te pagó", "te pago", "te depositó", "te deposito",
        "spei recibido", "bizum recibido", "acreditado", "ingreso recibido",
        "received", "deposited", "sent you", "direct deposit", "credit alert"
    )

    private val expenseKeywords = listOf(
        "compra", "pagaste", "pago realizado", "cargo", "retiro", "transferiste",
        "enviaste", "débito", "debito", "consumo", "compra aprobada", "spent", "charged"
    )

    private val amountRegex = Regex(
        """(?:[$€£]|USD|MXN|COP|EUR|ARS|PEN|S/\.?)\s*([0-9]{1,3}(?:[.,][0-9]{3})*(?:[.,][0-9]{1,2})?|[0-9]+(?:[.,][0-9]{1,2})?)|([0-9]{1,3}(?:[.,][0-9]{3})*(?:[.,][0-9]{1,2})?)\s*(?:USD|MXN|COP|EUR|ARS|PEN|pesos|dólares|dolares|soles|euros)"""
        , RegexOption.IGNORE_CASE
    )

    private val subjectVerbSenderRegex = Regex(
        """^([A-ZÁÉÍÓÚÑ][A-Za-zÁÉÍÓÚÑáéíóúñ0-9 ._-]{1,45}?)\s+te\s+(?:envi[oó]|transfiri[oó]|deposit[oó]|pag[oó])""",
        RegexOption.IGNORE_CASE
    )

    private val prepSenderRegex = Regex(
        """(?:recibiste[^.]*?\bde|transferencia(?:\s+recibida)?\s+de|dep[oó]sito(?:\s+recibido)?\s+de|abono\s+de|por parte de|enviad[oa]\s+por|remitente\s*:?|ordenante\s*:?|pagador\s*:?|from)\s+([A-ZÁÉÍÓÚÑa-záéíóúñ0-9 ._-]{2,50}?)(?=\s+(?:por|con|el|la|en|a\s+tu|hacia|desde|monto|valor|[$€£]|USD|MXN|COP|EUR|ARS|PEN|S/)|[.,;!\n]|$)""",
        RegexOption.IGNORE_CASE
    )

    private val merchantRegex = Regex(
        """(?:compra(?:\s+aprobada)?\s+en|pagaste(?:\s+a|\s+en)?|cargo\s+en|consumo\s+en|spent\s+at|purchase\s+at)\s+([A-ZÁÉÍÓÚÑa-záéíóúñ0-9 ._-]{2,45}?)(?=\s+(?:por|con|el|[$€£]|USD|MXN|COP|EUR)|[.,;!\n]|$)""",
        RegexOption.IGNORE_CASE
    )

    fun parse(
        packageName: String,
        title: String,
        text: String,
        timestampMillis: Long
    ): ParsedBankNotification? {
        val combined = "$title. $text".trim()
        if (combined.length < 6) return null

        val lower = combined.lowercase(Locale.getDefault())
        val isKnownBank = knownBankPackages.keys.any { packageName.startsWith(it, ignoreCase = true) }
        val hasIncomeWord = incomeKeywords.any { lower.contains(it) }
        val hasExpenseWord = expenseKeywords.any { lower.contains(it) }

        if (!isKnownBank && !hasIncomeWord && !hasExpenseWord) {
            return null
        }

        val amountMatch = amountRegex.find(combined) ?: return null
        val rawNumber = amountMatch.groupValues.drop(1).firstOrNull { it.isNotBlank() } ?: return null
        val amount = parseLocalizedAmount(rawNumber) ?: return null
        if (amount <= 0.0) return null

        val type = when {
            hasIncomeWord && !hasExpenseWord -> TransactionType.INCOME
            hasExpenseWord && !hasIncomeWord -> TransactionType.EXPENSE
            hasIncomeWord -> TransactionType.INCOME
            else -> return null
        }

        val bankLabel = resolveBankLabel(packageName, title)
        val counterparty = extractCounterparty(combined, text, type)

        val cleanTitle = when {
            type == TransactionType.INCOME && counterparty.isNotBlank() -> "Depósito de $counterparty"
            type == TransactionType.INCOME -> "Transferencia recibida ($bankLabel)"
            counterparty.isNotBlank() -> counterparty
            else -> title.ifBlank { "Movimiento $bankLabel" }
        }.take(100)

        val dedupId = "${packageName}_${type.name}_${amount}_${counterparty.lowercase(Locale.US)}_${timestampMillis / 60000L}"

        return ParsedBankNotification(
            id = dedupId,
            bankLabel = bankLabel,
            title = cleanTitle,
            counterparty = counterparty.take(80),
            amount = abs(amount),
            type = type,
            occurredAtMillis = timestampMillis,
            rawText = combined.take(220)
        )
    }

    private fun resolveBankLabel(packageName: String, title: String): String {
        knownBankPackages.entries.firstOrNull { packageName.startsWith(it.key, ignoreCase = true) }?.let {
            return it.value
        }
        return title.trim().take(24).ifBlank { "Banco" }
    }

    private fun extractCounterparty(combined: String, bodyText: String, type: TransactionType): String {
        if (type == TransactionType.INCOME) {
            subjectVerbSenderRegex.find(bodyText.trim())?.groupValues?.getOrNull(1)?.trim()?.let { candidate ->
                val cleaned = cleanCounterparty(candidate)
                if (cleaned.isNotBlank()) return cleaned
            }
            prepSenderRegex.find(combined)?.groupValues?.getOrNull(1)?.trim()?.let { candidate ->
                val cleaned = cleanCounterparty(candidate)
                if (cleaned.isNotBlank()) return cleaned
            }
        } else {
            merchantRegex.find(combined)?.groupValues?.getOrNull(1)?.trim()?.let { candidate ->
                val cleaned = cleanCounterparty(candidate)
                if (cleaned.isNotBlank()) return cleaned
            }
        }
        return ""
    }

    private fun cleanCounterparty(raw: String): String {
        val cleaned = raw
            .replace(Regex("""^(un|una|el|la|tu|su)\s+""", RegexOption.IGNORE_CASE), "")
            .trim(' ', '.', ',', ':', '-', '"', '\'')
        val lower = cleaned.lowercase(Locale.getDefault())
        if (lower in listOf("tu cuenta", "cuenta", "banco", "transferencia", "dinero")) return ""
        return cleaned.take(80)
    }

    private fun parseLocalizedAmount(raw: String): Double? {
        val s = raw.trim()
        if (s.isEmpty()) return null
        val normalized = when {
            s.contains(",") && s.contains(".") -> {
                if (s.lastIndexOf(',') > s.lastIndexOf('.')) {
                    s.replace(".", "").replace(",", ".")
                } else {
                    s.replace(",", "")
                }
            }
            s.contains(",") && s.substringAfterLast(",").length <= 2 -> s.replace(",", ".")
            s.contains(",") -> s.replace(",", "")
            s.count { it == '.' } > 1 -> s.replace(".", "")
            s.contains(".") && s.substringAfterLast(".").length == 3 -> s.replace(".", "")
            else -> s
        }
        return normalized.toDoubleOrNull()
    }
}
