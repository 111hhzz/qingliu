package com.qingliu.serial.core.data

import android.content.Context
import com.qingliu.serial.core.model.AppSettings
import com.qingliu.serial.core.model.ChecksumAlgo
import com.qingliu.serial.core.model.DisplayEncoding
import com.qingliu.serial.core.model.HexCase
import com.qingliu.serial.core.model.InputMode
import com.qingliu.serial.core.model.TextEncoding
import com.qingliu.serial.core.model.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class SettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("qingliu_settings", Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<AppSettings> = _settings
    private val _favorites = MutableStateFlow(readFavorites())
    val favorites: StateFlow<Set<String>> = _favorites

    private fun read(): AppSettings = AppSettings(
        onboarded = prefs.getBoolean("onboarded", false),
        previewNormal = prefs.getBoolean("previewNormal", true),
        defaultInputMode = enumOr(prefs.getString("defaultInputMode", null), InputMode.HEX),
        defaultEncoding = enumOr(prefs.getString("defaultEncoding", null), TextEncoding.UTF8),
        displayEncoding = enumOr(prefs.getString("displayEncoding", null), DisplayEncoding.AUTO),
        defaultChecksum = enumOr(prefs.getString("defaultChecksum", null), ChecksumAlgo.NONE),
        minGapMs = prefs.getInt("minGapMs", 100),
        cooldownMs = prefs.getInt("cooldownMs", 800),
        retentionDays = prefs.getInt("retentionDays", 30),
        retentionSessions = prefs.getInt("retentionSessions", 200),
        autoReconnect = prefs.getBoolean("autoReconnect", true),
        foregroundService = prefs.getBoolean("foregroundService", true),
        hexCase = enumOr(prefs.getString("hexCase", null), HexCase.UPPER),
        theme = enumOr(prefs.getString("theme", null), ThemeMode.SYSTEM)
    )

    fun update(transform: (AppSettings) -> AppSettings): AppSettings {
        val next = transform(_settings.value)
        prefs.edit()
            .putBoolean("onboarded", next.onboarded)
            .putBoolean("previewNormal", next.previewNormal)
            .putString("defaultInputMode", next.defaultInputMode.name)
            .putString("defaultEncoding", next.defaultEncoding.name)
            .putString("displayEncoding", next.displayEncoding.name)
            .putString("defaultChecksum", next.defaultChecksum.name)
            .putInt("minGapMs", next.minGapMs)
            .putInt("cooldownMs", next.cooldownMs)
            .putInt("retentionDays", next.retentionDays)
            .putInt("retentionSessions", next.retentionSessions)
            .putBoolean("autoReconnect", next.autoReconnect)
            .putBoolean("foregroundService", next.foregroundService)
            .putString("hexCase", next.hexCase.name)
            .putString("theme", next.theme.name)
            .apply()
        _settings.value = next
        return next
    }

    private fun readFavorites(): Set<String> =
        prefs.getStringSet("favoriteDevices", emptySet())?.toSet() ?: emptySet()

    /** 收藏 / 取消收藏设备（按 MAC 记录），返回操作后是否已收藏。 */
    fun toggleFavorite(macKey: String): Boolean {
        val key = macKey.uppercase()
        val cur = _favorites.value
        val next = if (key in cur) cur - key else cur + key
        prefs.edit().putStringSet("favoriteDevices", next).apply()
        _favorites.value = next
        return key in next
    }

    fun readRaw(key: String): String? = prefs.getString(key, null)

    fun writeRaw(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }

    private inline fun <reified T : Enum<T>> enumOr(name: String?, fallback: T): T {
        if (name == null) return fallback
        return try { enumValueOf<T>(name) } catch (e: Exception) { fallback }
    }
}
