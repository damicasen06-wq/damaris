package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class TransactionType {
    EXPENSE,
    INCOME,
    TRANSFER;

    companion object {
        fun fromRaw(raw: String?): TransactionType =
            entries.firstOrNull { it.name == raw } ?: EXPENSE
    }
}

enum class CategoryKind {
    EXPENSE,
    INCOME;

    companion object {
        fun fromRaw(raw: String?): CategoryKind =
            entries.firstOrNull { it.name == raw } ?: EXPENSE
    }
}

enum class AccountType(val labelEs: String) {
    CHECKING("Cuenta Corriente"),
    SAVINGS("Ahorros"),
    CREDIT("Tarjeta de Crédito"),
    CASH("Efectivo");

    companion object {
        fun fromRaw(raw: String?): AccountType =
            entries.firstOrNull { it.name == raw } ?: CHECKING
    }
}

enum class ReminderKind(val labelEs: String) {
    PAYMENT("Pago mensual"),
    SAVINGS("Meta de ahorro");

    companion object {
        fun fromRaw(raw: String?): ReminderKind =
            entries.firstOrNull { it.name == raw } ?: PAYMENT
    }
}

enum class TransactionSource {
    MANUAL,
    BANK_CSV_IMPORT,
    BANK_NOTIFICATION;

    companion object {
        fun fromRaw(raw: String?): TransactionSource =
            entries.firstOrNull { it.name == raw } ?: MANUAL
    }
}

enum class ThemePreference {
    DARK,
    LIGHT,
    SYSTEM
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val currencyCode: String = "USD",
    val monthlySavingsGoal: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BankAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val institution: String = "",
    val accountType: String = AccountType.CHECKING.name,
    val lastFour: String = "",
    val balance: Double = 0.0,
    val colorHex: String = "#10B981",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedType: AccountType get() = AccountType.fromRaw(accountType)
}

@Keep
@IgnoreExtraProperties
data class ExpenseCategory(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val kind: String = CategoryKind.EXPENSE.name,
    val iconKey: String = "other",
    val colorHex: String = "#10B981",
    val monthlyBudget: Double = 0.0,
    val systemDefault: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedKind: CategoryKind get() = CategoryKind.fromRaw(kind)
}

@Keep
@IgnoreExtraProperties
data class TransactionRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val amount: Double = 0.0,
    val type: String = TransactionType.EXPENSE.name,
    val categoryId: String = "",
    val categoryName: String = "",
    val accountId: String = "",
    val accountName: String = "",
    val destinationAccountId: String? = null,
    val destinationAccountName: String? = null,
    val counterparty: String = "",
    val note: String = "",
    val source: String = TransactionSource.MANUAL.name,
    val occurredAtMillis: Long = 0L,
    val monthKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedType: TransactionType get() = TransactionType.fromRaw(type)
    val parsedSource: TransactionSource get() = TransactionSource.fromRaw(source)
}

@Keep
@IgnoreExtraProperties
data class PaymentReminder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val kind: String = ReminderKind.PAYMENT.name,
    val amount: Double = 0.0,
    val dayOfMonth: Int = 1,
    val categoryName: String = "",
    val enabled: Boolean = true,
    val notifyDaysBefore: Int = 2,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedKind: ReminderKind get() = ReminderKind.fromRaw(kind)
}

data class StarterCategoryTemplate(
    val docId: String,
    val name: String,
    val kind: CategoryKind,
    val iconKey: String,
    val colorHex: String,
    val defaultBudget: Double
)

object FinanceDefaults {
    val starterCategories = listOf(
        StarterCategoryTemplate("cat_comida", "Comida", CategoryKind.EXPENSE, "food", "#F59E0B", 450.0),
        StarterCategoryTemplate("cat_transporte", "Transporte", CategoryKind.EXPENSE, "transport", "#38BDF8", 200.0),
        StarterCategoryTemplate("cat_entretenimiento", "Entretenimiento", CategoryKind.EXPENSE, "entertainment", "#A78BFA", 150.0),
        StarterCategoryTemplate("cat_salud", "Salud", CategoryKind.EXPENSE, "health", "#FB7185", 180.0),
        StarterCategoryTemplate("cat_hogar", "Hogar", CategoryKind.EXPENSE, "home", "#34D399", 600.0),
        StarterCategoryTemplate("cat_servicios", "Servicios", CategoryKind.EXPENSE, "utilities", "#FBBF24", 160.0),
        StarterCategoryTemplate("cat_ingresos", "Transferencias e Ingresos", CategoryKind.INCOME, "income", "#10B981", 0.0),
        StarterCategoryTemplate("cat_ahorro", "Ahorro", CategoryKind.EXPENSE, "savings", "#2DD4BF", 300.0)
    )

    val categoryPaletteHex = listOf(
        "#10B981",
        "#F59E0B",
        "#38BDF8",
        "#FB7185",
        "#A78BFA",
        "#2DD4BF",
        "#F97316",
        "#EC4899"
    )

    val categoryIcons = listOf(
        "food",
        "transport",
        "entertainment",
        "health",
        "home",
        "utilities",
        "shopping",
        "education",
        "travel",
        "savings",
        "income",
        "other"
    )

    fun monthKeyFromMillis(millis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM", Locale.US)
        return sdf.format(Date(millis))
    }
}
