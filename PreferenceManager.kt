package com.example.studentaihelper.settings

import android.content.Context
import android.content.SharedPreferences
import com.example.studentaihelper.BuildConfig

class PreferenceManager(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences(Constants.PREF_NAME, Context.MODE_PRIVATE)

    var isFirstRun: Boolean
        get() = prefs.getBoolean(Constants.KEY_FIRST_RUN, true)
        set(value) = prefs.edit().putBoolean(Constants.KEY_FIRST_RUN, value).apply()

    var checkIntervalMinutes: Int
        get() = if (prefs.contains(Constants.KEY_CHECK_INTERVAL_MINUTES)) {
            prefs.getInt(Constants.KEY_CHECK_INTERVAL_MINUTES, 60)
        } else if (prefs.contains(Constants.KEY_CHECK_INTERVAL_HOURS)) {
            prefs.getInt(Constants.KEY_CHECK_INTERVAL_HOURS, 6) * 60
        } else {
            15
        }
        set(value) = prefs.edit()
            .putInt(Constants.KEY_CHECK_INTERVAL_MINUTES, value)
            .remove(Constants.KEY_CHECK_INTERVAL_HOURS)
            .apply()

    var isNotificationsEnabled: Boolean
        get() = prefs.getBoolean(Constants.KEY_NOTIFICATIONS_ENABLED, true)
        set(value) = prefs.edit().putBoolean(Constants.KEY_NOTIFICATIONS_ENABLED, value).apply()

    var isAiEnabled: Boolean
        get() = prefs.getBoolean(Constants.KEY_AI_ENABLED, true)
        set(value) = prefs.edit().putBoolean(Constants.KEY_AI_ENABLED, value).apply()

    var apiKey: String
        get() {
            val savedKey = prefs.getString(Constants.KEY_API_KEY, "") ?: ""
            return if (savedKey.isNotEmpty()) savedKey else BuildConfig.GEMINI_API_KEY
        }
        set(value) = prefs.edit().putString(Constants.KEY_API_KEY, value).apply()

    var isTestModeEnabled: Boolean
        get() = prefs.getBoolean(Constants.KEY_TEST_MODE_ENABLED, false)
        set(value) = prefs.edit().putBoolean(Constants.KEY_TEST_MODE_ENABLED, value).apply()

    var institutionName: String
        get() = prefs.getString(Constants.KEY_INSTITUTION_NAME, "BUBT") ?: "BUBT"
        set(value) = prefs.edit().putString(Constants.KEY_INSTITUTION_NAME, value.trim()).apply()

    var noticeBoardUrl: String
        get() = prefs.getString(Constants.KEY_NOTICE_BOARD_URL, Constants.BUBT_NOTICE_URL)
            ?: Constants.BUBT_NOTICE_URL
        set(value) = prefs.edit().putString(Constants.KEY_NOTICE_BOARD_URL, value.trim()).apply()
}
