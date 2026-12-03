package com.example

import com.example.model.TransactionType
import com.example.util.BankNotificationParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class BankNotificationParserTest {

    @Test
    fun parseBbvaTransferDepositExtractsSenderAndAmount() {
        val parsed = BankNotificationParser.parse(
            packageName = "com.bbva.nxt_peru",
            title = "Transferencia recibida",
            text = "Recibiste una transferencia de Juan Pérez por $1,500.00 MXN",
            timestampMillis = 1_700_000_000_000L
        )
        assertNotNull(parsed)
        assertEquals(TransactionType.INCOME, parsed!!.type)
        assertEquals(1500.0, parsed.amount, 0.001)
        assertEquals("Juan Pérez", parsed.counterparty)
        assertEquals("BBVA", parsed.bankLabel)
    }

    @Test
    fun parseNuSubjectVerbDepositExtractsSenderAndAmount() {
        val parsed = BankNotificationParser.parse(
            packageName = "com.nu.production",
            title = "Depósito en tu Cuenta Nu",
            text = "Carlos Mendoza te envió $450.50",
            timestampMillis = 1_700_000_060_000L
        )
        assertNotNull(parsed)
        assertEquals(TransactionType.INCOME, parsed!!.type)
        assertEquals(450.5, parsed.amount, 0.001)
        assertEquals("Carlos Mendoza", parsed.counterparty)
        assertEquals("Nu", parsed.bankLabel)
    }

    @Test
    fun parseMercadoPagoExpenseExtractsMerchantAndAmount() {
        val parsed = BankNotificationParser.parse(
            packageName = "com.mercadopago.wallet",
            title = "Pago aprobado",
            text = "Compra aprobada en Farmacia San Pablo por $320.00",
            timestampMillis = 1_700_000_120_000L
        )
        assertNotNull(parsed)
        assertEquals(TransactionType.EXPENSE, parsed!!.type)
        assertEquals(320.0, parsed.amount, 0.001)
        assertEquals("Farmacia San Pablo", parsed.counterparty)
        assertEquals("Mercado Pago", parsed.bankLabel)
    }

    @Test
    fun ignoresNonFinancialNotification() {
        val parsed = BankNotificationParser.parse(
            packageName = "com.whatsapp",
            title = "Ana",
            text = "Hola, nos vemos a las 5 en el parque",
            timestampMillis = 1_700_000_180_000L
        )
        assertNull(parsed)
    }
}
