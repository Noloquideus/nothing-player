package dev.noloquideus.nothingplayer.settings

import android.content.Context
import android.content.SharedPreferences


class PlaybackPreferences(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)


    fun rememberPosition(): Boolean = preferences.getBoolean(REMEMBER_POSITION, true)


    fun pauseOnDisconnect(): Boolean = preferences.getBoolean(PAUSE_ON_DISCONNECT, true)


    fun resumeAfterRestart(): Boolean = preferences.getBoolean(RESUME_AFTER_RESTART, false)


    fun setRememberPosition(value: Boolean) {
        preferences.edit().putBoolean(REMEMBER_POSITION, value).apply()
    }


    fun setPauseOnDisconnect(value: Boolean) {
        preferences.edit().putBoolean(PAUSE_ON_DISCONNECT, value).apply()
    }


    fun setResumeAfterRestart(value: Boolean) {
        preferences.edit().putBoolean(RESUME_AFTER_RESTART, value).apply()
    }


    fun register(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        preferences.registerOnSharedPreferenceChangeListener(listener)
    }


    fun unregister(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        preferences.unregisterOnSharedPreferenceChangeListener(listener)
    }


    companion object {
        const val PREFS = "playback_preferences"
        const val REMEMBER_POSITION = "remember_position"
        const val PAUSE_ON_DISCONNECT = "pause_on_disconnect"
        const val RESUME_AFTER_RESTART = "resume_after_restart"
    }
}
