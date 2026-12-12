package com.instinct.callloop.data

import android.content.Context
import android.content.SharedPreferences
import com.instinct.callloop.model.LoopConfig
import com.instinct.callloop.model.LoopScreenMode
import com.instinct.callloop.model.ThemeMode
import com.instinct.callloop.model.TimerMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class PreferencesManager(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _config = MutableStateFlow(loadConfig())
    val config: StateFlow<LoopConfig> = _config.asStateFlow()

    fun loadConfig(): LoopConfig {
        return LoopConfig(
            phoneNumber = prefs.getString(KEY_NUMBER, "") ?: "",
            intervalMinutes = prefs.getFloat(KEY_INTERVAL, 3.0f).toDouble(),
            timerMode = runCatching {
                TimerMode.valueOf(prefs.getString(KEY_TIMER_MODE, TimerMode.ON_CALL_START.name)!!)
            }.getOrDefault(TimerMode.ON_CALL_START),
            maxCalls = prefs.getInt(KEY_MAX_CALLS, 0),
            dataCheckEnabled = prefs.getBoolean(KEY_DATA_CHECK, false),
            autoCutEnabled = prefs.getBoolean(KEY_AUTO_CUT, false),
            autoMuteEnabled = prefs.getBoolean(KEY_AUTO_MUTE, false),
            autoSpeakerEnabled = prefs.getBoolean(KEY_AUTO_SPEAKER, false),
            autoHoldEnabled = prefs.getBoolean(KEY_AUTO_HOLD, false),
            autoStartOnBoot = prefs.getBoolean(KEY_AUTO_BOOT, false),
            loopScreenMode = runCatching {
                LoopScreenMode.valueOf(prefs.getString(KEY_LOOP_SCREEN_MODE, LoopScreenMode.FULL_CARD.name)!!)
            }.getOrDefault(LoopScreenMode.FULL_CARD),
            themeMode = runCatching {
                ThemeMode.valueOf(prefs.getString(KEY_THEME_MODE, ThemeMode.DARK.name)!!)
            }.getOrDefault(ThemeMode.DARK),
            commandBoxEnabled = prefs.getBoolean(KEY_COMMAND_BOX, false),
            commandBoxText = prefs.getString(KEY_COMMAND_TEXT, "") ?: ""
        )
    }

    fun updateConfig(transform: (LoopConfig) -> LoopConfig) {
        val updated = transform(_config.value)
        _config.value = updated
        saveConfig(updated)
    }

    private fun saveConfig(c: LoopConfig) {
        prefs.edit()
            .putString(KEY_NUMBER, c.phoneNumber)
            .putFloat(KEY_INTERVAL, c.intervalMinutes.toFloat())
            .putString(KEY_TIMER_MODE, c.timerMode.name)
            .putInt(KEY_MAX_CALLS, c.maxCalls)
            .putBoolean(KEY_DATA_CHECK, c.dataCheckEnabled)
            .putBoolean(KEY_AUTO_CUT, c.autoCutEnabled)
            .putBoolean(KEY_AUTO_MUTE, c.autoMuteEnabled)
            .putBoolean(KEY_AUTO_SPEAKER, c.autoSpeakerEnabled)
            .putBoolean(KEY_AUTO_HOLD, c.autoHoldEnabled)
            .putBoolean(KEY_AUTO_BOOT, c.autoStartOnBoot)
            .putString(KEY_LOOP_SCREEN_MODE, c.loopScreenMode.name)
            .putString(KEY_THEME_MODE, c.themeMode.name)
            .putBoolean(KEY_COMMAND_BOX, c.commandBoxEnabled)
            .putString(KEY_COMMAND_TEXT, c.commandBoxText)
            .apply()
    }

    fun wasLoopRunningBeforeReboot(): Boolean = prefs.getBoolean(KEY_WAS_RUNNING, false)

    fun setLoopRunningFlag(running: Boolean) {
        prefs.edit().putBoolean(KEY_WAS_RUNNING, running).apply()
    }

    companion object {
        private const val PREFS_NAME = "call_loop_dialer_prefs"
        private const val KEY_NUMBER = "phone_number"
        private const val KEY_INTERVAL = "interval_minutes"
        private const val KEY_TIMER_MODE = "timer_mode"
        private const val KEY_MAX_CALLS = "max_calls"
        private const val KEY_DATA_CHECK = "data_check"
        private const val KEY_AUTO_CUT = "auto_cut"
        private const val KEY_AUTO_MUTE = "auto_mute"
        private const val KEY_AUTO_SPEAKER = "auto_speaker"
        private const val KEY_AUTO_HOLD = "auto_hold"
        private const val KEY_AUTO_BOOT = "auto_boot"
        private const val KEY_LOOP_SCREEN_MODE = "loop_screen_mode"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_COMMAND_BOX = "command_box"
        private const val KEY_COMMAND_TEXT = "command_text"
        private const val KEY_WAS_RUNNING = "was_running"

        @Volatile
        private var instance: PreferencesManager? = null

        fun getInstance(context: Context): PreferencesManager {
            return instance ?: synchronized(this) {
                instance ?: PreferencesManager(context).also { instance = it }
            }
        }
    }
}
