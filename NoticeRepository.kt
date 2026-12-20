package com.example.studentaihelper.data.repository

import android.content.Context
import androidx.lifecycle.LiveData
import com.example.studentaihelper.ai.FreeAIService
import com.example.studentaihelper.ai.NoticeAiProcessor
import com.example.studentaihelper.room.AppDatabase
import com.example.studentaihelper.room.NoticeLocalDataSource
import com.example.studentaihelper.data.model.NoticeEntity
import com.example.studentaihelper.network.BUBTNoticeService
import com.example.studentaihelper.utils.NoticeDateParser
import com.example.studentaihelper.settings.PreferenceManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class NoticeRepository(context: Context) {

    private val appContext = context.applicationContext
    private val preferences = PreferenceManager(appContext)
    private val noticeService = BUBTNoticeService()
    private val localDataSource = NoticeLocalDataSource(
        AppDatabase.getDatabase(appContext).noticeDao()
    )
    private val synchronizer = NoticeSynchronizer(
        context = appContext,
        localDataSource = localDataSource,
        noticeService = noticeService,
        preferences = preferences,
        aiProcessor = NoticeAiProcessor(FreeAIService(preferences.apiKey), preferences)
    )

    val allNotices: LiveData<List<NoticeEntity>> = localDataSource.getAllNoticesLiveData()

    fun getNoticeByIdLiveData(id: String): LiveData<NoticeEntity?> {
        return localDataSource.getNoticeByIdLiveData(id)
    }

    suspend fun getNoticeById(id: String): NoticeEntity? {
        return localDataSource.getNoticeById(id)
    }

    suspend fun getLatestNotice(): NoticeEntity? {
        return localDataSource.getAllNoticesList().maxWithOrNull(
            compareBy<NoticeEntity> {
                NoticeDateParser.parse(it.publishedDate) ?: it.firstDetectedAt
            }.thenBy { it.firstDetectedAt }
        )
    }

    suspend fun fetchNoticeDetails(notice: NoticeEntity): Result<NoticeEntity> {
        val detailsResult = noticeService.fetchNoticeDetails(notice.noticeUrl)
        if (detailsResult.isFailure) {
            return Result.failure(
                detailsResult.exceptionOrNull()
                    ?: IllegalStateException("Unable to fetch notice details.")
            )
        }

        val (content, attachmentUrl) = detailsResult.getOrThrow()
        val updatedNotice = notice.copy(
            content = content.ifBlank { notice.content },
            attachmentUrl = attachmentUrl ?: notice.attachmentUrl
        )
        localDataSource.updateNotice(updatedNotice)
        return Result.success(updatedNotice)
    }

    suspend fun markAsNotified(id: String) {
        localDataSource.markAsNotified(id)
    }

    suspend fun getUnnotifiedNotices(): List<NoticeEntity> {
        return localDataSource.getUnnotifiedNotices()
    }

    suspend fun syncNotices(
        maxPages: Int = 5,
        notifyNewNotices: Boolean = true
    ): Result<List<NoticeEntity>> {
        return syncLock.withLock {
            synchronizer.syncNotices(maxPages, notifyNewNotices)
        }
    }

    suspend fun insertSimulatedNotice(notice: NoticeEntity) {
        withContext(Dispatchers.IO) {
            localDataSource.insertNotice(notice)
        }
    }

    suspend fun clearAll() {
        syncLock.withLock {
            withContext(Dispatchers.IO) {
                localDataSource.deleteAll()
            }
        }
    }

    private companion object {
        val syncLock = Mutex()
    }
}
