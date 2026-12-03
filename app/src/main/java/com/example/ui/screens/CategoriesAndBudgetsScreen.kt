package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.CategoryKind
import com.example.model.ExpenseCategory
import com.example.model.FinanceDefaults
import com.example.ui.theme.FinanceExpenseCoral
import com.example.ui.theme.FinanceIncomeGreen
import com.example.ui.theme.FinanceWarningAmber
import com.example.ui.theme.MonoFontFamily
import com.example.util.Formatters
import com.example.viewmodel.CategoryBreakdown
import com.example.viewmodel.DashboardSummary

@Composable
fun CategoriesAndBudgetsScreen(
    summary: DashboardSummary,
    onAddCategory: (name: String, kind: CategoryKind, iconKey: String, colorHex: String, monthlyBudget: Double) -> Unit,
    onUpdateCategoryBudget: (categoryId: String, monthlyBudget: Double) -> Unit,
    onDeleteCategory: (categoryId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val currency = summary.profile?.currencyCode ?: "USD"
    var showAddDialog by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<ExpenseCategory?>(null) }

    if (showAddDialog) {
        AddCategoryDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { name, kind, iconKey, colorHex, budget ->
                onAddCategory(name, kind, iconKey, colorHex, budget)
                showAddDialog = false
            }
        )
    }

    if (editingCategory != null) {
        EditBudgetDialog(
            category = editingCategory!!,
            onDismiss = { editingCategory = null },
            onConfirm = { newBudget ->
                onUpdateCategoryBudget(editingCategory!!.id, newBudget)
                editingCategory = null
            }
        )
    }

    val incomeCategories = remember(summary.categories) {
        summary.categories.filter { it.parsedKind == CategoryKind.INCOME }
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Categorías y Presupuestos", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            text = "Configura límites automáticos para ${Formatters.monthDisplayName(summary.selectedMonthKey)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = { showAddDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("add_category_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Añadir")
                    }
                }
            }

            // Total monthly budget summary
            item {
                val totalBudget = summary.categories
                    .filter { it.parsedKind == CategoryKind.EXPENSE && it.monthlyBudget > 0.0 }
                    .sumOf { it.monthlyBudget }
                val totalRatio = if (totalBudget > 0.0) (summary.monthExpense / totalBudget).toFloat() else 0f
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
                            Text("Presupuesto Mensual Global", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (totalBudget > 0.0) "${(totalRatio * 100).toInt()}%" else "Sin límite",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                                color = when {
                                    totalRatio >= 1f -> FinanceExpenseCoral
                                    totalRatio >= 0.8f -> FinanceWarningAmber
                                    else -> FinanceIncomeGreen
                                }
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { totalRatio.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(6.dp)),
                            color = when {
                                totalRatio >= 1f -> FinanceExpenseCoral
                                totalRatio >= 0.8f -> FinanceWarningAmber
                                else -> FinanceIncomeGreen
                            },
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "${Formatters.currency(summary.monthExpense, currency)} gastado de ${Formatters.currency(totalBudget, currency)} presupuestado",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Text("Categorías de Gasto", style = MaterialTheme.typography.titleLarge)
            }

            items(summary.categoryBreakdowns, key = { it.category.id }) { item ->
                CategoryBudgetCard(
                    breakdown = item,
                    currencyCode = currency,
                    onEditBudget = { editingCategory = item.category },
                    onDelete = if (!item.category.systemDefault) {
                        { onDeleteCategory(item.category.id) }
                    } else null
                )
            }

            if (incomeCategories.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(6.dp))
                    Text("Categorías de Ingreso / Transferencia", style = MaterialTheme.typography.titleLarge)
                }
                items(incomeCategories, key = { it.id }) { cat ->
                    val color = Formatters.parseColor(cat.colorHex)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(color.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Formatters.categoryIcon(cat.iconKey),
                                    contentDescription = cat.name,
                                    tint = color
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(cat.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            if (!cat.systemDefault) {
                                IconButton(onClick = { onDeleteCategory(cat.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Eliminar categoría")
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }
}

@Composable
private fun CategoryBudgetCard(
    breakdown: CategoryBreakdown,
    currencyCode: String,
    onEditBudget: () -> Unit,
    onDelete: (() -> Unit)?
) {
    val cat = breakdown.category
    val accent = Formatters.parseColor(cat.colorHex)
    val ratio = breakdown.budgetRatio ?: 0f
    val progressColor = when {
        cat.monthlyBudget <= 0.0 -> accent
        ratio >= 1f -> FinanceExpenseCoral
        ratio >= 0.8f -> FinanceWarningAmber
        else -> FinanceIncomeGreen
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Formatters.categoryIcon(cat.iconKey),
                        contentDescription = cat.name,
                        tint = accent
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(cat.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = if (cat.monthlyBudget > 0.0) {
                            "${Formatters.currency(breakdown.spent, currencyCode)} / ${Formatters.currency(cat.monthlyBudget, currencyCode)}"
                        } else {
                            "${Formatters.currency(breakdown.spent, currencyCode)} (Sin límite)"
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onEditBudget,
                    modifier = Modifier.testTag("edit_budget_${cat.id}")
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Editar límite")
                }
                if (onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Eliminar categoría")
                    }
                }
            }

            if (cat.monthlyBudget > 0.0) {
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { ratio.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(5.dp)),
                    color = progressColor,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
            }
        }
    }
}

@Composable
private fun AddCategoryDialog(
    onDismiss: () -> Unit,
    onConfirm: (name: String, kind: CategoryKind, iconKey: String, colorHex: String, budget: Double) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf(CategoryKind.EXPENSE) }
    var iconKey by remember { mutableStateOf(FinanceDefaults.categoryIcons.first()) }
    var colorHex by remember { mutableStateOf(FinanceDefaults.categoryPaletteHex.first()) }
    var budgetText by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nueva categoría") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("Nombre (ej. Mascotas, Gimnasio)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_category_name_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = kind == CategoryKind.EXPENSE,
                        onClick = { kind = CategoryKind.EXPENSE },
                        label = { Text("Gasto") }
                    )
                    FilterChip(
                        selected = kind == CategoryKind.INCOME,
                        onClick = { kind = CategoryKind.INCOME },
                        label = { Text("Ingreso") }
                    )
                }
                if (kind == CategoryKind.EXPENSE) {
                    OutlinedTextField(
                        value = budgetText,
                        onValueChange = { budgetText = it },
                        label = { Text("Límite mensual (opcional)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Text("Ícono", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(FinanceDefaults.categoryIcons) { key ->
                        val selected = iconKey == key
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                                .clickable { iconKey = key },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Formatters.categoryIcon(key),
                                contentDescription = key,
                                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                Text("Color", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(FinanceDefaults.categoryPaletteHex) { hex ->
                        val c = Formatters.parseColor(hex)
                        val selected = colorHex == hex
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(c)
                                .then(
                                    if (selected) Modifier.border(2.5.dp, Color.White, CircleShape)
                                    else Modifier
                                )
                                .clickable { colorHex = hex }
                        )
                    }
                }
                if (error != null) {
                    Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.isBlank()) {
                        error = "Escribe un nombre para la categoría."
                    } else {
                        val budget = if (kind == CategoryKind.EXPENSE) {
                            budgetText.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                        } else 0.0
                        onConfirm(name, kind, iconKey, colorHex, budget)
                    }
                },
                modifier = Modifier.testTag("confirm_add_category_button")
            ) { Text("Crear") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun EditBudgetDialog(
    category: ExpenseCategory,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit
) {
    var budgetText by remember(category) {
        mutableStateOf(if (category.monthlyBudget > 0.0) category.monthlyBudget.toString() else "")
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Presupuesto: ${category.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Define el límite automático mensual (0 para quitar el límite).",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = budgetText,
                    onValueChange = { budgetText = it },
                    label = { Text("Límite mensual") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val value = budgetText.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                    onConfirm(value)
                }
            ) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
