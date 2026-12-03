package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.FinanceRepository
import com.example.data.UserPreferencesStore
import com.example.model.AccountType
import com.example.model.BankAccount
import com.example.model.CategoryKind
import com.example.model.ExpenseCategory
import com.example.model.FinanceDefaults
import com.example.model.PaymentReminder
import com.example.model.ReminderKind
import com.example.model.ThemePreference
import com.example.model.TransactionRecord
import com.example.model.TransactionSource
import com.example.model.TransactionType
import com.example.model.UserProfile
import com.example.util.ParsedBankNotification
import com.example.util.ParsedCsvTransaction
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class CategoryBreakdown(
    val category: ExpenseCategory,
    val spent: Double,
    val percentageOfTotal: Float,
    val budgetRatio: Float?
)

data class MonthlyCashflowPoint(
    val monthKey: String,
    val label: String,
    val income: Double,
    val expense: Double
) {
    val net: Double get() = income - expense
}

data class DashboardSummary(
    val profile: UserProfile?,
    val accounts: List<BankAccount>,
    val categories: List<ExpenseCategory>,
    val transactions: List<TransactionRecord>,
    val reminders: List<PaymentReminder>,
    val selectedMonthKey: String,
    val totalNetBalance: Double,
    val monthIncome: Double,
    val monthExpense: Double,
    val previousMonthIncome: Double,
    val previousMonthExpense: Double,
    val monthNet: Double,
    val savingsRate: Float,
    val categoryBreakdowns: List<CategoryBreakdown>,
    val sixMonthTrend: List<MonthlyCashflowPoint>,
    val dailyExpensesInMonth: List<Pair<Int, Double>>
)

sealed interface FinanceEvent {
    data class Message(val text: String) : FinanceEvent
    data class BudgetThresholdCrossed(
        val categoryName: String,
        val spent: Double,
        val budget: Double,
        val currencyCode: String
    ) : FinanceEvent
}

class FinanceViewModel(
    private val repository: FinanceRepository,
    private val preferencesStore: UserPreferencesStore,
    private val currentUserId: String,
    private val initialDisplayName: String
) : ViewModel() {

    private val _selectedMonthKey = MutableStateFlow(FinanceDefaults.monthKeyFromMillis(System.currentTimeMillis()))
    val selectedMonthKey: StateFlow<String> = _selectedMonthKey.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _typeFilter = MutableStateFlow<TransactionType?>(null)
    val typeFilter: StateFlow<TransactionType?> = _typeFilter.asStateFlow()

    private val _categoryFilterId = MutableStateFlow<String?>(null)
    val categoryFilterId: StateFlow<String?> = _categoryFilterId.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _events = MutableSharedFlow<FinanceEvent>()
    val events = _events.asSharedFlow()

    val themePreference: StateFlow<ThemePreference> = preferencesStore.themePreference
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), ThemePreference.DARK)

    val biometricLockEnabled: StateFlow<Boolean> = preferencesStore.biometricLockEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), false)

    val budgetAlertsEnabled: StateFlow<Boolean> = preferencesStore.budgetAlertsEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), true)

    val bankNotificationSyncEnabled: StateFlow<Boolean> = preferencesStore.bankNotificationSyncEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), true)

    val bankNotificationAutoRecord: StateFlow<Boolean> = preferencesStore.bankNotificationAutoRecord
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), true)

    val bankSyncTargetAccountId: StateFlow<String> = preferencesStore.bankSyncTargetAccountId
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), "")

    val pendingBankNotifications: StateFlow<List<ParsedBankNotification>> = preferencesStore.pendingBankNotifications
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    private data class CoreStreams(
        val profile: UserProfile?,
        val accounts: List<BankAccount>,
        val categories: List<ExpenseCategory>,
        val transactions: List<TransactionRecord>,
        val reminders: List<PaymentReminder>
    )

    private val coreStreamsFlow = combine(
        repository.observeProfile(currentUserId),
        repository.observeAccounts(currentUserId),
        repository.observeCategories(currentUserId),
        repository.observeTransactions(currentUserId),
        repository.observeReminders(currentUserId)
    ) { profile, accounts, categories, transactions, reminders ->
        CoreStreams(profile, accounts, categories, transactions, reminders)
    }

    val dashboardState: StateFlow<UiState<DashboardSummary>> = combine(
        coreStreamsFlow,
        _selectedMonthKey
    ) { core, monthKey ->
        // Persist lightweight snapshot of active reminders for local WorkManager worker
        persistRemindersForWorker(core.reminders, core.profile?.currencyCode ?: "USD")
        buildDashboardSummary(core, monthKey)
    }
        .map<DashboardSummary, UiState<DashboardSummary>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing financial streams", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "No se pudieron cargar tus datos financieros"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    init {
        viewModelScope.launch {
            val res = repository.ensureStarterSetup(currentUserId, initialDisplayName)
            res.onFailure {
                Log.w(TAG, "Starter setup warning: ${it.message}")
            }
        }
    }

    fun selectMonth(monthKey: String) {
        _selectedMonthKey.value = monthKey
    }

    fun shiftMonth(deltaMonths: Int) {
        val cal = parseMonthCalendar(_selectedMonthKey.value)
        cal.add(Calendar.MONTH, deltaMonths)
        _selectedMonthKey.value = SimpleDateFormat("yyyy-MM", Locale.US).format(cal.time)
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateTypeFilter(type: TransactionType?) {
        _typeFilter.value = type
    }

    fun updateCategoryFilter(categoryId: String?) {
        _categoryFilterId.value = categoryId
    }

    fun setThemePreference(pref: ThemePreference) {
        viewModelScope.launch { preferencesStore.setThemePreference(pref) }
    }

    fun setBiometricLockEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesStore.setBiometricLockEnabled(enabled) }
    }

    fun setBudgetAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesStore.setBudgetAlertsEnabled(enabled) }
    }

    fun setBankNotificationSyncEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesStore.setBankNotificationSyncEnabled(enabled) }
    }

    fun setBankNotificationAutoRecord(auto: Boolean) {
        viewModelScope.launch { preferencesStore.setBankNotificationAutoRecord(auto) }
    }

    fun setBankSyncTargetAccountId(accountId: String) {
        viewModelScope.launch { preferencesStore.setBankSyncTargetAccountId(accountId) }
    }

    fun confirmPendingBankNotification(
        item: ParsedBankNotification,
        account: BankAccount,
        categories: List<ExpenseCategory>
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val category = if (item.type == TransactionType.INCOME) {
                categories.firstOrNull { it.parsedKind == CategoryKind.INCOME } ?: categories.firstOrNull()
            } else {
                categories.firstOrNull { it.parsedKind == CategoryKind.EXPENSE } ?: categories.firstOrNull()
            }
            if (category == null) {
                _isBusy.value = false
                _events.emit(FinanceEvent.Message("Crea una categoría primero para registrar el movimiento"))
                return@launch
            }
            val res = repository.addTransaction(
                title = item.title,
                amount = item.amount,
                type = item.type,
                category = category,
                account = account,
                counterparty = item.counterparty,
                note = "Sincronizado desde notificación de ${item.bankLabel}",
                occurredAtMillis = item.occurredAtMillis,
                source = TransactionSource.BANK_NOTIFICATION
            )
            _isBusy.value = false
            res.fold(
                onSuccess = {
                    preferencesStore.removePendingBankNotification(item.id)
                    _events.emit(FinanceEvent.Message("Movimiento de ${item.bankLabel} registrado"))
                },
                onFailure = { err ->
                    _events.emit(FinanceEvent.Message(err.localizedMessage ?: "Error al registrar movimiento bancario"))
                }
            )
        }
    }

    fun dismissPendingBankNotification(id: String) {
        viewModelScope.launch {
            preferencesStore.removePendingBankNotification(id)
        }
    }

    fun addTransaction(
        title: String,
        amount: Double,
        type: TransactionType,
        category: ExpenseCategory,
        account: BankAccount,
        destinationAccount: BankAccount? = null,
        counterparty: String = "",
        note: String = "",
        occurredAtMillis: Long = System.currentTimeMillis()
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val currentSummary = (dashboardState.value as? UiState.Success)?.data
            val res = repository.addTransaction(
                title = title,
                amount = amount,
                type = type,
                category = category,
                account = account,
                destinationAccount = destinationAccount,
                counterparty = counterparty,
                note = note,
                occurredAtMillis = occurredAtMillis,
                source = TransactionSource.MANUAL
            )
            _isBusy.value = false
            res.fold(
                onSuccess = {
                    val txMonthKey = FinanceDefaults.monthKeyFromMillis(occurredAtMillis)
                    if (type == TransactionType.EXPENSE && category.monthlyBudget > 0.0 && budgetAlertsEnabled.value) {
                        val existingCatSpent = currentSummary?.transactions
                            ?.filter {
                                it.monthKey == txMonthKey &&
                                    it.parsedType == TransactionType.EXPENSE &&
                                    it.categoryId == category.id
                            }?.sumOf { it.amount } ?: 0.0
                        val newTotalSpent = existingCatSpent + amount
                        if (newTotalSpent >= category.monthlyBudget * 0.8) {
                            _events.emit(
                                FinanceEvent.BudgetThresholdCrossed(
                                    categoryName = category.name,
                                    spent = newTotalSpent,
                                    budget = category.monthlyBudget,
                                    currencyCode = currentSummary?.profile?.currencyCode ?: "USD"
                                )
                            )
                        }
                    }
                    _events.emit(FinanceEvent.Message("Movimiento registrado y balance actualizado"))
                },
                onFailure = { err ->
                    _events.emit(FinanceEvent.Message(err.localizedMessage ?: "Error al guardar movimiento"))
                }
            )
        }
    }

    fun deleteTransaction(tx: TransactionRecord, accounts: List<BankAccount>) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.deleteTransaction(tx, accounts)
            _isBusy.value = false
            res.fold(
                onSuccess = { _events.emit(FinanceEvent.Message("Movimiento eliminado y saldo ajustado")) },
                onFailure = { _events.emit(FinanceEvent.Message(it.localizedMessage ?: "Error al eliminar")) }
            )
        }
    }

    fun importBankCsv(
        account: BankAccount,
        rows: List<ParsedCsvTransaction>,
        categories: List<ExpenseCategory>
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.importCsvTransactions(account, rows, categories)
            _isBusy.value = false
            res.fold(
                onSuccess = { count ->
                    _events.emit(FinanceEvent.Message("$count movimientos bancarios sincronizados con ${account.name}"))
                },
                onFailure = {
                    _events.emit(FinanceEvent.Message(it.localizedMessage ?: "Error al importar extracto CSV"))
                }
            )
        }
    }

    fun addCategory(
        name: String,
        kind: CategoryKind,
        iconKey: String,
        colorHex: String,
        monthlyBudget: Double
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.addCategory(name, kind, iconKey, colorHex, monthlyBudget)
            _isBusy.value = false
            res.fold(
                onSuccess = { _events.emit(FinanceEvent.Message("Categoría \"$name\" añadida")) },
                onFailure = { _events.emit(FinanceEvent.Message(it.localizedMessage ?: "Error al crear categoría")) }
            )
        }
    }

    fun updateCategoryBudget(categoryId: String, monthlyBudget: Double, name: String? = null) {
        viewModelScope.launch {
            val res = repository.updateCategoryBudget(categoryId, monthlyBudget, name)
            res.fold(
                onSuccess = { _events.emit(FinanceEvent.Message("Presupuesto actualizado")) },
                onFailure = { _events.emit(FinanceEvent.Message(it.localizedMessage ?: "Error al actualizar presupuesto")) }
            )
        }
    }

    fun deleteCategory(categoryId: String) {
        viewModelScope.launch {
            val res = repository.deleteCategory(categoryId)
            res.fold(
                onSuccess = { _events.emit(FinanceEvent.Message("Categoría eliminada")) },
                onFailure = { _events.emit(FinanceEvent.Message(it.localizedMessage ?: "Error al eliminar categoría")) }
            )
        }
    }

    fun addAccount(
        name: String,
        institution: String,
        accountType: AccountType,
        lastFour: String,
        initialBalance: Double,
        colorHex: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.addAccount(name, institution, accountType, lastFour, initialBalance, colorHex)
            _isBusy.value = false
            res.fold(
                onSuccess = { _events.emit(FinanceEvent.Message("Cuenta \"$name\" vinculada")) },
                onFailure = { _events.emit(FinanceEvent.Message(it.localizedMessage ?: "Error al crear cuenta")) }
            )
        }
    }

    fun deleteAccount(accountId: String) {
        viewModelScope.launch {
            val res = repository.deleteAccount(accountId)
            res.fold(
                onSuccess = { _events.emit(FinanceEvent.Message("Cuenta eliminada")) },
                onFailure = { _events.emit(FinanceEvent.Message(it.localizedMessage ?: "Error al eliminar cuenta")) }
            )
        }
    }

    fun addReminder(
        title: String,
        kind: ReminderKind,
        amount: Double,
        dayOfMonth: Int,
        categoryName: String,
        notifyDaysBefore: Int
    ) {
        viewModelScope.launch {
            val res = repository.addReminder(title, kind, amount, dayOfMonth, categoryName, notifyDaysBefore)
            res.fold(
                onSuccess = { _events.emit(FinanceEvent.Message("Recordatorio programado")) },
                onFailure = { _events.emit(FinanceEvent.Message(it.localizedMessage ?: "Error al programar recordatorio")) }
            )
        }
    }

    fun toggleReminder(reminderId: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleReminder(reminderId, enabled)
        }
    }

    fun deleteReminder(reminderId: String) {
        viewModelScope.launch {
            repository.deleteReminder(reminderId)
        }
    }

    fun updateProfilePreferences(currencyCode: String, monthlySavingsGoal: Double) {
        viewModelScope.launch {
            val res = repository.updateProfilePreferences(currencyCode, monthlySavingsGoal)
            res.fold(
                onSuccess = { _events.emit(FinanceEvent.Message("Preferencias guardadas")) },
                onFailure = { _events.emit(FinanceEvent.Message(it.localizedMessage ?: "Error al guardar preferencias")) }
            )
        }
    }

    private fun buildDashboardSummary(core: CoreStreams, monthKey: String): DashboardSummary {
        val monthTxs = core.transactions.filter { it.monthKey == monthKey }
        val monthIncome = monthTxs.filter { it.parsedType == TransactionType.INCOME }.sumOf { it.amount }
        val monthExpense = monthTxs.filter { it.parsedType == TransactionType.EXPENSE }.sumOf { it.amount }
        val monthNet = monthIncome - monthExpense

        val prevCal = parseMonthCalendar(monthKey).apply { add(Calendar.MONTH, -1) }
        val prevKey = SimpleDateFormat("yyyy-MM", Locale.US).format(prevCal.time)
        val prevTxs = core.transactions.filter { it.monthKey == prevKey }
        val prevIncome = prevTxs.filter { it.parsedType == TransactionType.INCOME }.sumOf { it.amount }
        val prevExpense = prevTxs.filter { it.parsedType == TransactionType.EXPENSE }.sumOf { it.amount }

        val totalNetBalance = core.accounts.sumOf { it.balance }
        val savingsRate = if (monthIncome > 0.0) {
            ((monthIncome - monthExpense) / monthIncome).toFloat().coerceIn(-1f, 1f)
        } else 0f

        val spentByCatId = monthTxs
            .filter { it.parsedType == TransactionType.EXPENSE }
            .groupBy { it.categoryId }
            .mapValues { (_, list) -> list.sumOf { it.amount } }

        val breakdowns = core.categories
            .filter { it.parsedKind == CategoryKind.EXPENSE }
            .map { cat ->
                val spent = spentByCatId[cat.id] ?: 0.0
                val pct = if (monthExpense > 0.0) (spent / monthExpense).toFloat() else 0f
                val budgetRatio = if (cat.monthlyBudget > 0.0) (spent / cat.monthlyBudget).toFloat() else null
                CategoryBreakdown(cat, spent, pct, budgetRatio)
            }
            .sortedByDescending { it.spent }

        val sixMonthTrend = (5 downTo 0).map { offset ->
            val cal = parseMonthCalendar(monthKey).apply { add(Calendar.MONTH, -offset) }
            val key = SimpleDateFormat("yyyy-MM", Locale.US).format(cal.time)
            val label = SimpleDateFormat("MMM", Locale.forLanguageTag("es-ES")).format(cal.time)
                .replaceFirstChar { it.uppercase() }
                .take(3)
            val txs = core.transactions.filter { it.monthKey == key }
            MonthlyCashflowPoint(
                monthKey = key,
                label = label,
                income = txs.filter { it.parsedType == TransactionType.INCOME }.sumOf { it.amount },
                expense = txs.filter { it.parsedType == TransactionType.EXPENSE }.sumOf { it.amount }
            )
        }

        val calMonth = parseMonthCalendar(monthKey)
        val maxDays = calMonth.getActualMaximum(Calendar.DAY_OF_MONTH)
        val dayTotals = DoubleArray(maxDays + 1)
        val dayCal = Calendar.getInstance()
        monthTxs.filter { it.parsedType == TransactionType.EXPENSE }.forEach { tx ->
            dayCal.timeInMillis = tx.occurredAtMillis
            val day = dayCal.get(Calendar.DAY_OF_MONTH).coerceIn(1, maxDays)
            dayTotals[day] += tx.amount
        }
        val dailyExpenses = (1..maxDays).map { day -> day to dayTotals[day] }

        return DashboardSummary(
            profile = core.profile,
            accounts = core.accounts,
            categories = core.categories,
            transactions = core.transactions,
            reminders = core.reminders,
            selectedMonthKey = monthKey,
            totalNetBalance = totalNetBalance,
            monthIncome = monthIncome,
            monthExpense = monthExpense,
            previousMonthIncome = prevIncome,
            previousMonthExpense = prevExpense,
            monthNet = monthNet,
            savingsRate = savingsRate,
            categoryBreakdowns = breakdowns,
            sixMonthTrend = sixMonthTrend,
            dailyExpensesInMonth = dailyExpenses
        )
    }

    private fun parseMonthCalendar(monthKey: String): Calendar {
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: 2026
        val month = (parts.getOrNull(1)?.toIntOrNull() ?: 12) - 1
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
        }
    }

    private fun persistRemindersForWorker(reminders: List<PaymentReminder>, currencyCode: String) {
        viewModelScope.launch {
            val arr = JSONArray()
            reminders.filter { it.enabled }.forEach { r ->
                arr.put(
                    JSONObject().apply {
                        put("id", r.id)
                        put("title", r.title)
                        put("kind", r.kind)
                        put("amount", r.amount)
                        put("dayOfMonth", r.dayOfMonth)
                        put("notifyDaysBefore", r.notifyDaysBefore)
                        put("currencyCode", currencyCode)
                    }
                )
            }
            preferencesStore.saveReminderSnapshot(arr.toString())
        }
    }

    private companion object {
        const val TAG = "FinanceVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
