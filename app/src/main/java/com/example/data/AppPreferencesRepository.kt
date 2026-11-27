package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Lightweight SharedPreferences storage for range-officer display settings:
 * - Light / Dark theme mode
 * - Keep screen on (FLAG_KEEP_SCREEN_ON)
 * - WebView text zoom percentage (80%..150%)
 */
class AppPreferencesRepository(context: Context) {
  private val prefs =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  private val _keepScreenOn = MutableStateFlow(prefs.getBoolean(KEY_KEEP_SCREEN_ON, false))
  val keepScreenOn: StateFlow<Boolean> = _keepScreenOn.asStateFlow()

  private val _isLightMode = MutableStateFlow(prefs.getBoolean(KEY_LIGHT_MODE, false))
  val isLightMode: StateFlow<Boolean> = _isLightMode.asStateFlow()

  private val _webTextZoom =
    MutableStateFlow(prefs.getInt(KEY_WEB_TEXT_ZOOM, DEFAULT_TEXT_ZOOM).coerceIn(MIN_TEXT_ZOOM, MAX_TEXT_ZOOM))
  val webTextZoom: StateFlow<Int> = _webTextZoom.asStateFlow()

  fun setKeepScreenOn(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_KEEP_SCREEN_ON, enabled).apply()
    _keepScreenOn.value = enabled
  }

  fun setLightMode(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_LIGHT_MODE, enabled).apply()
    _isLightMode.value = enabled
  }

  fun setWebTextZoom(percent: Int) {
    val clamped = percent.coerceIn(MIN_TEXT_ZOOM, MAX_TEXT_ZOOM)
    prefs.edit().putInt(KEY_WEB_TEXT_ZOOM, clamped).apply()
    _webTextZoom.value = clamped
  }

  companion object {
    const val MIN_TEXT_ZOOM = 80
    const val MAX_TEXT_ZOOM = 150
    const val DEFAULT_TEXT_ZOOM = 100

    private const val PREFS_NAME = "ipsc_offline_prefs"
    private const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
    private const val KEY_LIGHT_MODE = "light_mode"
    private const val KEY_WEB_TEXT_ZOOM = "web_text_zoom"
  }
}
