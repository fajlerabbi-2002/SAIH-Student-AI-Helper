package com.example.studentaihelper.notification

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.studentaihelper.data.repository.NoticeRepository
import com.example.studentaihelper.settings.Constants
import com.example.studentaihelper.settings.PreferenceManager
import android.util.Log
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

class NoticeNotificationWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    private val repository = NoticeRepository(context)
    private val notificationHelper = NotificationHelper(context)
    private val prefManager = PreferenceManager(context)

    override suspend fun doWork(): Result {
        return try {
            val result = repository.syncNotices()
            if (result.isSuccess) {
                if (prefManager.isNotificationsEnabled) {
                    repository.getLatestNotice()?.let(notificationHelper::showNoticeNotification)
                }
                Result.success()
            } else {
                Result.retry()
            }
        } catch (error: CancellationException) {
            throw error
        } catch (e: Exception) {
            Log.e(TAG, "Failed to check notices and show the latest notice.", e)
            Result.retry()
        }
    }

    companion object {
        private const val TAG = "NoticeNotificationWorker"

        fun schedulePeriodicWork(context: Context, intervalMinutes: Long = 15) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val workRequest = PeriodicWorkRequestBuilder<NoticeNotificationWorker>(
                intervalMinutes, TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                Constants.WORK_TAG_NOTICE_CHECK,
                ExistingPeriodicWorkPolicy.UPDATE,
                workRequest
            )
        }

        fun cancelWork(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(Constants.WORK_TAG_NOTICE_CHECK)
            WorkManager.getInstance(context).cancelUniqueWork(Constants.WORK_TAG_NOTICE_CHECK_NOW)
        }

        fun scheduleImmediateWork(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = androidx.work.OneTimeWorkRequestBuilder<NoticeNotificationWorker>()
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                Constants.WORK_TAG_NOTICE_CHECK_NOW,
                androidx.work.ExistingWorkPolicy.KEEP,
                request
            )
        }
    }
}
