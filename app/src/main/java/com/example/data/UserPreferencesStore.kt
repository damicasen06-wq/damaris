package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.ThemePreference
import com.example.model.TransactionType
import com.example.util.ParsedBankNotification
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.userPrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "cuentas_claras_prefs")

class UserPreferencesStore(private val context: Context) {

    private object Keys {
        val THEME_PREFERENCE = stringPreferencesKey("theme_preference")
        val BIOMETRIC_LOCK = booleanPreferencesKey("biometric_lock_enabled")
        val BUDGET_ALERTS = booleanPreferencesKey("budget_alerts_enabled")
        val REMINDER_SNAPSHOT_JSON = stringPreferencesKey("reminder_snapshot_json")
        val BANK_SYNC_ENABLED = booleanPreferencesKey("bank_notif_sync_enabled")
        val BANK_SYNC_AUTO_RECORD = booleanPreferencesKey("bank_notif_auto_record")
        val BANK_SYNC_ACCOUNT_ID = stringPreferencesKey("bank_sync_target_account_id")
        val PENDING_BANK_EVENTS_JSON = stringPreferencesKey("pending_bank_events_json")
        val SEEN_BANK_NOTIF_IDS_JSON = stringPreferencesKey("seen_bank_notif_ids_json")
    }

    val themePreference: Flow<ThemePreference> = context.userPrefsDataStore.data.map { prefs ->
        val raw = prefs[Keys.THEME_PREFERENCE] ?: ThemePreference.DARK.name
        ThemePreference.entries.firstOrNull { it.name == raw } ?: ThemePreference.DARK
    }

    val biometricLockEnabled: Flow<Boolean> = context.userPrefsDataStore.data.map { prefs ->
        prefs[Keys.BIOMETRIC_LOCK] ?: false
    }

    val budgetAlertsEnabled: Flow<Boolean> = context.userPrefsDataStore.data.map { prefs ->
        prefs[Keys.BUDGET_ALERTS] ?: true
    }

    val reminderSnapshotJson: Flow<String> = context.userPrefsDataStore.data.map { prefs ->
        prefs[Keys.REMINDER_SNAPSHOT_JSON] ?: "[]"
    }

    val bankNotificationSyncEnabled: Flow<Boolean> = context.userPrefsDataStore.data.map { prefs ->
        prefs[Keys.BANK_SYNC_ENABLED] ?: true
    }

    val bankNotificationAutoRecord: Flow<Boolean> = context.userPrefsDataStore.data.map { prefs ->
        prefs[Keys.BANK_SYNC_AUTO_RECORD] ?: true
    }

    val bankSyncTargetAccountId: Flow<String> = context.userPrefsDataStore.data.map { prefs ->
        prefs[Keys.BANK_SYNC_ACCOUNT_ID] ?: ""
    }

    val pendingBankNotifications: Flow<List<ParsedBankNotification>> = context.userPrefsDataStore.data.map { prefs ->
        val raw = prefs[Keys.PENDING_BANK_EVENTS_JSON] ?: "[]"
        parsePendingList(raw)
    }

    suspend fun setThemePreference(pref: ThemePreference) {
        context.userPrefsDataStore.edit { it[Keys.THEME_PREFERENCE] = pref.name }
    }

    suspend fun setBiometricLockEnabled(enabled: Boolean) {
        context.userPrefsDataStore.edit { it[Keys.BIOMETRIC_LOCK] = enabled }
    }

    suspend fun setBudgetAlertsEnabled(enabled: Boolean) {
        context.userPrefsDataStore.edit { it[Keys.BUDGET_ALERTS] = enabled }
    }

    suspend fun saveReminderSnapshot(json: String) {
        context.userPrefsDataStore.edit { it[Keys.REMINDER_SNAPSHOT_JSON] = json }
    }

    suspend fun setBankNotificationSyncEnabled(enabled: Boolean) {
        context.userPrefsDataStore.edit { it[Keys.BANK_SYNC_ENABLED] = enabled }
    }

    suspend fun setBankNotificationAutoRecord(auto: Boolean) {
        context.userPrefsDataStore.edit { it[Keys.BANK_SYNC_AUTO_RECORD] = auto }
    }

    suspend fun setBankSyncTargetAccountId(accountId: String) {
        context.userPrefsDataStore.edit { it[Keys.BANK_SYNC_ACCOUNT_ID] = accountId }
    }

    suspend fun wasNotificationSeen(id: String): Boolean {
        val raw = context.userPrefsDataStore.data.first()[Keys.SEEN_BANK_NOTIF_IDS_JSON] ?: "[]"
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).any { arr.optString(it) == id }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun markNotificationSeen(id: String) {
        context.userPrefsDataStore.edit { prefs ->
            val current = try {
                JSONArray(prefs[Keys.SEEN_BANK_NOTIF_IDS_JSON] ?: "[]")
            } catch (_: Exception) {
                JSONArray()
            }
            val list = (0 until current.length()).map { current.optString(it) }.toMutableList()
            if (!list.contains(id)) list.add(id)
            val trimmed = list.takeLast(60)
            prefs[Keys.SEEN_BANK_NOTIF_IDS_JSON] = JSONArray(trimmed).toString()
        }
    }

    suspend fun enqueuePendingBankNotification(item: ParsedBankNotification) {
        context.userPrefsDataStore.edit { prefs ->
            val current = parsePendingList(prefs[Keys.PENDING_BANK_EVENTS_JSON] ?: "[]")
                .filterNot { it.id == item.id }
                .toMutableList()
            current.add(0, item)
            prefs[Keys.PENDING_BANK_EVENTS_JSON] = serializePendingList(current.take(25))
        }
    }

    suspend fun removePendingBankNotification(id: String) {
        context.userPrefsDataStore.edit { prefs ->
            val current = parsePendingList(prefs[Keys.PENDING_BANK_EVENTS_JSON] ?: "[]")
                .filterNot { it.id == id }
            prefs[Keys.PENDING_BANK_EVENTS_JSON] = serializePendingList(current)
        }
    }

    private fun parsePendingList(raw: String): List<ParsedBankNotification> {
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                ParsedBankNotification(
                    id = obj.optString("id"),
                    bankLabel = obj.optString("bankLabel"),
                    title = obj.optString("title"),
                    counterparty = obj.optString("counterparty"),
                    amount = obj.optDouble("amount", 0.0),
                    type = TransactionType.fromRaw(obj.optString("type")),
                    occurredAtMillis = obj.optLong("occurredAtMillis", System.currentTimeMillis()),
                    rawText = obj.optString("rawText")
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun serializePendingList(list: List<ParsedBankNotification>): String {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("bankLabel", item.bankLabel)
                    put("title", item.title)
                    put("counterparty", item.counterparty)
                    put("amount", item.amount)
                    put("type", item.type.name)
                    put("occurredAtMillis", item.occurredAtMillis)
                    put("rawText", item.rawText)
                }
            )
        }
        return arr.toString()
    }
}
