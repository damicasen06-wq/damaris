package com.example

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import com.example.notifications.ReminderNotificationManager
import com.example.ui.CuentasClarasApp

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ReminderNotificationManager.ensureChannels(applicationContext)
        ReminderNotificationManager.scheduleDailyReminderWorker(applicationContext)
        setContent {
            CuentasClarasApp()
        }
    }
}
