package com.example.studentaihelper.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import android.Manifest
import android.content.pm.PackageManager
import com.example.studentaihelper.ui.notices.NoticeDetailActivity
import com.example.studentaihelper.R
import com.example.studentaihelper.MainActivity
import com.example.studentaihelper.data.model.NoticeEntity
import com.example.studentaihelper.settings.Constants
import com.example.studentaihelper.settings.PreferenceManager

class NotificationHelper(private val context: Context) {

    private val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    init {
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val noticeChannel = NotificationChannel(
                Constants.NOTIFICATION_CHANNEL_ID,
                "Institution notices",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifications about new notices from your selected institution."
                enableVibration(true)
            }
            val reminderChannel = NotificationChannel(
                Constants.REMINDER_NOTIFICATION_CHANNEL_ID,
                "Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifications for reminders you set in the app."
                enableVibration(true)
            }
            notificationManager.createNotificationChannels(listOf(noticeChannel, reminderChannel))
        }
    }

    fun showNoticeNotification(notice: NoticeEntity): Boolean {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }

        val intent = Intent(context, NoticeDetailActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(NoticeDetailActivity.EXTRA_NOTICE_ID, notice.id)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            notice.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val summaryOrTitle = when {
            !notice.aiSummary.isNullOrEmpty() -> notice.aiSummary
            else -> notice.title
        }

        val deadlineStr = if (!notice.deadline.isNullOrEmpty()) "\n⏰ Deadline: ${notice.deadline}" else ""

        val bigText = "${notice.title}\n\n$summaryOrTitle$deadlineStr\n\nPublished: ${notice.publishedDate}"
        val institutionName = PreferenceManager(context).institutionName

        val builder = NotificationCompat.Builder(context, Constants.NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("🔔 Latest $institutionName Notice")
            .setContentText(notice.title)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        notificationManager.notify(notice.id.hashCode(), builder.build())
        return true
    }

    fun showReminderNotification(reminderId: Long, title: String): Boolean {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            reminderId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, Constants.REMINDER_NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Reminder")
            .setContentText(title)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        notificationManager.notify(reminderId.hashCode(), notification)
        return true
    }
}
