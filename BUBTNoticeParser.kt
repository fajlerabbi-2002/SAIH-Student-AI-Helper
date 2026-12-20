package com.example.studentaihelper.network

import com.google.gson.JsonParser
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.net.URI
import java.security.MessageDigest

object BUBTNoticeParser {

    fun parseNoticeList(
        html: String,
        baseUrl: String = "https://www.bubt.edu.bd/notice"
    ): List<NetworkNotice> {
        val notices = mutableListOf<NetworkNotice>()
        try {
            val doc: Document = Jsoup.parse(html, baseUrl)
            val filterDataStart = html.indexOf("function noticeFilter()")
            val fullNoticeArray = if (filterDataStart >= 0) {
                extractJsonArray(html, """\bnotices\s*:\s*\[""", filterDataStart)
            } else {
                null
            }
            val rotatingNoticeArray = extractJsonArray(
                html,
                """window\.noticeList\s*=\s*\["""
            )
            val embeddedNoticeList = fullNoticeArray ?: rotatingNoticeArray
            if (embeddedNoticeList != null) {
                val noticesFromScript = JsonParser.parseString(embeddedNoticeList).asJsonArray
                    .mapNotNull { item ->
                        val notice = item.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
                        val title = notice.get("title")?.takeIf { !it.isJsonNull }?.asString
                            ?.trim().orEmpty()
                        val slug = notice.get("slug")?.takeIf { !it.isJsonNull }?.asString
                            ?.trim().orEmpty()
                        if (title.isBlank() || slug.isBlank()) return@mapNotNull null

                        val category = notice.get("category")
                            ?.takeIf { it.isJsonObject }
                            ?.asJsonObject
                            ?.get("name")?.takeIf { !it.isJsonNull }?.asString
                            ?.takeIf { it.isNotBlank() } ?: "General"
                        val createdAt = notice.get("created_at")
                            ?.takeIf { !it.isJsonNull }?.asString.orEmpty()
                        val file = notice.get("file")
                            ?.takeIf { !it.isJsonNull }?.asString.orEmpty()

                        NetworkNotice(
                            title = title,
                            noticeUrl = resolveUrl("/notice/details/$slug", baseUrl),
                            publishedDate = createdAt.ifBlank { "Recent" },
                            category = category,
                            attachmentUrl = file.takeIf { it.isNotBlank() }
                                ?.let { resolveUrl(it, baseUrl) }
                        )
                    }
                if (noticesFromScript.isNotEmpty()) return noticesFromScript.distinctBy { it.noticeUrl }
            }

            // Try selecting standard table rows or notice cards
            val rows = doc.select("table tbody tr")
            if (rows.isNotEmpty()) {
                for (row in rows) {
                    val cols = row.select("td")
                    if (cols.size >= 2) {
                        val titleElem = row.select("a").first()
                        val title = titleElem?.text()?.trim() ?: cols[1].text().trim()
                        val relUrl = titleElem?.attr("href") ?: ""
                        val absUrl = resolveUrl(relUrl, baseUrl)

                        // Extracted Date and Category if available in cells
                        var dateStr = ""
                        var categoryStr = "General"

                        for (col in cols) {
                            val text = col.text().trim()
                            if (text.matches(Regex(".*\\d{4}.*")) || text.matches(Regex("\\d{1,2}[-/.]\\d{1,2}[-/.]\\d{2,4}"))) {
                                if (dateStr.isEmpty()) dateStr = text
                            } else if (isCategoryKeyword(text)) {
                                categoryStr = text
                            }
                        }

                        if (title.isNotEmpty()) {
                            val noticeUrl = if (absUrl.isNotEmpty()) absUrl else "$baseUrl#${generateHash(title)}"
                            notices.add(
                                NetworkNotice(
                                    title = title,
                                    noticeUrl = noticeUrl,
                                    publishedDate = if (dateStr.isNotEmpty()) dateStr else "Recent",
                                    category = categoryStr
                                )
                            )
                        }
                    }
                }
            }

            // Fallback for card/list layout if table was not found or empty
            if (notices.isEmpty()) {
                val links = doc.select(
                    "a[href*='notice'], a[href*='announcement'], a[href*='news'], " +
                        ".notice-title a, .notice-item a, .notice-card a, .card a, article a"
                )
                for (elem in links) {
                    val title = elem.text().trim()
                    val href = elem.attr("href")
                    if (title.length > 5 && href.isNotEmpty()) {
                        val absUrl = resolveUrl(href, baseUrl)
                        val isBoardPage = absUrl.trimEnd('/') == baseUrl.trimEnd('/')
                        if (absUrl.isNotEmpty() && !isBoardPage) {
                            val contextText = elem.closest(".notice-item, .notice-card, .card, article, li")
                                ?.text()
                                ?.trim()
                                .orEmpty()
                            val category = listOf(
                                "Exam Related",
                                "Class Related",
                                "Semester",
                                "Course Related",
                                "Admission",
                                "General",
                                "Offday",
                                "Tender",
                                "MBA"
                            ).firstOrNull { contextText.contains(it, ignoreCase = true) } ?: "General"
                            val publishedDate = Regex(
                                "(?i)(?:[A-Za-z]{3,9}\\s+\\d{1,2},?\\s+\\d{4}|\\d{1,2}[-/.]\\d{1,2}[-/.]\\d{2,4}|\\d{4}[-/.]\\d{1,2}[-/.]\\d{1,2})"
                            ).find(contextText)?.value ?: "Recent"
                            notices.add(
                                NetworkNotice(
                                    title = title,
                                    noticeUrl = absUrl,
                                    publishedDate = publishedDate,
                                    category = category
                                )
                            )
                        }
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return notices.distinctBy { it.noticeUrl }
    }

    private fun extractJsonArray(
        text: String,
        markerPattern: String,
        startIndex: Int = 0
    ): String? {
        val openingBracket = Regex(markerPattern)
            .find(text, startIndex)
            ?.range
            ?.last
            ?: return null

        var depth = 0
        var inString = false
        var isEscaped = false
        for (index in openingBracket until text.length) {
            val character = text[index]
            if (inString) {
                when {
                    isEscaped -> isEscaped = false
                    character == '\\' -> isEscaped = true
                    character == '"' -> inString = false
                }
            } else {
                when (character) {
                    '"' -> inString = true
                    '[' -> depth++
                    ']' -> {
                        depth--
                        if (depth == 0) return text.substring(openingBracket, index + 1)
                    }
                }
            }
        }
        return null
    }

    fun parseNoticeDetails(
        html: String,
        baseUrl: String = "https://www.bubt.edu.bd"
    ): Pair<String, String?> {
        var content = ""
        var attachmentUrl: String? = null
        try {
            val doc: Document = Jsoup.parse(html, baseUrl)

            // Extract main detail content
            val detailArea = doc.select(".notice-details, .content, .main-content, article, body").first()
            content = detailArea?.text()?.trim() ?: doc.body().text().trim()

            val links = doc.select("a[href]")
            val pdfLink = links.firstOrNull { link ->
                link.attr("href").contains(".pdf", ignoreCase = true) ||
                    link.text().contains("pdf", ignoreCase = true)
            } ?: links.firstOrNull { link ->
                val href = link.attr("href")
                val text = link.text()
                href.contains("download", ignoreCase = true) ||
                    href.contains("attachment", ignoreCase = true) ||
                    text.contains("download", ignoreCase = true) ||
                    text.contains("attachment", ignoreCase = true)
            }
            if (pdfLink != null) {
                attachmentUrl = resolveUrl(pdfLink.attr("href"), baseUrl)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return Pair(content, attachmentUrl)
    }

    fun parseNoticePageLinks(html: String, currentUrl: String): List<String> {
        return try {
            val doc = Jsoup.parse(html, currentUrl)
            doc.select("a[href]").mapNotNull { link ->
                val isPaginationLink = link.parents().any { parent ->
                    parent.classNames().any { className ->
                        className.contains("pagination", ignoreCase = true) ||
                            className.contains("pager", ignoreCase = true)
                    } || parent.attr("aria-label").contains("pagination", ignoreCase = true)
                }
                val href = link.attr("href")
                val hasPageParameter = Regex("[?&](page|paged|p|offset|start)=\\d+", RegexOption.IGNORE_CASE)
                    .containsMatchIn(href)
                if (href.isBlank() || (!isPaginationLink && !hasPageParameter)) {
                    null
                } else {
                    resolveUrl(href, currentUrl)
                        .takeIf { it.isNotBlank() && !it.startsWith("mailto:", ignoreCase = true) }
                }
            }.distinct()
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    private fun resolveUrl(url: String, baseUrl: String): String {
        if (url.isBlank()) return ""
        return try {
            val baseUri = URI(baseUrl)
            if (url.startsWith("?")) {
                URI(
                    baseUri.scheme,
                    baseUri.rawAuthority,
                    baseUri.rawPath,
                    url.substring(1),
                    null
                ).toString()
            } else {
                baseUri.resolve(url).toString()
            }
        } catch (e: Exception) {
            ""
        }
    }

    private fun isCategoryKeyword(text: String): Boolean {
        val categories = listOf("Exam Related", "Class Related", "Semester", "Course Related", "Admission", "General", "Offday", "Tender", "MBA")
        return categories.any { text.contains(it, ignoreCase = true) }
    }

    fun generateHash(text: String): String {
        val bytes = MessageDigest.getInstance("MD5").digest(text.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
