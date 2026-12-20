package com.example.studentaihelper

import android.app.Application
import com.example.studentaihelper.notification.NoticeNotificationWorker
import com.example.studentaihelper.settings.PreferenceManager

class SaihApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        val prefManager = PreferenceManager(this)
        if (prefManager.isNotificationsEnabled) {
            NoticeNotificationWorker.schedulePeriodicWork(this, prefManager.checkIntervalMinutes.toLong())
        } else {
            NoticeNotificationWorker.cancelWork(this)
        }
    }
}
