package com.ferhat.aodeventprogress

import android.content.Context
import android.content.SharedPreferences

/** How the bar looks. Used for the preview and for real events. */
data class DisplaySettings(
    val theme: BarTheme = BarTheme.GRAY,
    val mode: DisplayMode = DisplayMode.DETAILED,
    val samsungMode: SamsungNowBarMode = SamsungNowBarMode.TEXT_BAR,
    val thickness: BarThickness = BarThickness.THICK,
)

/** Saved choices. Unknown or broken values fall back to the defaults instead of crashing. */
class SettingsStore(private val prefs: SharedPreferences) {

    constructor(context: Context) : this(
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    )

    var autoEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTO, false)
        set(value) = prefs.edit().putBoolean(KEY_AUTO, value).apply()

    var display: DisplaySettings
        get() {
            val defaults = DisplaySettings()
            return DisplaySettings(
                theme = enumOrDefault(KEY_THEME, defaults.theme),
                mode = enumOrDefault(KEY_MODE, defaults.mode),
                samsungMode = enumOrDefault(KEY_SAMSUNG, defaults.samsungMode),
                thickness = enumOrDefault(KEY_THICKNESS, defaults.thickness),
            )
        }
        set(value) = prefs.edit()
            .putString(KEY_THEME, value.theme.name)
            .putString(KEY_MODE, value.mode.name)
            .putString(KEY_SAMSUNG, value.samsungMode.name)
            .putString(KEY_THICKNESS, value.thickness.name)
            .apply()

    private inline fun <reified T : Enum<T>> enumOrDefault(key: String, default: T): T {
        val stored = try {
            prefs.getString(key, null)
        } catch (_: ClassCastException) {
            null
        }
        return enumValues<T>().firstOrNull { it.name == stored } ?: default
    }

    companion object {
        const val PREFS_NAME = "settings"
        const val KEY_AUTO = "auto_enabled"
        const val KEY_THEME = "theme"
        const val KEY_MODE = "mode"
        const val KEY_SAMSUNG = "samsung_mode"
        const val KEY_THICKNESS = "thickness"
    }
}
