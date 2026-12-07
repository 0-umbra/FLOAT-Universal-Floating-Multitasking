package com.floating.multitasking.permissions

import android.content.Context

/** Remembers an explicit user report that this firmware does not expose the per-app overlay control. */
class OverlayCompatibilityPreference(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    fun userReportedMissingControl(): Boolean = preferences.getBoolean(KEY_MISSING_CONTROL, false)

    fun settingsActionPreviouslyOpened(): Boolean = preferences.getBoolean(KEY_SETTINGS_OPENED, false)

    fun markSettingsActionOpened(): Boolean = preferences.edit().putBoolean(KEY_SETTINGS_OPENED, true).commit()

    fun clearSettingsActionOpened(): Boolean = preferences.edit().remove(KEY_SETTINGS_OPENED).commit()

    fun markControlUnavailable(): Boolean = preferences.edit().putBoolean(KEY_MISSING_CONTROL, true).commit()

    fun clearReport(): Boolean = preferences.edit().remove(KEY_MISSING_CONTROL).commit()

    private companion object {
        const val FILE_NAME = "overlay_compatibility"
        const val KEY_MISSING_CONTROL = "user_reported_missing_control"
        const val KEY_SETTINGS_OPENED = "overlay_settings_action_opened"
    }
}
