package com.example.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.TransactionRecord
import com.example.model.TransactionType
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.TransactionRowCard
import com.example.ui.theme.MonoFontFamily
import com.example.util.Formatters
import com.example.viewmodel.DashboardSummary

@Composable
fun TransactionsScreen(
    summary: DashboardSummary,
    searchQuery: String,
    typeFilter: TransactionType?,
    categoryFilterId: String?,
    onSearchQueryChange: (String) -> Unit,
    onTypeFilterChange: (TransactionType?) -> Unit,
    onCategoryFilterChange: (String?) -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onDeleteTransaction: (TransactionRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    val currency = summary.profile?.currencyCode ?: "USD"
    val categoryMap = remember(summary.categories) { summary.categories.associateBy { it.id } }
    var pendingDelete by remember { mutableStateOf<TransactionRecord?>(null) }

    val filtered = remember(summary.transactions, summary.selectedMonthKey, searchQuery, typeFilter, categoryFilterId) {
        val q = searchQuery.trim().lowercase()
        summary.transactions.filter { tx ->
            val matchesMonth = if (q.isNotBlank()) true else tx.monthKey == summary.selectedMonthKey
            val matchesType = typeFilter == null || tx.parsedType == typeFilter
            val matchesCat = categoryFilterId == null || tx.categoryId == categoryFilterId
            val matchesQuery = q.isBlank() ||
                tx.title.lowercase().contains(q) ||
                tx.counterparty.lowercase().contains(q) ||
                tx.categoryName.lowercase().contains(q) ||
                tx.accountName.lowercase().contains(q) ||
                tx.note.lowercase().contains(q)
            matchesMonth && matchesType && matchesCat && matchesQuery
        }
    }

    if (pendingDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Eliminar movimiento") },
            text = {
                Text("Se eliminará \"${pendingDelete!!.title}\" y se revertirá el saldo de la cuenta automáticamente.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteTransaction(pendingDelete!!)
                        pendingDelete = null
                    }
                ) {
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 780.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("Movimientos", style = MaterialTheme.typography.headlineMedium)
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("Buscar por concepto, remitente, categoría o cuenta...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Buscar") },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Rounded.Clear, contentDescription = "Limpiar búsqueda")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("transactions_search_input")
                )
            }

            if (searchQuery.isBlank()) {
                item {
                    MonthSelectorBar(
                        monthKey = summary.selectedMonthKey,
                        onPrevious = onPreviousMonth,
                        onNext = onNextMonth
                    )
                }
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = typeFilter == null,
                            onClick = { onTypeFilterChange(null) },
                            label = { Text("Todos") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = typeFilter == TransactionType.EXPENSE,
                            onClick = { onTypeFilterChange(TransactionType.EXPENSE) },
                            label = { Text("Egresos") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = typeFilter == TransactionType.INCOME,
                            onClick = { onTypeFilterChange(TransactionType.INCOME) },
                            label = { Text("Ingresos") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = typeFilter == TransactionType.TRANSFER,
                            onClick = { onTypeFilterChange(TransactionType.TRANSFER) },
                            label = { Text("Transferencias") }
                        )
                    }
                }
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = categoryFilterId == null,
                            onClick = { onCategoryFilterChange(null) },
                            label = { Text("Todas las categorías") }
                        )
                    }
                    items(summary.categories, key = { it.id }) { cat ->
                        FilterChip(
                            selected = categoryFilterId == cat.id,
                            onClick = {
                                onCategoryFilterChange(if (categoryFilterId == cat.id) null else cat.id)
                            },
                            label = { Text(cat.name) }
                        )
                    }
                }
            }

            item {
                val sumExpenses = filtered.filter { it.parsedType == TransactionType.EXPENSE }.sumOf { it.amount }
                val sumIncome = filtered.filter { it.parsedType == TransactionType.INCOME }.sumOf { it.amount }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${filtered.size} resultado(s)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "+${Formatters.currency(sumIncome, currency)}  /  -${Formatters.currency(sumExpenses, currency)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (filtered.isEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("No se encontraron movimientos", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Prueba cambiando el filtro o el término de búsqueda.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filtered, key = { it.id }) { tx ->
                    TransactionRowCard(
                        tx = tx,
                        category = categoryMap[tx.categoryId],
                        currencyCode = currency,
                        onDelete = { pendingDelete = tx }
                    )
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }
}
