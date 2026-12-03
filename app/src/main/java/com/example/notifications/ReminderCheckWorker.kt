package com.example.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.UserPreferencesStore
import com.example.util.Formatters
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import java.util.Calendar

class ReminderCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = UserPreferencesStore(applicationContext)
        val rawJson = prefs.reminderSnapshotJson.first()
        val array = try {
            JSONArray(rawJson)
        } catch (_: Exception) {
            return Result.success()
        }

        val cal = Calendar.getInstance()
        val today = cal.get(Calendar.DAY_OF_MONTH)
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)

        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val id = obj.optString("id")
            val title = obj.optString("title")
            val kind = obj.optString("kind")
            val amount = obj.optDouble("amount", 0.0)
            val dueDay = obj.optInt("dayOfMonth", 1).coerceIn(1, daysInMonth)
            val leadDays = obj.optInt("notifyDaysBefore", 2)
            val currencyCode = obj.optString("currencyCode", "USD")

            val daysRemaining = if (dueDay >= today) {
                dueDay - today
            } else {
                (daysInMonth - today) + dueDay
            }

            if (daysRemaining in 0..leadDays) {
                val prefix = if (kind == "SAVINGS") "Meta de ahorro" else "Recordatorio de pago"
                val whenLabel = if (daysRemaining == 0) "hoy" else "en $daysRemaining días"
                val amountLabel = if (amount > 0.0) " (${Formatters.currency(amount, currencyCode)})" else ""
                ReminderNotificationManager.showReminderNotification(
                    context = applicationContext,
                    reminderId = id,
                    title = "$prefix: $title",
                    body = "Vence $whenLabel (día $dueDay)$amountLabel."
                )
            }
        }
        return Result.success()
    }
}
