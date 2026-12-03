package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.BankAccount
import com.example.model.CategoryKind
import com.example.model.ExpenseCategory
import com.example.model.TransactionType
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionFormSheet(
    initialType: TransactionType,
    accounts: List<BankAccount>,
    categories: List<ExpenseCategory>,
    onDismiss: () -> Unit,
    onSubmit: (
        title: String,
        amount: Double,
        type: TransactionType,
        category: ExpenseCategory,
        account: BankAccount,
        destinationAccount: BankAccount?,
        counterparty: String,
        note: String,
        occurredAtMillis: Long
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var type by remember { mutableStateOf(initialType) }
    var title by remember { mutableStateOf("") }
    var counterparty by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var occurredAtMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }

    val availableCategories = remember(categories, type) {
        when (type) {
            TransactionType.INCOME -> categories.filter { it.parsedKind == CategoryKind.INCOME }
                .ifEmpty { categories }
            else -> categories.filter { it.parsedKind == CategoryKind.EXPENSE }
                .ifEmpty { categories }
        }
    }

    var selectedCategory by remember(availableCategories) {
        mutableStateOf(availableCategories.firstOrNull())
    }
    var selectedAccount by remember(accounts) {
        mutableStateOf(accounts.firstOrNull())
    }
    var selectedDestAccount by remember(accounts) {
        mutableStateOf(accounts.getOrNull(1) ?: accounts.firstOrNull())
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = occurredAtMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { occurredAtMillis = it }
                        showDatePicker = false
                    }
                ) { Text("Aceptar") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancelar") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Registrar movimiento",
                style = MaterialTheme.typography.headlineSmall
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val options = listOf(
                    TransactionType.EXPENSE to "Gasto",
                    TransactionType.INCOME to "Ingreso",
                    TransactionType.TRANSFER to "Transferir"
                )
                options.forEachIndexed { idx, (txType, label) ->
                    SegmentedButton(
                        selected = type == txType,
                        onClick = { type = txType },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = options.size)
                    ) {
                        Text(label)
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it; validationError = null },
                label = {
                    Text(
                        when (type) {
                            TransactionType.EXPENSE -> "Concepto (ej. Almuerzo, Uber)"
                            TransactionType.INCOME -> "Origen (ej. Transferencia recibida, Nómina)"
                            TransactionType.TRANSFER -> "Descripción (ej. Traspaso a ahorros)"
                        }
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tx_title_input")
            )

            if (type != TransactionType.TRANSFER) {
                OutlinedTextField(
                    value = counterparty,
                    onValueChange = { counterparty = it },
                    label = {
                        Text(
                            if (type == TransactionType.INCOME) {
                                "Quién te deposita (ej. Juan Pérez, Empresa)"
                            } else {
                                "Comercio o destinatario (opcional)"
                            }
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tx_counterparty_input")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; validationError = null },
                    label = { Text("Monto") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tx_amount_input")
                )
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(56.dp)
                ) {
                    Icon(Icons.Rounded.CalendarToday, contentDescription = "Fecha", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(Formatters.shortDate(occurredAtMillis))
                }
            }

            Text(
                text = if (type == TransactionType.TRANSFER) "Cuenta origen" else "Cuenta",
                style = MaterialTheme.typography.labelLarge
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(accounts, key = { it.id }) { acc ->
                    FilterChip(
                        selected = selectedAccount?.id == acc.id,
                        onClick = { selectedAccount = acc },
                        label = { Text(acc.name) }
                    )
                }
            }

            if (type == TransactionType.TRANSFER) {
                Text("Cuenta destino", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(accounts, key = { it.id }) { acc ->
                        FilterChip(
                            selected = selectedDestAccount?.id == acc.id,
                            onClick = { selectedDestAccount = acc },
                            label = { Text(acc.name) }
                        )
                    }
                }
            }

            Text("Categoría", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(availableCategories, key = { it.id }) { cat ->
                    val isSelected = selectedCategory?.id == cat.id
                    val color = Formatters.parseColor(cat.colorHex)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (isSelected) color.copy(alpha = 0.25f)
                                else MaterialTheme.colorScheme.surfaceContainer
                            )
                            .clickable { selectedCategory = cat }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(color.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Formatters.categoryIcon(cat.iconKey),
                                    contentDescription = cat.name,
                                    tint = color,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(cat.name, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Nota opcional") },
                maxLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (validationError != null) {
                Text(
                    text = validationError ?: "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    val amount = amountText.replace(",", ".").toDoubleOrNull()
                    val cat = selectedCategory
                    val acc = selectedAccount
                    val dest = if (type == TransactionType.TRANSFER) selectedDestAccount else null

                    when {
                        title.isBlank() -> validationError = "Escribe un concepto."
                        amount == null || amount <= 0.0 -> validationError = "Ingresa un monto mayor a 0."
                        acc == null -> validationError = "Debes tener al menos una cuenta vinculada."
                        cat == null -> validationError = "Selecciona una categoría."
                        type == TransactionType.TRANSFER && (dest == null || dest.id == acc.id) -> {
                            validationError = "Selecciona una cuenta destino diferente a la origen."
                        }
                        else -> {
                            onSubmit(title, amount, type, cat, acc, dest, counterparty, note, occurredAtMillis)
                        }
                    }
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("tx_submit_button")
            ) {
                Text("Guardar y balancear cuentas", style = MaterialTheme.typography.titleMedium)
            }

            Spacer(Modifier.height(14.dp))
        }
    }
}
