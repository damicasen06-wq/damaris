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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.AccountType
import com.example.model.BankAccount
import com.example.model.FinanceDefaults
import com.example.model.PaymentReminder
import com.example.model.ReminderKind
import com.example.model.ThemePreference
import com.example.ui.theme.FinanceExpenseCoral
import com.example.ui.theme.MonoFontFamily
import com.example.util.Formatters
import com.example.viewmodel.DashboardSummary

@Composable
fun AccountsAndSecurityScreen(
    summary: DashboardSummary,
    themePreference: ThemePreference,
    biometricLockEnabled: Boolean,
    biometricAvailable: Boolean,
    budgetAlertsEnabled: Boolean,
    hasNotificationPermission: Boolean,
    bankNotificationListenerGranted: Boolean,
    bankNotificationSyncEnabled: Boolean,
    bankNotificationAutoRecord: Boolean,
    bankSyncTargetAccountId: String,
    onRequestNotificationPermission: () -> Unit,
    onOpenNotificationListenerSettings: () -> Unit,
    onToggleBankNotificationSync: (Boolean) -> Unit,
    onToggleBankNotificationAutoRecord: (Boolean) -> Unit,
    onSelectBankSyncTargetAccount: (String) -> Unit,
    onSetThemePreference: (ThemePreference) -> Unit,
    onToggleBiometricLock: (Boolean) -> Unit,
    onToggleBudgetAlerts: (Boolean) -> Unit,
    onAddAccount: (name: String, institution: String, type: AccountType, lastFour: String, balance: Double, colorHex: String) -> Unit,
    onDeleteAccount: (String) -> Unit,
    onOpenCsvImportForAccount: (BankAccount) -> Unit,
    onAddReminder: (title: String, kind: ReminderKind, amount: Double, dayOfMonth: Int, categoryName: String, leadDays: Int) -> Unit,
    onToggleReminder: (String, Boolean) -> Unit,
    onDeleteReminder: (String) -> Unit,
    onTestNotification: () -> Unit,
    onUpdateProfilePrefs: (currencyCode: String, savingsGoal: Double) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currency = summary.profile?.currencyCode ?: "USD"
    var showAddAccount by remember { mutableStateOf(false) }
    var showAddReminder by remember { mutableStateOf(false) }
    var showPrefsDialog by remember { mutableStateOf(false) }

    if (showAddAccount) {
        AddAccountDialog(
            onDismiss = { showAddAccount = false },
            onConfirm = { name, inst, type, lastFour, bal, hex ->
                onAddAccount(name, inst, type, lastFour, bal, hex)
                showAddAccount = false
            }
        )
    }

    if (showAddReminder) {
        AddReminderDialog(
            onDismiss = { showAddReminder = false },
            onConfirm = { title, kind, amount, day, cat, lead ->
                onAddReminder(title, kind, amount, day, cat, lead)
                showAddReminder = false
            }
        )
    }

    if (showPrefsDialog) {
        ProfilePrefsDialog(
            currentCurrency = currency,
            currentGoal = summary.profile?.monthlySavingsGoal ?: 300.0,
            onDismiss = { showPrefsDialog = false },
            onConfirm = { curr, goal ->
                onUpdateProfilePrefs(curr, goal)
                showPrefsDialog = false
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
                Text("Cuentas, Avisos y Seguridad", style = MaterialTheme.typography.headlineMedium)
            }

            // Bank Accounts & CSV Sync Section
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Cuentas Bancarias", style = MaterialTheme.typography.titleLarge)
                    Button(
                        onClick = { showAddAccount = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("add_account_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Añadir cuenta")
                    }
                }
            }

            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.Sync,
                                contentDescription = "Sincronización bancaria automática",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Sincronización bancaria en tiempo real",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = if (bankNotificationListenerGranted) {
                                        "Acceso activo: detectando depósitos y cobros bancarios"
                                    } else {
                                        "Activa el acceso a notificaciones para anotar quién te deposita y cuánto"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (bankNotificationListenerGranted) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }

                        if (!bankNotificationListenerGranted) {
                            Button(
                                onClick = onOpenNotificationListenerSettings,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("enable_bank_notif_access_button")
                            ) {
                                Text("Activar lectura de avisos bancarios")
                            }
                        } else {
                            OutlinedButton(
                                onClick = onOpenNotificationListenerSettings,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Ajustes de acceso a notificaciones")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Detectar transferencias y depósitos", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Lee alertas de apps bancarias (BBVA, Santander, Nu, Mercado Pago, Nequi, etc.) sin pedir contraseñas",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = bankNotificationSyncEnabled,
                                onCheckedChange = onToggleBankNotificationSync,
                                modifier = Modifier.testTag("bank_notif_sync_switch")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Registrar automáticamente", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Si está desactivado, los depósitos aparecerán en Inicio para confirmar con 1 toque",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = bankNotificationAutoRecord,
                                onCheckedChange = onToggleBankNotificationAutoRecord,
                                enabled = bankNotificationSyncEnabled,
                                modifier = Modifier.testTag("bank_notif_auto_switch")
                            )
                        }

                        if (summary.accounts.isNotEmpty()) {
                            Text("Cuenta destino por defecto", style = MaterialTheme.typography.labelLarge)
                            val activeAccId = bankSyncTargetAccountId.ifBlank { summary.accounts.first().id }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(summary.accounts, key = { "sync_${it.id}" }) { acc ->
                                    FilterChip(
                                        selected = activeAccId == acc.id,
                                        onClick = { onSelectBankSyncTargetAccount(acc.id) },
                                        label = { Text(acc.name) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Security,
                            contentDescription = "Privacidad bancaria",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Privacidad total y extractos CSV", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Tus cuentas y saldos se sincronizan en tiempo real bajo tu cuenta Google. También puedes importar extractos CSV sin compartir credenciales.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            items(summary.accounts, key = { it.id }) { acc ->
                val accent = Formatters.parseColor(acc.colorHex)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Formatters.accountIcon(acc.parsedType),
                                    contentDescription = acc.name,
                                    tint = accent
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(acc.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = buildString {
                                        append(acc.institution.ifBlank { acc.parsedType.labelEs })
                                        if (acc.lastFour.isNotBlank()) append(" ••${acc.lastFour}")
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = Formatters.currency(acc.balance, currency),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                                color = if (acc.balance >= 0) MaterialTheme.colorScheme.onSurface else FinanceExpenseCoral
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { onOpenCsvImportForAccount(acc) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("import_csv_${acc.id}")
                            ) {
                                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Importar extracto CSV")
                            }
                            if (summary.accounts.size > 1) {
                                IconButton(onClick = { onDeleteAccount(acc.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Eliminar cuenta")
                                }
                            }
                        }
                    }
                }
            }

            // Monthly Payment & Savings Reminders
            item {
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Recordatorios Mensuales", style = MaterialTheme.typography.titleLarge)
                    Button(
                        onClick = { showAddReminder = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("add_reminder_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Nuevo aviso")
                    }
                }
            }

            if (!hasNotificationPermission) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Activa las notificaciones", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Permite recibir alertas de presupuestos y pagos mensuales.",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(onClick = onRequestNotificationPermission) {
                                Text("Permitir")
                            }
                        }
                    }
                }
            }

            items(summary.reminders, key = { it.id }) { rem ->
                ReminderCard(
                    reminder = rem,
                    currencyCode = currency,
                    onToggle = { enabled -> onToggleReminder(rem.id, enabled) },
                    onDelete = { onDeleteReminder(rem.id) }
                )
            }

            item {
                OutlinedButton(
                    onClick = onTestNotification,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Enviar notificación de prueba")
                }
            }

            // Preferences, Theme & Biometric Security
            item {
                Spacer(Modifier.height(4.dp))
                Text("Apariencia y Seguridad", style = MaterialTheme.typography.titleLarge)
            }

            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text("Modo de tema", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                ThemePreference.DARK to "Oscuro",
                                ThemePreference.LIGHT to "Claro",
                                ThemePreference.SYSTEM to "Sistema"
                            ).forEach { (pref, label) ->
                                FilterChip(
                                    selected = themePreference == pref,
                                    onClick = { onSetThemePreference(pref) },
                                    label = { Text(label) }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text("Bloqueo biométrico", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = if (biometricAvailable) {
                                            "Solicitar huella, rostro o PIN al abrir la app"
                                        } else {
                                            "Configura un PIN o huella en los ajustes del teléfono"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = biometricLockEnabled,
                                onCheckedChange = onToggleBiometricLock,
                                enabled = biometricAvailable,
                                modifier = Modifier.testTag("biometric_lock_switch")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Alertas automáticas de presupuesto", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Notificar al superar el 80% o 100% de una categoría",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = budgetAlertsEnabled,
                                onCheckedChange = onToggleBudgetAlerts,
                                modifier = Modifier.testTag("budget_alerts_switch")
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showPrefsDialog = true }
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Moneda y meta de ahorro", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "$currency • Meta mensual: ${Formatters.currency(summary.profile?.monthlySavingsGoal ?: 0.0, currency)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text("Editar", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = onSignOut,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = FinanceExpenseCoral)
                    Spacer(Modifier.width(8.dp))
                    Text("Cerrar sesión de Google", color = FinanceExpenseCoral)
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }
}

@Composable
private fun ReminderCard(
    reminder: PaymentReminder,
    currencyCode: String,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(reminder.title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "${reminder.parsedKind.labelEs} • Día ${reminder.dayOfMonth} (${reminder.notifyDaysBefore}d antes)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (reminder.amount > 0.0) {
                    Text(
                        text = Formatters.currency(reminder.amount, currencyCode),
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Switch(checked = reminder.enabled, onCheckedChange = onToggle)
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Eliminar recordatorio")
            }
        }
    }
}

@Composable
private fun AddAccountDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, AccountType, String, Double, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var institution by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(AccountType.CHECKING) }
    var lastFour by remember { mutableStateOf("") }
    var balanceText by remember { mutableStateOf("0") }
    var colorHex by remember { mutableStateOf(FinanceDefaults.categoryPaletteHex.first()) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nueva cuenta") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("Nombre (ej. Nómina BBVA)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = institution,
                    onValueChange = { institution = it },
                    label = { Text("Banco / Institución") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(AccountType.entries) { accType ->
                        FilterChip(
                            selected = type == accType,
                            onClick = { type = accType },
                            label = { Text(accType.labelEs) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = lastFour,
                        onValueChange = { lastFour = it.filter { ch -> ch.isDigit() }.take(4) },
                        label = { Text("Últ. 4") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = balanceText,
                        onValueChange = { balanceText = it },
                        label = { Text("Saldo inicial") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1.6f)
                    )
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
                        error = "Escribe un nombre para la cuenta."
                    } else {
                        val bal = balanceText.replace(",", ".").toDoubleOrNull() ?: 0.0
                        onConfirm(name, institution, type, lastFour, bal, colorHex)
                    }
                }
            ) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun AddReminderDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, ReminderKind, Double, Int, String, Int) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf(ReminderKind.PAYMENT) }
    var amountText by remember { mutableStateOf("") }
    var dayText by remember { mutableStateOf("1") }
    var leadText by remember { mutableStateOf("2") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nuevo recordatorio") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; error = null },
                    label = { Text("Título (ej. Renta, Ahorro mensual)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = kind == ReminderKind.PAYMENT,
                        onClick = { kind = ReminderKind.PAYMENT },
                        label = { Text("Pago mensual") }
                    )
                    FilterChip(
                        selected = kind == ReminderKind.SAVINGS,
                        onClick = { kind = ReminderKind.SAVINGS },
                        label = { Text("Ahorro") }
                    )
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Monto estimado") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dayText,
                        onValueChange = { dayText = it.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text("Día (1-31)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = leadText,
                        onValueChange = { leadText = it.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text("Días antes") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (error != null) {
                    Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val day = dayText.toIntOrNull()?.coerceIn(1, 31) ?: 1
                    val lead = leadText.toIntOrNull()?.coerceIn(0, 14) ?: 2
                    val amt = amountText.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                    if (title.isBlank()) {
                        error = "Escribe un título."
                    } else {
                        onConfirm(title, kind, amt, day, "", lead)
                    }
                }
            ) { Text("Programar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun ProfilePrefsDialog(
    currentCurrency: String,
    currentGoal: Double,
    onDismiss: () -> Unit,
    onConfirm: (String, Double) -> Unit
) {
    var currency by remember { mutableStateOf(currentCurrency) }
    var goalText by remember { mutableStateOf(currentGoal.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Moneda y meta mensual") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("USD", "MXN", "EUR", "COP", "ARS", "PEN")) { code ->
                        FilterChip(
                            selected = currency == code,
                            onClick = { currency = code },
                            label = { Text(code) }
                        )
                    }
                }
                OutlinedTextField(
                    value = goalText,
                    onValueChange = { goalText = it },
                    label = { Text("Meta de ahorro mensual") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val goal = goalText.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                    onConfirm(currency, goal)
                }
            ) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
