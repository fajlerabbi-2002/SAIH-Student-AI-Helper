package com.example.studentaihelper.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BUBTNoticeParserTest {

    @Test
    fun parseNoticeListResolvesLinksAgainstConfiguredNoticeBoard() {
        val html = """
            <table>
                <tbody>
                    <tr>
                        <td>Exam Related</td>
                        <td><a href="/notices/midterm">Mid-term examination schedule</a></td>
                        <td>Oct 6, 2026</td>
                    </tr>
                </tbody>
            </table>
        """.trimIndent()

        val notices = BUBTNoticeParser.parseNoticeList(
            html,
            "https://campus.example.edu/announcements/"
        )

        assertEquals(1, notices.size)
        assertEquals("Mid-term examination schedule", notices.single().title)
        assertEquals("Exam Related", notices.single().category)
        assertEquals("https://campus.example.edu/notices/midterm", notices.single().noticeUrl)
    }

    @Test
    fun parseNoticeListFindsNoticeCardsWithNonNoticeUrlPaths() {
        val html = """
            <div class="notice-card">
                <span>Semester</span>
                <span>Oct 5, 2026</span>
                <a href="/updates/registration-extension">Registration deadline extended</a>
            </div>
        """.trimIndent()

        val notices = BUBTNoticeParser.parseNoticeList(
            html,
            "https://campus.example.edu/announcements"
        )

        assertEquals(1, notices.size)
        assertEquals("Semester", notices.single().category)
        assertEquals("Oct 5, 2026", notices.single().publishedDate)
        assertEquals(
            "https://campus.example.edu/updates/registration-extension",
            notices.single().noticeUrl
        )
    }

    @Test
    fun parseNoticeListReadsLatestNoticesEmbeddedByBubt() {
        val html = """
            <script>
                window.noticeList = [
                    {
                        "id": 1634,
                        "title": "Class rescheduled",
                        "slug": "class-rescheduled",
                        "file": "notices/schedule.pdf",
                        "created_at": "2026-10-13T10:49:43.000000Z",
                        "category": {"name": "Class Related"}
                    },
                    {
                        "id": 1633,
                        "title": "Holiday notice",
                        "slug": "holiday-notice",
                        "file": null,
                        "created_at": "2026-10-12T03:21:11.000000Z",
                        "category": {"name": "Offday"}
                    }
                ];
            </script>
        """.trimIndent()

        val notices = BUBTNoticeParser.parseNoticeList(
            html,
            "https://www.bubt.edu.bd/notice"
        )

        assertEquals(2, notices.size)
        assertEquals("Class rescheduled", notices[0].title)
        assertEquals("Class Related", notices[0].category)
        assertEquals(
            "https://www.bubt.edu.bd/notice/details/class-rescheduled",
            notices[0].noticeUrl
        )
        assertEquals("https://www.bubt.edu.bd/notices/schedule.pdf", notices[0].attachmentUrl)
        assertEquals("Offday", notices[1].category)
        assertEquals(null, notices[1].attachmentUrl)
    }

    @Test
    fun parseNoticeListPrefersFullArchiveOverRotatingBanner() {
        val html = """
            <script>
                window.noticeList = [
                    {"title":"Banner notice","slug":"banner-notice","category":{"name":"General"}}
                ];
                function noticeFilter() {
                    return {
                        notices: [
                            {
                                "title":"Current notice",
                                "slug":"current-notice",
                                "created_at":"2026-10-13T10:00:00.000000Z",
                                "category":{"name":"Class Related"}
                            },
                            {
                                "title":"Archived [notice]",
                                "slug":"archived-notice",
                                "created_at":"2025-01-02T10:00:00.000000Z",
                                "status":"archived",
                                "category":{"name":"General"}
                            }
                        ],
                        categories: []
                    };
                }
            </script>
        """.trimIndent()

        val notices = BUBTNoticeParser.parseNoticeList(html)

        assertEquals(2, notices.size)
        assertEquals("Current notice", notices[0].title)
        assertEquals("Archived [notice]", notices[1].title)
        assertEquals("https://www.bubt.edu.bd/notice/details/archived-notice", notices[1].noticeUrl)
    }

    @Test
    fun parseNoticeDetailsResolvesAttachmentAgainstNoticePage() {
        val html = """
            <article class="notice-details">
                <p>Read the full schedule attached to this notice.</p>
                <a href="/files/schedule.pdf">Download PDF</a>
            </article>
        """.trimIndent()

        val (content, attachmentUrl) = BUBTNoticeParser.parseNoticeDetails(
            html,
            "https://campus.example.edu/announcements/midterm"
        )

        assertTrue(content.contains("full schedule"))
        assertEquals("https://campus.example.edu/files/schedule.pdf", attachmentUrl)
    }

    @Test
    fun parseNoticeDetailsFindsDownloadLinkWithPdfLabel() {
        val html = """
            <article class="notice-details">
                <p>Read the attached schedule.</p>
                <a href="/files/download?id=42">Download PDF</a>
            </article>
        """.trimIndent()

        val (_, attachmentUrl) = BUBTNoticeParser.parseNoticeDetails(
            html,
            "https://campus.example.edu/announcements/midterm"
        )

        assertEquals("https://campus.example.edu/files/download?id=42", attachmentUrl)
    }

    @Test
    fun parseNoticePageLinksFindsAllPaginationLinksWithoutFollowingSiteNavigation() {
        val html = """
            <nav>
                <a href="/about">About</a>
            </nav>
            <ul class="pagination">
                <li><a href="?page=1">1</a></li>
                <li><a href="?page=2">2</a></li>
                <li><a href="?page=3">3</a></li>
            </ul>
        """.trimIndent()

        val pages = BUBTNoticeParser.parseNoticePageLinks(
            html,
            "https://campus.example.edu/notices"
        )

        assertEquals(
            listOf(
                "https://campus.example.edu/notices?page=1",
                "https://campus.example.edu/notices?page=2",
                "https://campus.example.edu/notices?page=3"
            ),
            pages
        )
    }
}
