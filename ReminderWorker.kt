package com.example.studentaihelper.notification

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.studentaihelper.room.AppDatabase

class ReminderWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        val reminderId = inputData.getLong(KEY_REMINDER_ID, INVALID_REMINDER_ID)
        if (reminderId == INVALID_REMINDER_ID) {
            return Result.failure()
        }

        val reminderDao = AppDatabase.getDatabase(applicationContext).reminderDao()
        val reminder = reminderDao.getReminderById(reminderId) ?: return Result.success()
        return if (NotificationHelper(applicationContext)
                .showReminderNotification(reminder.id, reminder.title)
        ) {
            reminderDao.delete(reminder.id)
            Result.success()
        } else {
            Result.retry()
        }
    }

    companion object {
        const val KEY_REMINDER_ID = "reminder_id"
        const val INVALID_REMINDER_ID = -1L
    }
}
