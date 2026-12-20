package com.example.studentaihelper

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.example.studentaihelper.data.model.NoticeEntity
import com.example.studentaihelper.data.model.ReminderEntity
import com.example.studentaihelper.room.AppDatabase
import com.example.studentaihelper.data.repository.NoticeRepository
import com.example.studentaihelper.notification.NotificationHelper
import com.example.studentaihelper.notification.NoticeNotificationWorker
import com.example.studentaihelper.notification.ReminderScheduler
import com.example.studentaihelper.ui.notices.NoticeDetailActivity
import com.example.studentaihelper.utils.NoticeDateParser
import com.example.studentaihelper.settings.PreferenceManager
import com.google.android.material.button.MaterialButton
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.switchmaterial.SwitchMaterial
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class MainActivity : AppCompatActivity() {

    private val backgroundColor = Color.rgb(15, 8, 23)
    private val panelColor = Color.rgb(25, 14, 37)
    private val cardColor = Color.rgb(22, 13, 31)
    private val borderColor = Color.rgb(57, 33, 70)
    private val mutedColor = Color.rgb(174, 153, 194)
    private val purpleColor = Color.rgb(195, 50, 245)
    private val greenColor = Color.rgb(69, 220, 173)
    private val orangeColor = Color.rgb(255, 183, 77)
    private val noticeFilters = listOf("All", "Exam Related", "Semester", "General", "Admission")
    private val intervalMinutes = listOf(15, 60, 360, 720, 1440)
    private val noticeBatchSize = 50
    private lateinit var repository: NoticeRepository
    private lateinit var preferences: PreferenceManager
    private lateinit var notificationHelper: NotificationHelper
    private lateinit var reminderDao: AppDatabase
    private lateinit var content: LinearLayout
    private lateinit var filterBar: LinearLayout
    private lateinit var bottomNavigation: LinearLayout
    private lateinit var institutionLabel: TextView
    private lateinit var refreshButton: TextView
    private var notices: List<NoticeEntity> = emptyList()
    private var activeTab = "Home"
    private var activeFilter = "All"
    private var isRefreshing = false
    private var isLoadingAllNotices = false
    private var allNoticePagesLoaded = false
    private var visibleNoticeCount = 50
    private var reminders: List<ReminderEntity> = emptyList()
    private var reminderTriggerAt = Calendar.getInstance().apply {
        add(Calendar.HOUR_OF_DAY, 1)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (!granted && ::content.isInitialized) {
                Snackbar.make(content, "Allow notifications in Android settings to receive new notice alerts.", Snackbar.LENGTH_LONG).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = backgroundColor
        window.navigationBarColor = backgroundColor

        repository = NoticeRepository(this)
        reminderDao = AppDatabase.getDatabase(this)
        preferences = PreferenceManager(this)
        notificationHelper = NotificationHelper(this)
        buildApp()
        repository.allNotices.observe(this) {
            notices = it.orEmpty()
            if (activeTab != "Settings" && !isRefreshing && !isLoadingAllNotices) {
                renderContent()
            }
            reminderDao.reminderDao().getAllRemindersLiveData().observe(this) {
                reminders = it.orEmpty()
                if (activeTab == "Reminders") renderContent()
            }
        }
        requestNotificationPermissionIfNeeded()
        refreshNotices(showMessage = true)
        openNoticeFromIntent()
    }

    private fun buildApp() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(backgroundColor)
        }

        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(8), dp(12), dp(8))
            setBackgroundColor(backgroundColor)
        }
        toolbar.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_app_logo)
            contentDescription = getString(R.string.app_name)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }, LinearLayout.LayoutParams(dp(42), dp(42)))

        val brand = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(9), 0, 0, 0)
        }
        brand.addView(label("SAIH", 15f, Color.WHITE, true))
        institutionLabel = label(preferences.institutionName, 11f, mutedColor)
        brand.addView(institutionLabel)
        toolbar.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))

        refreshButton = toolbarButton("⟳", "Refresh notices") {
            refreshNotices(showMessage = true)
        }
        toolbar.addView(refreshButton, LinearLayout.LayoutParams(dp(40), dp(40)))
        root.addView(toolbar)

        val filterScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            setBackgroundColor(backgroundColor)
            visibility = View.GONE
        }
        filterBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(4), dp(8), dp(10))
        }
        filterScroll.addView(filterBar)
        root.addView(filterScroll)
        filterBar.tag = filterScroll

        val scroller = ScrollView(this).apply {
            clipToPadding = false
            isFillViewport = true
        }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(3), dp(14), dp(18))
        }
        scroller.addView(content)
        root.addView(scroller, LinearLayout.LayoutParams(-1, 0, 1f))

        bottomNavigation = buildBottomNavigation()
        root.addView(bottomNavigation)
        setContentView(root)
        renderContent()
    }

    private fun buildBottomNavigation(): LinearLayout {
        val navigation = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(7), dp(8), dp(7))
            background = GradientDrawable().apply {
                setColor(panelColor)
                setStroke(dp(1), borderColor)
            }
        }
        listOf(
            "Home" to "⌂",
            "Notices" to "▤",
            "AI Tools" to "✧",
            "Reminders" to "◷",
            "Settings" to "⚙"
        ).forEach { (name, icon) ->
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(2), dp(2), dp(2), dp(1))
                setOnClickListener { selectTab(name) }
            }
            item.tag = name
            item.addView(label(icon, 21f, mutedColor, true).apply {
                gravity = Gravity.CENTER
                tag = "icon"
            })
            item.addView(label(name, 10f, mutedColor).apply {
                gravity = Gravity.CENTER
                tag = "title"
            })
            navigation.addView(item, LinearLayout.LayoutParams(0, dp(48), 1f))
        }
        updateNavigationSelection(navigation)
        return navigation
    }

    private fun selectTab(tab: String) {
        activeTab = tab
        if (tab == "Notices") {
            activeFilter = "All"
            visibleNoticeCount = noticeBatchSize
        }
        renderContent()
        updateNavigationSelection(bottomNavigation)
        if (tab == "Notices") loadAllNotices()
    }

    private fun loadAllNotices() {
        if (allNoticePagesLoaded || isLoadingAllNotices) return
        isLoadingAllNotices = true
        renderContent()
        lifecycleScope.launch {
            val result = try {
                repository.syncNotices(maxPages = 100, notifyNewNotices = false)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Result.failure(error)
            }
            isLoadingAllNotices = false
            result.onSuccess {
                allNoticePagesLoaded = true
            }
            renderContent()
            result.onFailure { error ->
                showMessage(
                    "Could not load all notices: ${error.localizedMessage ?: "Please try again."}",
                    Snackbar.LENGTH_LONG
                )
            }
        }
    }

    private fun updateNavigationSelection(navigation: LinearLayout) {
        for (index in 0 until navigation.childCount) {
            val item = navigation.getChildAt(index) as LinearLayout
            val selected = item.tag == activeTab
            val color = if (selected) Color.rgb(235, 183, 255) else mutedColor
            (item.findViewWithTag<View>("icon") as TextView).setTextColor(color)
            (item.findViewWithTag<View>("title") as TextView).apply {
                setTextColor(color)
                typeface = if (selected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            }
        }
    }

    private fun renderContent() {
        if (!::content.isInitialized) return
        content.removeAllViews()
        filterBar.removeAllViews()
        (filterBar.tag as? View)?.visibility = if (activeTab == "Notices") View.VISIBLE else View.GONE

        when (activeTab) {
            "Home" -> renderHome()
            "Notices" -> renderNotices()
            "AI Tools" -> renderAiTools()
            "Reminders" -> renderReminders()
            "Settings" -> renderSettings()
        }
    }

    private fun renderHome() {
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(17), dp(18), dp(18))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(42, 17, 61), Color.rgb(20, 10, 30))
            ).apply {
                cornerRadius = dp(22).toFloat()
                setStroke(dp(1), Color.rgb(94, 39, 117))
            }
        }
        hero.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(ImageView(this@MainActivity).apply {
                setImageResource(R.drawable.ic_app_logo)
                contentDescription = getString(R.string.app_name)
                scaleType = ImageView.ScaleType.FIT_CENTER
            }, LinearLayout.LayoutParams(dp(72), dp(72)).apply { marginEnd = dp(12) })
            addView(LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                addView(chip("CAMPUS NOTICE TRACKER"))
                addView(label(preferences.institutionName, 20f, Color.WHITE, true).apply {
                    setPadding(0, dp(6), 0, dp(2))
                })
                addView(label("Your institution's latest notices", 12f, mutedColor))
            })
        })
        hero.addView(label("Never miss what matters on campus", 21f, Color.WHITE, true).apply {
            setPadding(0, dp(14), 0, dp(5))
        })
        hero.addView(label("Check official notices, save schedules offline, and receive deadline reminders.", 13f, mutedColor))
        hero.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(13), 0, 0)
            addView(actionButton("Browse notices  ›", purpleColor) {
                selectTab("Notices")
            }, LinearLayout.LayoutParams(0, dp(43), 1f))
        })
        content.addView(hero, verticalParams(bottom = 13))

        val stats = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        stats.addView(statCard(notices.size.toString(), "Notices", Color.rgb(219, 116, 255)), weightParams())
        stats.addView(statCard(notices.count { !it.isNotified }.toString(), "New", greenColor), weightParams(dp(8)))
        stats.addView(statCard(notices.count { !it.deadline.isNullOrBlank() }.toString(), "Deadlines", orangeColor), weightParams(dp(8)))
        content.addView(stats, verticalParams(bottom = 17))

        addSectionHeading(content, "Recent notices", "All") { selectTab("Notices") }
        content.addView(label("Latest updates from ${preferences.institutionName}", 12f, mutedColor).apply {
            setPadding(dp(2), 0, 0, dp(10))
        })
        renderNoticeCards(sortedNotices().take(5))
        if (notices.isEmpty()) {
            addEmptyState(content, "No notices saved yet", "Tap refresh to check the notice board.")
        }
    }

    private fun renderNotices() {
        noticeFilters.forEach { filter ->
            val selected = filter == activeFilter
            val button = TextView(this).apply {
                text = filter
                textSize = 12f
                typeface = if (selected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                setTextColor(if (selected) Color.WHITE else mutedColor)
                gravity = Gravity.CENTER
                setPadding(dp(13), dp(8), dp(13), dp(8))
                background = rounded(
                    if (selected) Color.rgb(95, 30, 125) else panelColor,
                    20,
                    if (selected) purpleColor else borderColor
                )
                setOnClickListener {
                    activeFilter = filter
                    visibleNoticeCount = noticeBatchSize
                    renderContent()
                }
            }
            filterBar.addView(button, LinearLayout.LayoutParams(-2, dp(36)).apply {
                marginEnd = dp(8)
            })
        }

        val filtered = if (activeFilter == "All") sortedNotices()
        else sortedNotices().filter { it.category.contains(activeFilter, ignoreCase = true) }
        addSectionHeading(content, "Campus notices", "${filtered.size} total") {
            refreshNotices(showMessage = true)
        }
        if (!allNoticePagesLoaded) {
            content.addView(
                actionButton(
                    if (isLoadingAllNotices) "Loading all notices…" else "Load all notices",
                    Color.rgb(92, 44, 118)
                ) {
                    loadAllNotices()
                }.apply {
                    isEnabled = !isLoadingAllNotices
                },
                verticalParams(bottom = 9)
            )
        }
        content.addView(label("Newest updates from ${preferences.institutionName}", 12f, mutedColor).apply {
            setPadding(dp(2), 0, 0, dp(12))
        })
        val visibleNotices = filtered.take(visibleNoticeCount)
        renderNoticeCards(visibleNotices)
        if (visibleNotices.size < filtered.size) {
            val remaining = filtered.size - visibleNotices.size
            content.addView(
                actionButton(
                    "Load next ${minOf(noticeBatchSize, remaining)} notices",
                    Color.rgb(92, 44, 118)
                ) {
                    val currentButton = content.getChildAt(content.childCount - 1)
                    content.removeView(currentButton)
                    val nextBatch = filtered.drop(visibleNoticeCount).take(noticeBatchSize)
                    visibleNoticeCount += nextBatch.size
                    renderContent()
                },
                verticalParams(bottom = 9)
            )
        }
        if (filtered.isEmpty()) {
            addEmptyState(content, "No notices in this view", "Tap refresh to check for the latest updates.")
        }
    }

    private fun renderReminders() {
        val deadlineNotices = sortedNotices()
            .filter { !it.deadline.isNullOrBlank() }
            .sortedWith(
                compareBy<NoticeEntity> {
                    parsePublishedDate(it.deadline.orEmpty()) ?: Long.MAX_VALUE
                }.thenByDescending { it.firstDetectedAt }
            )

        content.addView(label("Reminders", 24f, Color.WHITE, true).apply {
            setPadding(dp(2), dp(12), 0, dp(5))
        })
        content.addView(label("Create a custom reminder or review deadlines detected in notices.", 13f, mutedColor).apply {
            setPadding(dp(2), 0, 0, dp(14))
        })
        val reminderTitleInput = settingsInput("", "What do you need to remember?").apply {
            setSingleLine(true)
        }
        lateinit var reminderDateButton: MaterialButton
        lateinit var reminderTimeButton: MaterialButton
        reminderDateButton = actionButton(reminderDateLabel(), Color.rgb(92, 44, 118)) {
            showReminderDatePicker { reminderDateButton.text = reminderDateLabel() }
        }
        reminderTimeButton = actionButton(reminderTimeLabel(), Color.rgb(92, 44, 118)) {
            showReminderTimePicker { reminderTimeButton.text = reminderTimeLabel() }
        }
        content.addView(sectionCard("Set a reminder", "Choose when you want a notification.") {
            addView(reminderTitleInput, verticalParams(bottom = 8))
            val dateTimeRow = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                addView(reminderDateButton, LinearLayout.LayoutParams(0, dp(46), 1f).apply {
                    marginEnd = dp(8)
                })
                addView(reminderTimeButton, LinearLayout.LayoutParams(0, dp(46), 1f))
            }
            addView(dateTimeRow, verticalParams(bottom = 8))
            addView(actionButton("Save reminder", purpleColor) {
                saveReminder(reminderTitleInput.text.toString())
            }, LinearLayout.LayoutParams(-1, dp(46)))
        }, verticalParams(bottom = 14))

        val pendingReminders = reminders.filter { it.triggerAt > System.currentTimeMillis() }
        content.addView(label("Your reminders", 18f, Color.WHITE, true).apply {
            setPadding(dp(2), dp(2), 0, dp(9))
        })
        if (pendingReminders.isEmpty()) {
            content.addView(label("No custom reminders set yet.", 12f, mutedColor).apply {
                setPadding(dp(2), 0, 0, dp(12))
            })
        } else {
            pendingReminders.forEach { reminder ->
                val reminderCard = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(14), dp(12), dp(10), dp(12))
                    background = rounded(panelColor, 17, borderColor)
                    addView(LinearLayout(this@MainActivity).apply {
                        orientation = LinearLayout.VERTICAL
                        addView(label(reminder.title, 14f, Color.WHITE, true))
                        addView(label(formatReminderDate(reminder.triggerAt), 11f, mutedColor).apply {
                            setPadding(0, dp(5), 0, 0)
                        })
                    }, LinearLayout.LayoutParams(0, -2, 1f))
                    addView(TextView(this@MainActivity).apply {
                        text = "Delete"
                        textSize = 11f
                        setTextColor(Color.rgb(255, 145, 145))
                        setPadding(dp(10), dp(8), dp(4), dp(8))
                        setOnClickListener { deleteReminder(reminder) }
                    })
                }
                content.addView(reminderCard, verticalParams(bottom = 8))
            }
        }

        content.addView(label("Notice deadlines", 18f, Color.WHITE, true).apply {
            setPadding(dp(2), dp(12), 0, dp(8))
        })
        if (deadlineNotices.isEmpty()) {
            addEmptyState(
                content,
                "No notice deadlines detected",
                "Detected deadlines from notices will appear here."
            )
        } else {
            deadlineNotices.forEach { notice ->
                val reminderCard = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(14), dp(13), dp(14), dp(13))
                    background = rounded(panelColor, 17, borderColor)
                    isClickable = true
                    isFocusable = true
                    setOnClickListener { openNotice(notice) }
                    addView(label("◷  Deadline: ${notice.deadline}", 13f, orangeColor, true))
                    addView(label(notice.title, 14f, Color.WHITE, true).apply {
                        setPadding(0, dp(7), 0, dp(5))
                    })
                    addView(label("${notice.category}  •  ${notice.publishedDate}", 11f, mutedColor))
                }
                content.addView(reminderCard, verticalParams(bottom = 9))
            }
        }
    }

    private fun showReminderDatePicker(onDateChanged: () -> Unit) {
            val selectedDate = Calendar.getInstance().apply { timeInMillis = reminderTriggerAt }
            DatePickerDialog(
                this,
                { _, year, month, day ->
                    val updated = Calendar.getInstance().apply { timeInMillis = reminderTriggerAt }
                    updated.set(Calendar.YEAR, year)
                    updated.set(Calendar.MONTH, month)
                    updated.set(Calendar.DAY_OF_MONTH, day)
                    reminderTriggerAt = updated.timeInMillis
                    onDateChanged()
                },
                selectedDate.get(Calendar.YEAR),
                selectedDate.get(Calendar.MONTH),
                selectedDate.get(Calendar.DAY_OF_MONTH)
            ).show()
        }

    private fun showReminderTimePicker(onTimeChanged: () -> Unit) {
            val selectedTime = Calendar.getInstance().apply { timeInMillis = reminderTriggerAt }
            TimePickerDialog(
                this,
                { _, hour, minute ->
                    val updated = Calendar.getInstance().apply { timeInMillis = reminderTriggerAt }
                    updated.set(Calendar.HOUR_OF_DAY, hour)
                    updated.set(Calendar.MINUTE, minute)
                    updated.set(Calendar.SECOND, 0)
                    updated.set(Calendar.MILLISECOND, 0)
                    reminderTriggerAt = updated.timeInMillis
                    onTimeChanged()
                },
                selectedTime.get(Calendar.HOUR_OF_DAY),
                selectedTime.get(Calendar.MINUTE),
                false
            ).show()
        }

    private fun saveReminder(title: String) {
            val cleanTitle = title.trim()
            if (cleanTitle.isEmpty()) {
                showMessage("Enter a title for your reminder.")
                return
            }
            if (reminderTriggerAt <= System.currentTimeMillis()) {
                showMessage("Choose a future date and time for your reminder.")
                return
            }
            lifecycleScope.launch {
                val id = reminderDao.reminderDao().insert(
                    ReminderEntity(title = cleanTitle, triggerAt = reminderTriggerAt)
                )
                ReminderScheduler.schedule(
                    this@MainActivity,
                    ReminderEntity(id = id, title = cleanTitle, triggerAt = reminderTriggerAt)
                )
                reminderTriggerAt = Calendar.getInstance().apply {
                    add(Calendar.HOUR_OF_DAY, 1)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                showMessage("Reminder saved.")
                renderContent()
            }
        }

    private fun deleteReminder(reminder: ReminderEntity) {
            lifecycleScope.launch {
                reminderDao.reminderDao().delete(reminder.id)
                ReminderScheduler.cancel(this@MainActivity, reminder.id)
                showMessage("Reminder deleted.")
            }
        }

    private fun reminderDateLabel(): String =
        "Date: ${SimpleDateFormat("EEE, d MMM yyyy", Locale.getDefault()).format(java.util.Date(reminderTriggerAt))}"

    private fun reminderTimeLabel(): String =
        "Time: ${SimpleDateFormat("h:mm a", Locale.getDefault()).format(java.util.Date(reminderTriggerAt))}"

    private fun formatReminderDate(timestamp: Long): String =
        SimpleDateFormat("EEE, d MMM yyyy  •  h:mm a", Locale.getDefault())
            .format(java.util.Date(timestamp))

    private fun sortedNotices(): List<NoticeEntity> =
        notices.sortedWith(
            compareByDescending<NoticeEntity> {
                parsePublishedDate(it.publishedDate) ?: it.firstDetectedAt
            }.thenByDescending { it.firstDetectedAt }
        )

    private fun renderNoticeCards(items: List<NoticeEntity>) {
        items.forEach { notice ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(dp(12), dp(12), dp(10), dp(12))
                background = rounded(cardColor, 18, borderColor)
                isClickable = true
                isFocusable = true
                setOnClickListener { openNotice(notice) }
            }
            card.addView(dateBadge(notice.publishedDate), LinearLayout.LayoutParams(dp(48), dp(52)).apply {
                marginEnd = dp(11)
            })

            val details = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            val meta = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            meta.addView(categoryChip(notice.category), LinearLayout.LayoutParams(-2, dp(22)).apply {
                marginEnd = dp(8)
            })
            meta.addView(label(notice.publishedDate, 10f, mutedColor))
            details.addView(meta)
            details.addView(label(notice.title, 14f, Color.WHITE, true).apply {
                maxLines = 2
                ellipsize = android.text.TextUtils.TruncateAt.END
                setPadding(0, dp(7), 0, dp(5))
            })
            val summary = notice.aiSummary?.takeIf { it.isNotBlank() }
                ?: notice.content.takeIf { it.isNotBlank() }
                ?: notice.title
            details.addView(label(summary, 12f, mutedColor).apply {
                maxLines = 2
                ellipsize = android.text.TextUtils.TruncateAt.END
            })
            card.addView(details, LinearLayout.LayoutParams(0, -2, 1f))
            content.addView(card, verticalParams(bottom = 9))
        }
    }

    private fun renderAiTools() {
        content.addView(label("AI Tools", 24f, Color.WHITE, true).apply {
            setPadding(dp(2), dp(12), 0, dp(5))
        })
        content.addView(label("AI-powered help for notices from ${preferences.institutionName}", 13f, mutedColor).apply {
            setPadding(dp(2), 0, 0, dp(14))
        })
        content.addView(featureCard(
            "✧  Notice summaries",
            "Get a short explanation of each notice, who it affects, and what action is needed."
        ), verticalParams(bottom = 10))
        content.addView(featureCard(
            "◷  Deadline detection",
            "Deadlines found in notices appear on the home screen and in the notice details."
        ), verticalParams(bottom = 10))
        content.addView(featureCard(
            "◎  Works with your notice board",
            "AI processing runs automatically when new notices are found. Add an optional Gemini API key in Settings."
        ), verticalParams(bottom = 14))
    }

    private fun renderSettings() {
        content.addView(label("Settings", 24f, Color.WHITE, true).apply {
            setPadding(dp(2), dp(12), 0, dp(4))
        })
        content.addView(label("Choose which institution's notices to follow.", 13f, mutedColor).apply {
            setPadding(dp(2), 0, 0, dp(14))
        })

        val institutionInput = settingsInput(preferences.institutionName, "Institution or place name")
        val urlInput = settingsInput(preferences.noticeBoardUrl, "Direct notice-board URL").apply {
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_VARIATION_URI
            setSingleLine(true)
        }
        val apiKeyInput = settingsInput(preferences.apiKey, "Optional Gemini API key").apply {
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            setSingleLine(true)
        }

        content.addView(sectionCard("Institution", "Use the institution name and direct notice-board URL.") {
            addSettingField(this, "Institution name", institutionInput)
            addSettingField(this, "Notice-board website URL", urlInput)
        }, verticalParams(bottom = 11))

        val notificationSwitch = SwitchMaterial(this).apply {
            text = "Enable latest-notice notifications"
            setTextColor(Color.WHITE)
            isChecked = preferences.isNotificationsEnabled
            buttonTintList = android.content.res.ColorStateList.valueOf(purpleColor)
        }
        val intervalSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item,
                intervalMinutes.map { minutes ->
                    when (minutes) {
                        15 -> "15 minutes"
                        60 -> "1 hour"
                        else -> "${minutes / 60} hours"
                    }
                }
            )
            setSelection(intervalMinutes.indexOf(preferences.checkIntervalMinutes).coerceAtLeast(0))
            isEnabled = notificationSwitch.isChecked
        }
        notificationSwitch.setOnCheckedChangeListener { _, enabled -> intervalSpinner.isEnabled = enabled }

        content.addView(sectionCard("Notifications", "Check for new notices and show the latest notice at your chosen interval.") {
            addView(notificationSwitch, verticalParams(bottom = 6))
            addView(label("Show the latest notice every", 12f, mutedColor).apply {
                setPadding(0, dp(5), 0, dp(3))
            })
            addView(intervalSpinner, verticalParams())
        }, verticalParams(bottom = 11))

        val aiSwitch = SwitchMaterial(this).apply {
            text = "Summarize new notices with AI"
            setTextColor(Color.WHITE)
            isChecked = preferences.isAiEnabled
            buttonTintList = android.content.res.ColorStateList.valueOf(purpleColor)
        }
        content.addView(sectionCard("AI summaries", "AI can summarize notices and identify required actions.") {
            addView(aiSwitch, verticalParams(bottom = 7))
            addSettingField(this, "Gemini API key (optional)", apiKeyInput)
        }, verticalParams(bottom = 13))

        content.addView(actionButton("Save settings", purpleColor) {
            saveSettings(
                institutionInput.text.toString(),
                urlInput.text.toString(),
                apiKeyInput.text.toString(),
                notificationSwitch.isChecked,
                intervalSpinner.selectedItemPosition.let {
                    intervalMinutes[it.coerceIn(intervalMinutes.indices)]
                },
                aiSwitch.isChecked
            )
        }, LinearLayout.LayoutParams(-1, dp(48)))
        content.addView(label("Notices are stored locally so you can read previously downloaded updates offline.", 12f, mutedColor).apply {
            setPadding(dp(3), dp(12), dp(3), dp(8))
        })
    }

    private fun saveSettings(
        institutionName: String,
        noticeBoardUrl: String,
        apiKey: String,
        notificationsEnabled: Boolean,
        checkIntervalMinutes: Int,
        aiEnabled: Boolean
    ) {
        val cleanName = institutionName.trim()
        val cleanUrl = noticeBoardUrl.trim()
        if (cleanName.isEmpty()) {
            showMessage("Enter your institution or place name.")
            return
        }
        val parsedUrl = try {
            java.net.URI(cleanUrl)
        } catch (_: java.net.URISyntaxException) {
            null
        }
        if (parsedUrl == null || parsedUrl.host.isNullOrBlank() ||
            parsedUrl.scheme !in setOf("http", "https")
        ) {
            showMessage("Enter a valid http or https notice-board URL.")
            return
        }

        val sourceChanged = preferences.noticeBoardUrl != cleanUrl
        if (sourceChanged) {
            NoticeNotificationWorker.cancelWork(this)
        }
        preferences.institutionName = cleanName
        preferences.noticeBoardUrl = cleanUrl
        institutionLabel.text = cleanName
        preferences.apiKey = apiKey.trim()
        preferences.isAiEnabled = aiEnabled
        preferences.isNotificationsEnabled = notificationsEnabled
        preferences.checkIntervalMinutes = checkIntervalMinutes

        lifecycleScope.launch {
            if (sourceChanged) {
                repository.clearAll()
                preferences.isFirstRun = true
                allNoticePagesLoaded = false
            }
            renderContent()
            refreshNotices(showMessage = true)
            if (notificationsEnabled) {
                NoticeNotificationWorker.schedulePeriodicWork(
                    this@MainActivity,
                    checkIntervalMinutes.toLong()
                )
                requestNotificationPermissionIfNeeded()
                NoticeNotificationWorker.scheduleImmediateWork(this@MainActivity)
            } else {
                NoticeNotificationWorker.cancelWork(this@MainActivity)
            }
        }
        showMessage("Settings saved")
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 &&
            preferences.isNotificationsEnabled &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun refreshNotices(showMessage: Boolean) {
        if (!::refreshButton.isInitialized || isRefreshing) return
        isRefreshing = true
        refreshButton.text = "…"
        lifecycleScope.launch {
            val result = try {
                repository.syncNotices()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Result.failure(error)
            } finally {
                isRefreshing = false
                refreshButton.text = "⟳"
            }
            if (activeTab != "Settings") renderContent()
            result.onSuccess { newNotices ->
                if (preferences.isNotificationsEnabled) {
                    newNotices.forEach { notice ->
                        if (notificationHelper.showNoticeNotification(notice)) {
                            repository.markAsNotified(notice.id)
                        }
                    }
                }
                if (showMessage) showMessage("Notices updated")
            }.onFailure { error ->
                if (showMessage) showMessage(
                    "Could not refresh notices: ${error.localizedMessage ?: "Please try again."}",
                    Snackbar.LENGTH_LONG
                )
            }
        }
    }

    private fun openNotice(notice: NoticeEntity) {
        startActivity(NoticeDetailActivity.createIntent(this, notice.id))
    }

    private fun openNoticeFromIntent() {
        val noticeId = intent.getStringExtra(NoticeDetailActivity.EXTRA_NOTICE_ID)
            ?: intent.getStringExtra("NOTICE_ID")
            ?: return
        startActivity(NoticeDetailActivity.createIntent(this, noticeId))
        intent.removeExtra(NoticeDetailActivity.EXTRA_NOTICE_ID)
        intent.removeExtra("NOTICE_ID")
    }

    private fun parsePublishedDate(value: String): Long? {
        return NoticeDateParser.parse(value)
    }

    private fun showMessage(message: String, duration: Int = Snackbar.LENGTH_SHORT) {
        if (::content.isInitialized) Snackbar.make(content, message, duration).show()
    }

    private fun addSectionHeading(parent: LinearLayout, title: String, action: String, onAction: () -> Unit) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(2), dp(2), dp(5))
        }
        row.addView(label(title, 18f, Color.WHITE, true), LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(TextView(this).apply {
            text = action
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(224, 147, 255))
            gravity = Gravity.CENTER
            setPadding(dp(13), dp(7), dp(13), dp(7))
            background = rounded(Color.rgb(48, 23, 62), 18, borderColor)
            setOnClickListener { onAction() }
        })
        parent.addView(row)
    }

    private fun addEmptyState(parent: LinearLayout, title: String, description: String) {
        val empty = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(22), dp(30), dp(22), dp(30))
            background = rounded(panelColor, 18, borderColor)
        }
        empty.addView(label(title, 16f, Color.WHITE, true).apply { gravity = Gravity.CENTER })
        empty.addView(label(description, 13f, mutedColor).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(7), 0, 0)
        })
        parent.addView(empty, verticalParams(top = 5, bottom = 12))
    }

    private fun addSettingField(parent: LinearLayout, title: String, input: EditText) {
        parent.addView(label(title, 12f, mutedColor).apply {
            setPadding(0, dp(7), 0, dp(5))
        })
        parent.addView(input, verticalParams(bottom = 5))
    }

    private fun settingsInput(value: String, hint: String) = EditText(this).apply {
        setText(value)
        this.hint = hint
        textSize = 14f
        setTextColor(Color.WHITE)
        setHintTextColor(mutedColor)
        setPadding(dp(12), dp(10), dp(12), dp(10))
        background = rounded(Color.rgb(18, 10, 26), 12, borderColor)
    }

    private fun sectionCard(title: String, description: String, setup: LinearLayout.() -> Unit) =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(13), dp(14), dp(13))
            background = rounded(panelColor, 17, borderColor)
            addView(label(title, 15f, Color.WHITE, true))
            addView(label(description, 11f, mutedColor).apply {
                setPadding(0, dp(4), 0, dp(8))
            })
            setup()
        }

    private fun featureCard(title: String, description: String) =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(15), dp(16), dp(15))
            background = rounded(panelColor, 17, borderColor)
            addView(label(title, 15f, Color.WHITE, true))
            addView(label(description, 12f, mutedColor).apply {
                setPadding(0, dp(6), 0, 0)
            })
        }

    private fun dateBadge(date: String): View {
        val parsedDate = parsePublishedDate(date)?.let { java.util.Date(it) }
        val formatter = SimpleDateFormat("dd MMM", Locale.ENGLISH).apply {
            timeZone = TimeZone.getTimeZone("Asia/Dhaka")
        }
        val day = parsedDate?.let { formatter.format(it).substringBefore(' ') }
            ?: Regex("\\b\\d{1,2}\\b").findAll(date)
                .mapNotNull { it.value.toIntOrNull() }
                .firstOrNull { it in 1..31 }?.toString()
            ?: "•"
        val month = parsedDate?.let { formatter.format(it).substringAfter(' ').uppercase(Locale.ENGLISH) }
            ?: Regex("[A-Za-z]{3,}")
                .find(date)?.value?.take(3)?.uppercase(Locale.ENGLISH)
            ?: "NEW"
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = rounded(Color.rgb(46, 21, 61), 13, Color.rgb(95, 40, 119))
            addView(label(day, 16f, Color.rgb(233, 185, 255), true).apply { gravity = Gravity.CENTER })
            addView(label(month, 8f, mutedColor, true).apply { gravity = Gravity.CENTER })
        }
    }

    private fun categoryChip(category: String): View {
        val color = when {
            category.contains("exam", true) -> orangeColor
            category.contains("semester", true) -> greenColor
            else -> Color.rgb(219, 116, 255)
        }
        return TextView(this).apply {
            text = category.uppercase(Locale.getDefault())
            textSize = 9f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(color)
            gravity = Gravity.CENTER
            setPadding(dp(8), 0, dp(8), 0)
            background = rounded(Color.rgb(45, 26, 56), 10)
        }
    }

    private fun chip(text: String): View = TextView(this).apply {
        this.text = text
        textSize = 10f
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(Color.rgb(232, 169, 255))
        gravity = Gravity.CENTER
        setPadding(dp(10), dp(5), dp(10), dp(5))
        background = rounded(Color.rgb(68, 32, 86), 16, Color.rgb(102, 47, 128))
    }

    private fun statCard(value: String, title: String, color: Int): View =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(6), dp(11), dp(6), dp(10))
            background = rounded(panelColor, 16, borderColor)
            addView(label(value, 18f, color, true).apply { gravity = Gravity.CENTER })
            addView(label(title, 10f, mutedColor).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(3), 0, 0)
            })
        }

    private fun toolbarButton(text: String, description: String, onClick: () -> Unit) =
        TextView(this).apply {
            this.text = text
            contentDescription = description
            textSize = 22f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = rounded(panelColor, 14, borderColor)
            setOnClickListener { onClick() }
        }

    private fun actionButton(text: String, color: Int, onClick: () -> Unit): MaterialButton =
        MaterialButton(this).apply {
            this.text = text
            textSize = 12f
            isAllCaps = false
            setTextColor(Color.WHITE)
            backgroundTintList = android.content.res.ColorStateList.valueOf(color)
            cornerRadius = dp(15)
            insetTop = 0
            insetBottom = 0
            setOnClickListener { onClick() }
        }

    private fun label(text: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
        }

    private fun rounded(color: Int, radiusDp: Int, strokeColor: Int? = null) =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radiusDp).toFloat()
            strokeColor?.let { setStroke(dp(1), it) }
        }

    private fun verticalParams(top: Int = 0, bottom: Int = 0) =
        LinearLayout.LayoutParams(-1, -2).apply {
            if (top > 0) topMargin = dp(top)
            if (bottom > 0) bottomMargin = dp(bottom)
        }

    private fun weightParams(startMargin: Int = 0) =
        LinearLayout.LayoutParams(0, dp(65), 1f).apply {
            if (startMargin > 0) marginStart = dp(startMargin)
        }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
