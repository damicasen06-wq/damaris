package com.example.util

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.model.AccountType
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Currency
import java.util.Date
import java.util.Locale

object Formatters {
    fun currency(amount: Double, currencyCode: String = "USD"): String {
        val locale = when (currencyCode.uppercase()) {
            "MXN" -> Locale.forLanguageTag("es-MX")
            "COP" -> Locale.forLanguageTag("es-CO")
            "ARS" -> Locale.forLanguageTag("es-AR")
            "PEN" -> Locale.forLanguageTag("es-PE")
            "EUR" -> Locale.forLanguageTag("es-ES")
            else -> Locale.US
        }
        return try {
            val nf = NumberFormat.getCurrencyInstance(locale)
            nf.currency = Currency.getInstance(currencyCode.uppercase())
            nf.format(amount)
        } catch (_: Exception) {
            String.format(Locale.US, "$currencyCode %.2f", amount)
        }
    }

    fun monthDisplayName(monthKey: String): String {
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: 2026
        val month = (parts.getOrNull(1)?.toIntOrNull() ?: 12) - 1
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val sdf = SimpleDateFormat("MMMM yyyy", Locale.forLanguageTag("es-ES"))
        return sdf.format(cal.time).replaceFirstChar { it.uppercase() }
    }

    fun shortDate(millis: Long): String {
        val sdf = SimpleDateFormat("dd MMM", Locale.forLanguageTag("es-ES"))
        return sdf.format(Date(millis))
    }

    fun fullDate(millis: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.forLanguageTag("es-ES"))
        return sdf.format(Date(millis))
    }

    fun parseColor(hex: String, fallback: Color = Color(0xFF10B981)): Color {
        return try {
            Color(android.graphics.Color.parseColor(hex))
        } catch (_: Exception) {
            fallback
        }
    }

    fun categoryIcon(iconKey: String): ImageVector = when (iconKey) {
        "food" -> Icons.Rounded.Restaurant
        "transport" -> Icons.Rounded.DirectionsCar
        "entertainment" -> Icons.Rounded.Movie
        "health" -> Icons.Rounded.LocalHospital
        "home" -> Icons.Rounded.Home
        "utilities" -> Icons.Rounded.Bolt
        "shopping" -> Icons.Rounded.ShoppingBag
        "education" -> Icons.Rounded.School
        "travel" -> Icons.Rounded.Flight
        "savings" -> Icons.Rounded.Savings
        "income" -> Icons.AutoMirrored.Rounded.TrendingUp
        else -> Icons.Rounded.Category
    }

    fun accountIcon(type: AccountType): ImageVector = when (type) {
        AccountType.CHECKING -> Icons.Rounded.AccountBalance
        AccountType.SAVINGS -> Icons.Rounded.Savings
        AccountType.CREDIT -> Icons.Rounded.CreditCard
        AccountType.CASH -> Icons.Rounded.AccountBalanceWallet
    }
}
