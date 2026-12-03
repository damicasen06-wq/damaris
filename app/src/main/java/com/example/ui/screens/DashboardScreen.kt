package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.BankAccount
import com.example.model.ThemePreference
import com.example.model.TransactionType
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.TransactionRowCard
import com.example.ui.theme.FinanceExpenseCoral
import com.example.ui.theme.FinanceIncomeGreen
import com.example.ui.theme.FinanceTransferSky
import com.example.ui.theme.FinanceWarningAmber
import com.example.ui.theme.MonoFontFamily
import com.example.util.Formatters
import com.example.util.ParsedBankNotification
import com.example.viewmodel.DashboardSummary

@Composable
fun DashboardScreen(
    summary: DashboardSummary,
    themePreference: ThemePreference,
    pendingBankNotifications: List<ParsedBankNotification>,
    onToggleTheme: () -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onQuickAdd: (TransactionType) -> Unit,
    onOpenCsvImport: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenBudgets: () -> Unit,
    onOpenAccounts: () -> Unit,
    onConfirmBankNotification: (ParsedBankNotification) -> Unit,
    onDismissBankNotification: (String) -> Unit,
    onExportPdf: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currency = summary.profile?.currencyCode ?: "USD"
    val userName = summary.profile?.displayName ?: "Usuario"
    val categoryMap = summary.categories.associateBy { it.id }
    val monthTxs = summary.transactions.filter { it.monthKey == summary.selectedMonthKey }
    val overBudgetCount = summary.categoryBreakdowns.count { (it.budgetRatio ?: 0f) >= 0.85f }
    val activeRemindersCount = summary.reminders.count { it.enabled }
    val recentDepositors = monthTxs
        .filter { it.parsedType == TransactionType.INCOME && it.counterparty.isNotBlank() }
        .groupBy { it.counterparty }
        .map { (sender, list) -> sender to list.sumOf { it.amount } }
        .sortedByDescending { it.second }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 780.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Hola, $userName",
                            style = MaterialTheme.typography.headlineMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Panel financiero sincronizado",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row {
                        IconButton(
                            onClick = onOpenSearch,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("dashboard_search_button")
                        ) {
                            Icon(Icons.Rounded.Search, contentDescription = "Buscar movimientos")
                        }
                        IconButton(
                            onClick = onExportPdf,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("dashboard_pdf_button")
                        ) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = "Exportar PDF")
                        }
                        IconButton(
                            onClick = onToggleTheme,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("dashboard_theme_button")
                        ) {
                            Icon(
                                imageVector = if (themePreference == ThemePreference.LIGHT) {
                                    Icons.Rounded.DarkMode
                                } else {
                                    Icons.Rounded.LightMode
                                },
                                contentDescription = "Cambiar tema oscuro o claro"
                            )
                        }
                    }
                }
            }

            item {
                MonthSelectorBar(
                    monthKey = summary.selectedMonthKey,
                    onPrevious = onPreviousMonth,
                    onNext = onNextMonth
                )
            }

            // Net Balance Hero Card
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    tonalElevation = 3.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primaryContainer,
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    )
                                )
                            )
                            .padding(20.dp)
                    ) {
                        Column {
                            Text(
                                text = "Balance Total en Cuentas",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = Formatters.currency(summary.totalNetBalance, currency),
                                style = MaterialTheme.typography.displaySmall.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(16.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CashflowPill(
                                    label = "Ingresos",
                                    amount = Formatters.currency(summary.monthIncome, currency),
                                    icon = Icons.Rounded.ArrowDownward,
                                    accent = FinanceIncomeGreen,
                                    modifier = Modifier.weight(1f)
                                )
                                CashflowPill(
                                    label = "Egresos",
                                    amount = Formatters.currency(summary.monthExpense, currency),
                                    icon = Icons.Rounded.ArrowUpward,
                                    accent = FinanceExpenseCoral,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Spacer(Modifier.height(12.dp))
                            val netColor = if (summary.monthNet >= 0) FinanceIncomeGreen else FinanceExpenseCoral
                            Text(
                                text = "Flujo neto del mes: ${Formatters.currency(summary.monthNet, currency)}",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                                color = netColor
                            )
                        }
                    }
                }
            }

            // Quick Actions
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        QuickActionButton(
                            label = "Gasto",
                            icon = Icons.Rounded.Add,
                            containerColor = FinanceExpenseCoral.copy(alpha = 0.16f),
                            contentColor = FinanceExpenseCoral,
                            testTag = "quick_add_expense",
                            onClick = { onQuickAdd(TransactionType.EXPENSE) }
                        )
                    }
                    item {
                        QuickActionButton(
                            label = "Ingreso / Transf.",
                            icon = Icons.Rounded.ArrowDownward,
                            containerColor = FinanceIncomeGreen.copy(alpha = 0.16f),
                            contentColor = FinanceIncomeGreen,
                            testTag = "quick_add_income",
                            onClick = { onQuickAdd(TransactionType.INCOME) }
                        )
                    }
                    item {
                        QuickActionButton(
                            label = "Entre cuentas",
                            icon = Icons.Rounded.SwapHoriz,
                            containerColor = FinanceTransferSky.copy(alpha = 0.16f),
                            contentColor = FinanceTransferSky,
                            testTag = "quick_add_transfer",
                            onClick = { onQuickAdd(TransactionType.TRANSFER) }
                        )
                    }
                    item {
                        QuickActionButton(
                            label = "Sync banco",
                            icon = Icons.Rounded.AccountBalance,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.primary,
                            testTag = "quick_bank_sync",
                            onClick = onOpenAccounts
                        )
                    }
                    item {
                        QuickActionButton(
                            label = "Importar CSV",
                            icon = Icons.Rounded.UploadFile,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.secondary,
                            testTag = "quick_import_csv",
                            onClick = onOpenCsvImport
                        )
                    }
                }
            }

            // Pending Detected Bank Notifications (if auto-record disabled or awaiting review)
            if (pendingBankNotifications.isNotEmpty()) {
                item {
                    Text(
                        text = "Movimientos bancarios detectados (${pendingBankNotifications.size})",
                        style = MaterialTheme.typography.titleLarge
                    )
                }
                items(pendingBankNotifications, key = { it.id }) { notif ->
                    val isIncome = notif.type == TransactionType.INCOME
                    val accent = if (isIncome) FinanceIncomeGreen else FinanceExpenseCoral
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${notif.bankLabel} • ${Formatters.shortDate(notif.occurredAtMillis)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = notif.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (notif.counterparty.isNotBlank()) {
                                        Text(
                                            text = if (isIncome) "Depositó: ${notif.counterparty}" else "Comercio: ${notif.counterparty}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Text(
                                    text = "${if (isIncome) "+" else "-"}${Formatters.currency(notif.amount, currency)}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                                    color = accent
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onConfirmBankNotification(notif) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("confirm_bank_notif_${notif.id}")
                                ) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Registrar")
                                }
                                OutlinedButton(
                                    onClick = { onDismissBankNotification(notif.id) },
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Descartar")
                                }
                            }
                        }
                    }
                }
            }

            // Budget & Reminder status banners
            if (overBudgetCount > 0 || activeRemindersCount > 0) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (overBudgetCount > 0) {
                            Surface(
                                color = FinanceWarningAmber.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onOpenBudgets() }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Rounded.WarningAmber,
                                        contentDescription = "Alerta presupuesto",
                                        tint = FinanceWarningAmber
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "$overBudgetCount categoría(s) cerca o sobre el límite",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                        if (activeRemindersCount > 0) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Rounded.NotificationsActive,
                                        contentDescription = "Recordatorios activos",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "$activeRemindersCount recordatorio(s) activo(s)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Linked Accounts Strip
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Cuentas vinculadas", style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = onOpenAnalytics) {
                        Text("Ver reportes")
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(summary.accounts, key = { it.id }) { acc ->
                        AccountMiniCard(account = acc, currencyCode = currency)
                    }
                }
            }

            // Monthly Savings Goal Card
            val savingsGoal = summary.profile?.monthlySavingsGoal ?: 0.0
            if (savingsGoal > 0.0) {
                item {
                    val savedThisMonth = summary.monthNet.coerceAtLeast(0.0)
                    val progress = (savedThisMonth / savingsGoal).toFloat().coerceIn(0f, 1f)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Meta de ahorro mensual", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "${(progress * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(6.dp)),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "${Formatters.currency(savedThisMonth, currency)} de ${Formatters.currency(savingsGoal, currency)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Monthly Depositors Summary ("Quién te depositó este mes")
            if (recentDepositors.isNotEmpty()) {
                item {
                    Text("Quién te depositó este mes", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(recentDepositors, key = { it.first }) { (sender, total) ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(FinanceIncomeGreen.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Person,
                                            contentDescription = sender,
                                            tint = FinanceIncomeGreen,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = sender,
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "+${Formatters.currency(total, currency)}",
                                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                                            color = FinanceIncomeGreen
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Recent Transactions
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Movimientos recientes", style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = onOpenSearch) {
                        Text("Ver todos (${monthTxs.size})")
                    }
                }
            }

            if (monthTxs.isEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Aún no hay movimientos en este mes",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Toca \"+ Gasto\", \"Ingreso / Transf.\" o importa un extracto CSV bancario para comenzar.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(monthTxs.take(6), key = { it.id }) { tx ->
                    TransactionRowCard(
                        tx = tx,
                        category = categoryMap[tx.categoryId],
                        currencyCode = currency
                    )
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }
}

@Composable
private fun CashflowPill(
    label: String,
    amount: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.width(8.dp))
            Column {
                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = amount,
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun QuickActionButton(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = label, tint = contentColor, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor
            )
        }
    }
}

@Composable
private fun AccountMiniCard(
    account: BankAccount,
    currencyCode: String
) {
    val accent = Formatters.parseColor(account.colorHex)
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.width(178.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Formatters.accountIcon(account.parsedType),
                    contentDescription = account.name,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = account.name,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (account.lastFour.isNotBlank()) "${account.institution} ••${account.lastFour}"
                else account.institution.ifBlank { account.parsedType.labelEs },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = Formatters.currency(account.balance, currencyCode),
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                color = if (account.balance >= 0) MaterialTheme.colorScheme.onSurface else FinanceExpenseCoral
            )
        }
    }
}
