package com.example.studentaihelper.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.ArrayDeque
import java.util.concurrent.TimeUnit

class BUBTNoticeService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    companion object {
        const val NOTICE_BOARD_URL = "https://www.bubt.edu.bd/notice"
        private const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36"
        private const val DEFAULT_NOTICE_PAGES = 5
        private const val MAX_NOTICE_PAGES = 100
    }

    suspend fun fetchNoticeBoard(
        noticeBoardUrl: String = NOTICE_BOARD_URL,
        maxPages: Int = DEFAULT_NOTICE_PAGES,
        onPage: suspend (List<NetworkNotice>) -> Unit = {}
    ): Result<List<NetworkNotice>> = withContext(Dispatchers.IO) {
        try {
            val pageLimit = maxPages.coerceIn(1, MAX_NOTICE_PAGES)
            val pendingPages = ArrayDeque<String>().apply { add(noticeBoardUrl) }
            val visitedPages = mutableSetOf<String>()
            val noticesByUrl = linkedMapOf<String, NetworkNotice>()

            while (pendingPages.isNotEmpty() && visitedPages.size < pageLimit) {
                val pageUrl = pendingPages.removeFirst()
                if (!visitedPages.add(pageUrl)) continue

                val request = Request.Builder()
                    .url(pageUrl)
                    .header("User-Agent", USER_AGENT)
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(
                            Exception("HTTP Error ${response.code}: ${response.message}")
                        )
                    }
                    val html = response.body?.string() ?: ""
                    val finalUrl = response.request.url.toString()
                    val pageNotices = BUBTNoticeParser.parseNoticeList(html, finalUrl)
                    pageNotices.forEach { noticeByUrl ->
                        noticesByUrl.putIfAbsent(noticeByUrl.noticeUrl, noticeByUrl)
                    }
                    if (pageNotices.isNotEmpty()) {
                        onPage(pageNotices)
                    }
                    BUBTNoticeParser.parseNoticePageLinks(html, finalUrl).forEach { nextUrl ->
                        if (nextUrl !in visitedPages && nextUrl !in pendingPages) {
                            pendingPages.addLast(nextUrl)
                        }
                    }
                }
            }
            Result.success(noticesByUrl.values.toList())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchNoticeDetails(url: String): Result<Pair<String, String?>> = withContext(Dispatchers.IO) {
        try {
            if (url.isEmpty() || !url.startsWith("http")) {
                return@withContext Result.success(Pair("", null))
            }
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(Exception("HTTP Error ${response.code}"))
                }
                val html = response.body?.string() ?: ""
                val (content, attachment) = BUBTNoticeParser.parseNoticeDetails(
                    html,
                    response.request.url.toString()
                )
                Result.success(Pair(content, attachment))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }

    }
}
