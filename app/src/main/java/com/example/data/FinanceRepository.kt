package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AccountType
import com.example.model.BankAccount
import com.example.model.CategoryKind
import com.example.model.ExpenseCategory
import com.example.model.FinanceDefaults
import com.example.model.PaymentReminder
import com.example.model.ReminderKind
import com.example.model.TransactionRecord
import com.example.model.TransactionSource
import com.example.model.TransactionType
import com.example.model.UserProfile
import com.example.util.ParsedCsvTransaction
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.abs

class FinanceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Debes iniciar sesión con Google para sincronizar tus datos.")
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Sesión cambiada" }
        val path = "users/$uid"
        emitAll(
            userDoc(uid).snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> logStreamError(error, OperationType.GET, path, uid) }
        )
    }

    fun observeAccounts(userId: String): Flow<List<BankAccount>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Sesión cambiada" }
        val path = "users/$uid/accounts"
        emitAll(
            userDoc(uid).collection("accounts")
                .snapshots()
                .map { snap ->
                    snap.toObjects(BankAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
                .catch { error -> logStreamError(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeCategories(userId: String): Flow<List<ExpenseCategory>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Sesión cambiada" }
        val path = "users/$uid/categories"
        emitAll(
            userDoc(uid).collection("categories")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ExpenseCategory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareByDescending<ExpenseCategory> { it.systemDefault }.thenBy { it.name.lowercase() })
                }
                .catch { error -> logStreamError(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeTransactions(userId: String): Flow<List<TransactionRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Sesión cambiada" }
        val path = "users/$uid/transactions"
        emitAll(
            userDoc(uid).collection("transactions")
                .orderBy("occurredAtMillis", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(TransactionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> logStreamError(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeReminders(userId: String): Flow<List<PaymentReminder>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Sesión cambiada" }
        val path = "users/$uid/reminders"
        emitAll(
            userDoc(uid).collection("reminders")
                .snapshots()
                .map { snap ->
                    snap.toObjects(PaymentReminder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.dayOfMonth }
                }
                .catch { error -> logStreamError(error, OperationType.LIST, path, uid) }
        )
    }

    private fun logStreamError(error: Throwable, op: OperationType, path: String, uid: String): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
        throw error
    }

    suspend fun ensureStarterSetup(userId: String, displayName: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val profileSnap = userDoc(uid).get().await()
            val categoriesSnap = userDoc(uid).collection("categories").limit(1).get().await()
            val accountsSnap = userDoc(uid).collection("accounts").limit(1).get().await()

            val batch = db.batch()
            var hasWrites = false

            if (!profileSnap.exists()) {
                val safeName = displayName.trim().ifBlank { "Usuario" }.take(80)
                batch.set(
                    userDoc(uid),
                    mapOf(
                        "userId" to uid,
                        "displayName" to safeName,
                        "currencyCode" to "USD",
                        "monthlySavingsGoal" to 300.0,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                hasWrites = true
            }

            if (categoriesSnap.isEmpty) {
                FinanceDefaults.starterCategories.forEach { tpl ->
                    val catRef = userDoc(uid).collection("categories").document(tpl.docId)
                    batch.set(
                        catRef,
                        mapOf(
                            "userId" to uid,
                            "name" to tpl.name,
                            "kind" to tpl.kind.name,
                            "iconKey" to tpl.iconKey,
                            "colorHex" to tpl.colorHex,
                            "monthlyBudget" to tpl.defaultBudget,
                            "systemDefault" to true,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                hasWrites = true
            }

            if (accountsSnap.isEmpty) {
                val accRef = userDoc(uid).collection("accounts").document("acc_principal")
                batch.set(
                    accRef,
                    mapOf(
                        "userId" to uid,
                        "name" to "Cuenta Principal",
                        "institution" to "Mi Banco",
                        "accountType" to AccountType.CHECKING.name,
                        "lastFour" to "",
                        "balance" to 0.0,
                        "colorHex" to "#10B981",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                hasWrites = true
            }

            if (hasWrites) {
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun addTransaction(
        title: String,
        amount: Double,
        type: TransactionType,
        category: ExpenseCategory,
        account: BankAccount,
        destinationAccount: BankAccount? = null,
        counterparty: String = "",
        note: String = "",
        occurredAtMillis: Long = System.currentTimeMillis(),
        source: TransactionSource = TransactionSource.MANUAL
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/transactions"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(100)
            require(cleanTitle.isNotBlank()) { "El título no puede estar vacío." }
            require(amount > 0.0 && amount <= 1_000_000_000.0) { "El monto debe ser mayor a 0." }
            require(account.id.isNotBlank()) { "Selecciona una cuenta válida." }
            require(category.id.isNotBlank()) { "Selecciona una categoría válida." }
            if (type == TransactionType.TRANSFER) {
                require(destinationAccount != null && destinationAccount.id.isNotBlank() && destinationAccount.id != account.id) {
                    "Selecciona una cuenta destino diferente."
                }
            }

            val txRef = userDoc(uid).collection("transactions").document()
            path = txRef.path

            val monthKey = FinanceDefaults.monthKeyFromMillis(occurredAtMillis)
            val cleanNote = note.trim().take(300)
            val cleanCounterparty = counterparty.trim().take(80)

            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "title" to cleanTitle,
                "amount" to amount,
                "type" to type.name,
                "categoryId" to category.id,
                "categoryName" to category.name.trim().take(40),
                "accountId" to account.id,
                "accountName" to account.name.trim().take(50),
                "destinationAccountId" to if (type == TransactionType.TRANSFER) destinationAccount?.id else null,
                "destinationAccountName" to if (type == TransactionType.TRANSFER) destinationAccount?.name?.trim()?.take(50) else null,
                "counterparty" to cleanCounterparty,
                "note" to cleanNote,
                "source" to source.name,
                "occurredAtMillis" to occurredAtMillis,
                "monthKey" to monthKey,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }.mapValues { it.value!! }

            val batch = db.batch()
            batch.set(txRef, payload)

            val sourceAccRef = userDoc(uid).collection("accounts").document(account.id)
            val sourceDelta = when (type) {
                TransactionType.EXPENSE -> -amount
                TransactionType.INCOME -> amount
                TransactionType.TRANSFER -> -amount
            }
            batch.update(
                sourceAccRef,
                mapOf(
                    "balance" to FieldValue.increment(sourceDelta),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            if (type == TransactionType.TRANSFER && destinationAccount != null) {
                val destAccRef = userDoc(uid).collection("accounts").document(destinationAccount.id)
                batch.update(
                    destAccRef,
                    mapOf(
                        "balance" to FieldValue.increment(amount),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTransaction(tx: TransactionRecord, accounts: List<BankAccount>): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/transactions/${tx.id}"
        return try {
            val uid = requireUserId()
            require(tx.id.isNotBlank())
            val txRef = userDoc(uid).collection("transactions").document(tx.id)
            path = txRef.path

            val batch = db.batch()
            batch.delete(txRef)

            if (accounts.any { it.id == tx.accountId }) {
                val reverseSourceDelta = when (tx.parsedType) {
                    TransactionType.EXPENSE -> tx.amount
                    TransactionType.INCOME -> -tx.amount
                    TransactionType.TRANSFER -> tx.amount
                }
                batch.update(
                    userDoc(uid).collection("accounts").document(tx.accountId),
                    mapOf(
                        "balance" to FieldValue.increment(reverseSourceDelta),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            if (tx.parsedType == TransactionType.TRANSFER && !tx.destinationAccountId.isNullOrBlank()) {
                if (accounts.any { it.id == tx.destinationAccountId }) {
                    batch.update(
                        userDoc(uid).collection("accounts").document(tx.destinationAccountId),
                        mapOf(
                            "balance" to FieldValue.increment(-tx.amount),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun importCsvTransactions(
        account: BankAccount,
        rows: List<ParsedCsvTransaction>,
        categories: List<ExpenseCategory>
    ): Result<Int> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/transactions"
        return try {
            val uid = requireUserId()
            require(rows.isNotEmpty()) { "No se encontraron movimientos válidos en el archivo CSV." }
            require(account.id.isNotBlank())

            val fallbackExpense = categories.firstOrNull { it.parsedKind == CategoryKind.EXPENSE }
                ?: ExpenseCategory(id = "cat_comida", name = "Comida")
            val fallbackIncome = categories.firstOrNull { it.parsedKind == CategoryKind.INCOME }
                ?: ExpenseCategory(id = "cat_ingresos", name = "Transferencias e Ingresos")

            var netDelta = 0.0
            var importedCount = 0

            // Chunk into batches of 350 writes (under Firestore's 500 write limit)
            rows.chunked(350).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { row ->
                    val amountAbs = abs(row.amount)
                    if (amountAbs > 0.0) {
                        val txRef = userDoc(uid).collection("transactions").document()
                        path = txRef.path
                        val matchedCat = if (row.type == TransactionType.INCOME) {
                            categories.firstOrNull { it.name.equals(row.suggestedCategoryName, ignoreCase = true) }
                                ?: fallbackIncome
                        } else {
                            categories.firstOrNull { it.name.equals(row.suggestedCategoryName, ignoreCase = true) }
                                ?: fallbackExpense
                        }

                        val payload = mapOf(
                            "userId" to uid,
                            "title" to row.title.trim().ifBlank { "Movimiento bancario" }.take(100),
                            "amount" to amountAbs,
                            "type" to row.type.name,
                            "categoryId" to matchedCat.id,
                            "categoryName" to matchedCat.name.take(40),
                            "accountId" to account.id,
                            "accountName" to account.name.take(50),
                            "counterparty" to row.counterparty.trim().take(80),
                            "note" to "Importado desde extracto bancario",
                            "source" to TransactionSource.BANK_CSV_IMPORT.name,
                            "occurredAtMillis" to row.occurredAtMillis,
                            "monthKey" to FinanceDefaults.monthKeyFromMillis(row.occurredAtMillis),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        batch.set(txRef, payload)
                        netDelta += if (row.type == TransactionType.INCOME) amountAbs else -amountAbs
                        importedCount++
                    }
                }
                batch.commit().await()
            }

            if (netDelta != 0.0) {
                userDoc(uid).collection("accounts").document(account.id)
                    .update(
                        mapOf(
                            "balance" to FieldValue.increment(netDelta),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            }

            Result.success(importedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun addCategory(
        name: String,
        kind: CategoryKind,
        iconKey: String,
        colorHex: String,
        monthlyBudget: Double
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/categories"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(40)
            require(cleanName.isNotBlank()) { "El nombre de la categoría es obligatorio." }
            require(monthlyBudget >= 0.0) { "El presupuesto debe ser mayor o igual a 0." }

            val docRef = userDoc(uid).collection("categories").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "kind" to kind.name,
                    "iconKey" to iconKey.take(30).ifBlank { "other" },
                    "colorHex" to normalizeHexColor(colorHex),
                    "monthlyBudget" to monthlyBudget,
                    "systemDefault" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCategoryBudget(categoryId: String, monthlyBudget: Double, name: String? = null): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/categories/$categoryId"
        return try {
            val uid = requireUserId()
            require(categoryId.isNotBlank())
            require(monthlyBudget >= 0.0 && monthlyBudget <= 1_000_000_000.0)
            val docRef = userDoc(uid).collection("categories").document(categoryId)
            path = docRef.path
            val updates = mutableMapOf<String, Any>(
                "monthlyBudget" to monthlyBudget,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!name.isNullOrBlank()) {
                updates["name"] = name.trim().take(40)
            }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCategory(categoryId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/categories/$categoryId"
        return try {
            val uid = requireUserId()
            require(categoryId.isNotBlank())
            val docRef = userDoc(uid).collection("categories").document(categoryId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addAccount(
        name: String,
        institution: String,
        accountType: AccountType,
        lastFour: String,
        initialBalance: Double,
        colorHex: String
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/accounts"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(50)
            require(cleanName.isNotBlank()) { "El nombre de la cuenta es obligatorio." }
            val cleanLastFour = lastFour.filter { it.isDigit() }.take(4)

            val docRef = userDoc(uid).collection("accounts").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "institution" to institution.trim().take(50),
                    "accountType" to accountType.name,
                    "lastFour" to cleanLastFour,
                    "balance" to initialBalance.coerceIn(-1_000_000_000.0, 1_000_000_000.0),
                    "colorHex" to normalizeHexColor(colorHex),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAccount(accountId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/accounts/$accountId"
        return try {
            val uid = requireUserId()
            require(accountId.isNotBlank())
            val docRef = userDoc(uid).collection("accounts").document(accountId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addReminder(
        title: String,
        kind: ReminderKind,
        amount: Double,
        dayOfMonth: Int,
        categoryName: String,
        notifyDaysBefore: Int
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/reminders"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(80)
            require(cleanTitle.isNotBlank()) { "El título del recordatorio es obligatorio." }
            require(dayOfMonth in 1..31)
            require(notifyDaysBefore in 0..14)
            require(amount >= 0.0)

            val docRef = userDoc(uid).collection("reminders").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "kind" to kind.name,
                    "amount" to amount,
                    "dayOfMonth" to dayOfMonth,
                    "categoryName" to categoryName.trim().take(40),
                    "enabled" to true,
                    "notifyDaysBefore" to notifyDaysBefore,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleReminder(reminderId: String, enabled: Boolean): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/reminders/$reminderId"
        return try {
            val uid = requireUserId()
            require(reminderId.isNotBlank())
            val docRef = userDoc(uid).collection("reminders").document(reminderId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "enabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteReminder(reminderId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/reminders/$reminderId"
        return try {
            val uid = requireUserId()
            require(reminderId.isNotBlank())
            val docRef = userDoc(uid).collection("reminders").document(reminderId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfilePreferences(currencyCode: String, monthlySavingsGoal: Double): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val cleanCurrency = currencyCode.trim().uppercase().take(5).ifBlank { "USD" }
            require(cleanCurrency.length in 3..5)
            require(monthlySavingsGoal >= 0.0)
            val docRef = userDoc(uid)
            path = docRef.path
            docRef.update(
                mapOf(
                    "currencyCode" to cleanCurrency,
                    "monthlySavingsGoal" to monthlySavingsGoal,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun normalizeHexColor(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.matches(Regex("^#[0-9A-Fa-f]{6}$"))) trimmed else "#10B981"
    }
}
