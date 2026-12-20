package com.example.studentaihelper.ui.notices

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.studentaihelper.data.model.NoticeEntity
import com.example.studentaihelper.data.repository.NoticeRepository
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.launch

class NoticeDetailActivity : AppCompatActivity() {

    private val backgroundColor = Color.rgb(15, 8, 23)
    private val panelColor = Color.rgb(25, 14, 37)
    private val borderColor = Color.rgb(57, 33, 70)
    private val mutedColor = Color.rgb(174, 153, 194)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = backgroundColor
        window.navigationBarColor = backgroundColor

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(backgroundColor)
        }
        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(10), dp(16), dp(10))
        }
        toolbar.addView(TextView(this).apply {
            text = "‹"
            textSize = 31f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setOnClickListener { finish() }
        }, LinearLayout.LayoutParams(dp(42), dp(42)))
        toolbar.addView(text("Notice details", 18f, Color.WHITE, true))
        root.addView(toolbar)

        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(15), dp(3), dp(15), dp(20))
        }
        val scroller = ScrollView(this).apply { isFillViewport = true }
        scroller.addView(body)
        root.addView(scroller, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)

        val noticeId = intent.getStringExtra(EXTRA_NOTICE_ID)
        if (noticeId.isNullOrBlank()) {
            showNotFound(body)
            return
        }
        val repository = NoticeRepository(this)
        lifecycleScope.launch {
            val notice = repository.getNoticeById(noticeId)
            if (notice == null) {
                showNotFound(body)
            } else {
                showNotice(
                    body,
                    notice,
                    checkingAttachment = notice.attachmentUrl.isNullOrBlank() &&
                        notice.noticeUrl.startsWith("http", ignoreCase = true)
                )
                if (notice.attachmentUrl.isNullOrBlank() &&
                    notice.noticeUrl.startsWith("http", ignoreCase = true)
                ) {
                    repository.fetchNoticeDetails(notice)
                        .onSuccess { updatedNotice -> showNotice(body, updatedNotice) }
                        .onFailure { showNotice(body, notice, attachmentCheckFailed = true) }
                }
            }
        }
    }

    private fun showNotice(
        parent: LinearLayout,
        notice: NoticeEntity,
        checkingAttachment: Boolean = false,
        attachmentCheckFailed: Boolean = false
    ) {
        parent.removeAllViews()
        val hero = card()
        hero.addView(text(notice.title, 21f, Color.WHITE, true))
        hero.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(11), 0, 0)
            addView(tag(notice.category), LinearLayout.LayoutParams(-2, dp(25)).apply {
                marginEnd = dp(9)
            })
            addView(text(notice.publishedDate, 12f, mutedColor))
        })
        parent.addView(hero, params(bottom = 11))

        notice.aiSummary?.takeIf { it.isNotBlank() }?.let {
            parent.addView(section("AI summary", it), params(bottom = 10))
        }
        if (!notice.deadline.isNullOrBlank()) {
            parent.addView(section("Deadline", notice.deadline), params(bottom = 10))
        }
        if (!notice.targetStudents.isNullOrBlank()) {
            parent.addView(section("Who this notice is for", notice.targetStudents), params(bottom = 10))
        }
        if (!notice.requiredAction.isNullOrBlank()) {
            parent.addView(section("Required action", notice.requiredAction), params(bottom = 10))
        }
        parent.addView(
            section(
                "Notice content",
                notice.content.ifBlank { "Full notice content was not available. Open the original notice to read it." }
            ),
            params(bottom = 12)
        )

        if (checkingAttachment) {
            parent.addView(
                section("Attachments", "Checking this notice for a PDF or document..."),
                params(bottom = 10)
            )
        } else if (attachmentCheckFailed) {
            parent.addView(
                section(
                    "Attachments",
                    "Could not check for attachments. Open the original notice to see available files."
                ),
                params(bottom = 10)
            )
        } else if (notice.attachmentUrl.isNullOrBlank()) {
            parent.addView(
                section("Attachments", "No attachment was found for this notice."),
                params(bottom = 10)
            )
        }

        if (notice.noticeUrl.isNotBlank()) {
            parent.addView(button("Open original notice") { openUrl(notice.noticeUrl) }, params(bottom = 9))
        }
    }

    private fun showNotFound(parent: LinearLayout) {
        parent.removeAllViews()
        parent.addView(section("Notice not found", "This notice may have been removed from local storage."), params())
    }

    private fun openUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "No app is available to open this link.", Toast.LENGTH_LONG).show()
        }
    }

    private fun section(title: String, value: String) = card().apply {
        addView(text(title, 15f, Color.WHITE, true))
        addView(text(value, 13f, mutedColor).apply { setPadding(0, dp(8), 0, 0) })
    }

    private fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(15), dp(16), dp(15))
        background = GradientDrawable().apply {
            setColor(panelColor)
            cornerRadius = dp(17).toFloat()
            setStroke(dp(1), borderColor)
        }
    }

    private fun tag(value: String) = TextView(this).apply {
        text = value.uppercase()
        textSize = 10f
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(Color.rgb(232, 169, 255))
        gravity = Gravity.CENTER
        setPadding(dp(8), 0, dp(8), 0)
        background = GradientDrawable().apply {
            setColor(Color.rgb(68, 32, 86))
            cornerRadius = dp(12).toFloat()
        }
    }

    private fun button(title: String, action: () -> Unit) = MaterialButton(this).apply {
        text = title
        isAllCaps = false
        setTextColor(Color.WHITE)
        backgroundTintList = android.content.res.ColorStateList.valueOf(Color.rgb(151, 34, 206))
        cornerRadius = dp(14)
        insetTop = 0
        insetBottom = 0
        setOnClickListener { action() }
    }

    private fun text(value: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
        }

    private fun params(bottom: Int = 0) = LinearLayout.LayoutParams(-1, -2).apply {
        if (bottom > 0) bottomMargin = dp(bottom)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        const val EXTRA_NOTICE_ID = "extra_notice_id"

        fun createIntent(context: Context, noticeId: String) =
            Intent(context, NoticeDetailActivity::class.java).putExtra(EXTRA_NOTICE_ID, noticeId)
    }
}
