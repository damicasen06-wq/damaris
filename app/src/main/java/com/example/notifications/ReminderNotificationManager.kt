package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.MainActivity
import com.example.R
import com.example.util.Formatters
import java.util.concurrent.TimeUnit

object ReminderNotificationManager {
    const val CHANNEL_BUDGETS = "cuentas_claras_budgets"
    const val CHANNEL_REMINDERS = "cuentas_claras_reminders"
    private const val WORK_NAME = "cuentas_claras_daily_reminder_check"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val budgetChannel = NotificationChannel(
                CHANNEL_BUDGETS,
                context.getString(R.string.notification_channel_budgets),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alertas cuando tus gastos se acercan o superan el límite mensual"
            }
            val reminderChannel = NotificationChannel(
                CHANNEL_REMINDERS,
                context.getString(R.string.notification_channel_reminders),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Recordatorios de pagos mensuales y metas de ahorro"
            }
            manager.createNotificationChannel(budgetChannel)
            manager.createNotificationChannel(reminderChannel)
        }
    }

    fun scheduleDailyReminderWorker(context: Context) {
        val request = PeriodicWorkRequestBuilder<ReminderCheckWorker>(24, TimeUnit.HOURS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showBudgetAlert(
        context: Context,
        categoryName: String,
        spent: Double,
        budget: Double,
        currencyCode: String
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        val pct = ((spent / budget) * 100).toInt()
        val title = if (spent >= budget) {
            "Presupuesto superado en $categoryName"
        } else {
            "Alerta de presupuesto en $categoryName ($pct%)"
        }
        val body = "Llevas ${Formatters.currency(spent, currencyCode)} de ${Formatters.currency(budget, currencyCode)} este mes."

        postNotification(
            context = context,
            channelId = CHANNEL_BUDGETS,
            notificationId = ("budget_$categoryName").hashCode(),
            title = title,
            body = body
        )
    }

    fun showReminderNotification(
        context: Context,
        reminderId: String,
        title: String,
        body: String
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        postNotification(
            context = context,
            channelId = CHANNEL_REMINDERS,
            notificationId = ("rem_$reminderId").hashCode(),
            title = title,
            body = body
        )
    }

    private fun postNotification(
        context: Context,
        channelId: String,
        notificationId: Int,
        title: String,
        body: String
    ) {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (_: SecurityException) {
        }
    }
}
