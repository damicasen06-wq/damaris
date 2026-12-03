package com.example.notifications

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.example.data.FinanceRepository
import com.example.data.UserPreferencesStore
import com.example.model.CategoryKind
import com.example.model.TransactionSource
import com.example.model.TransactionType
import com.example.util.BankNotificationParser
import com.example.util.Formatters
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BankNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (sbn.packageName == packageName) return
        val notification = sbn.notification ?: return
        if ((notification.flags and Notification.FLAG_ONGOING_EVENT) != 0) return

        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        val text = bigText ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        if (text.isBlank()) return

        val parsed = BankNotificationParser.parse(
            packageName = sbn.packageName,
            title = title,
            text = text,
            timestampMillis = sbn.postTime
        ) ?: return

        serviceScope.launch {
            try {
                val prefs = UserPreferencesStore(applicationContext)
                if (!prefs.bankNotificationSyncEnabled.first()) return@launch
                if (prefs.wasNotificationSeen(parsed.id)) return@launch
                prefs.markNotificationSeen(parsed.id)

                val autoRecord = prefs.bankNotificationAutoRecord.first()
                val targetAccountId = prefs.bankSyncTargetAccountId.first()
                val currentUser = Firebase.auth.currentUser

                if (autoRecord && currentUser != null) {
                    val repo = FinanceRepository(applicationContext)
                    val accounts = repo.observeAccounts(currentUser.uid).first()
                    val categories = repo.observeCategories(currentUser.uid).first()
                    val profile = repo.observeProfile(currentUser.uid).first()
                    val account = accounts.firstOrNull { it.id == targetAccountId } ?: accounts.firstOrNull()
                    val category = if (parsed.type == TransactionType.INCOME) {
                        categories.firstOrNull { it.parsedKind == CategoryKind.INCOME } ?: categories.firstOrNull()
                    } else {
                        categories.firstOrNull { it.parsedKind == CategoryKind.EXPENSE } ?: categories.firstOrNull()
                    }

                    if (account != null && category != null) {
                        val res = repo.addTransaction(
                            title = parsed.title,
                            amount = parsed.amount,
                            type = parsed.type,
                            category = category,
                            account = account,
                            counterparty = parsed.counterparty,
                            note = "Sincronizado automáticamente desde ${parsed.bankLabel}",
                            occurredAtMillis = parsed.occurredAtMillis,
                            source = TransactionSource.BANK_NOTIFICATION
                        )
                        if (res.isSuccess) {
                            val currency = profile?.currencyCode ?: "USD"
                            val formatted = Formatters.currency(parsed.amount, currency)
                            val body = if (parsed.counterparty.isNotBlank()) {
                                "${parsed.title} ($formatted) registrado en ${account.name}."
                            } else {
                                "Movimiento de $formatted registrado en ${account.name}."
                            }
                            ReminderNotificationManager.showReminderNotification(
                                context = applicationContext,
                                reminderId = parsed.id,
                                title = "Sincronización bancaria",
                                body = body
                            )
                            return@launch
                        }
                    }
                }

                prefs.enqueuePendingBankNotification(parsed)
            } catch (e: Exception) {
                Log.w(TAG, "Error processing bank notification: ${e.message}")
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    companion object {
        private const val TAG = "BankNotifListener"

        fun isPermissionGranted(context: Context): Boolean {
            val cn = ComponentName(context, BankNotificationListenerService::class.java)
            val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
                ?: return false
            return flat.split(":").any { it.equals(cn.flattenToString(), ignoreCase = true) || it.contains(context.packageName) }
        }
    }
}
