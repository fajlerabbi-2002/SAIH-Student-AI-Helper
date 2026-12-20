package com.example.studentaihelper.data.repository

import android.content.Context
import com.example.studentaihelper.ai.NoticeAiProcessor
import com.example.studentaihelper.room.NoticeLocalDataSource
import com.example.studentaihelper.data.model.AiStatus
import com.example.studentaihelper.data.model.NoticeEntity
import com.example.studentaihelper.network.BUBTNoticeParser
import com.example.studentaihelper.network.BUBTNoticeService
import com.example.studentaihelper.utils.ImportanceAnalyzer
import com.example.studentaihelper.utils.NetworkUtils
import com.example.studentaihelper.settings.PreferenceManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class NoticeSynchronizer(
    context: Context,
    private val localDataSource: NoticeLocalDataSource,
    private val noticeService: BUBTNoticeService,
    private val preferences: PreferenceManager,
    private val aiProcessor: NoticeAiProcessor
) {

    private val appContext = context.applicationContext

    suspend fun syncNotices(
        maxPages: Int = 5,
        notifyNewNotices: Boolean = true
    ): Result<List<NoticeEntity>> = withContext(Dispatchers.IO) {
        if (!NetworkUtils.isInternetAvailable(appContext)) {
            return@withContext Result.failure(Exception("Internet connection is unavailable. We will check for new notices when the connection is available."))
        }

        val isFirstRun = preferences.isFirstRun
        val newNoticesToNotify = mutableListOf<NoticeEntity>()
        val fetchResult = noticeService.fetchNoticeBoard(
            noticeBoardUrl = preferences.noticeBoardUrl,
            maxPages = maxPages
        ) { pageNotices ->
            val now = System.currentTimeMillis()
            val entities = pageNotices.map { netNotice ->
                val noticeId = netNotice.noticeUrl.ifBlank {
                    "notice_${BUBTNoticeParser.generateHash(netNotice.title + netNotice.publishedDate)}"
                }
                NoticeEntity(
                    id = noticeId,
                    noticeUrl = netNotice.noticeUrl,
                    title = netNotice.title,
                    publishedDate = netNotice.publishedDate,
                    category = netNotice.category,
                    content = netNotice.content,
                    attachmentUrl = netNotice.attachmentUrl,
                    deadline = ImportanceAnalyzer.extractDeadline(netNotice.title),
                    importance = ImportanceAnalyzer.analyzeImportance(
                        netNotice.title,
                        netNotice.category
                    ).name,
                    isProcessed = false,
                    isNotified = isFirstRun || !notifyNewNotices,
                    aiStatus = AiStatus.NOT_REQUESTED.name,
                    contentHash = BUBTNoticeParser.generateHash(netNotice.title),
                    firstDetectedAt = now,
                    lastCheckedAt = now
                )
            }
            val insertedRows = localDataSource.insertNotices(entities)
            insertedRows.forEachIndexed { index, rowId ->
                if (rowId != -1L && !isFirstRun && notifyNewNotices) {
                    newNoticesToNotify.add(entities[index])
                }
            }
        }
        if (fetchResult.isFailure) {
            val exception = fetchResult.exceptionOrNull() ?: Exception("Failed to connect to the selected notice website.")
            return@withContext Result.failure(exception)
        }

        val networkNotices = fetchResult.getOrDefault(emptyList())
        if (networkNotices.isEmpty()) {
            return@withContext Result.success(emptyList())
        }

        if (isFirstRun) {
            preferences.isFirstRun = false
        }

        Result.success(newNoticesToNotify)
    }
}
