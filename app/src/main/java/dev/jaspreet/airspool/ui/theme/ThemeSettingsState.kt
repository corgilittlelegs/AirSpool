package dev.jaspreet.airspool.ui.theme

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(val storageKey: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromStorageKey(key: String?): ThemeMode =
            entries.firstOrNull { it.storageKey == key } ?: SYSTEM
    }
}

data class ThemeSettings(
    val mode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
)

/** App-private persistent theme preferences, matching ClientAccessSettingsState. */
object ThemeSettingsState {
    private const val PREFS_NAME = "airspool_theme"
    private const val KEY_MODE = "theme_mode"
    private const val KEY_DYNAMIC_COLOR = "dynamic_color"

    private val lock = Any()
    private val _settings = MutableStateFlow(ThemeSettings())
    val settings: StateFlow<ThemeSettings> = _settings.asStateFlow()

    @Volatile private var initialized = false
    private var appContext: Context? = null

    fun initialize(context: Context) {
        if (initialized) return
        synchronized(lock) {
            if (initialized) return
            appContext = context.applicationContext
            val prefs = appContext!!.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val mode = ThemeMode.fromStorageKey(prefs.getString(KEY_MODE, ThemeMode.SYSTEM.storageKey))
            val dynamicColor = prefs.getBoolean(KEY_DYNAMIC_COLOR, true)
            _settings.value = ThemeSettings(mode = mode, dynamicColor = dynamicColor)
            initialized = true
        }
    }

    fun setMode(mode: ThemeMode) = update { it.copy(mode = mode) }

    fun setDynamicColor(enabled: Boolean) = update { it.copy(dynamicColor = enabled) }

    private fun update(transform: (ThemeSettings) -> ThemeSettings) {
        synchronized(lock) {
            val next = transform(_settings.value)
            _settings.value = next
            appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                ?.edit()
                ?.putString(KEY_MODE, next.mode.storageKey)
                ?.putBoolean(KEY_DYNAMIC_COLOR, next.dynamicColor)
                ?.apply()
        }
    }
}
