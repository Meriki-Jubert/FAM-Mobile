package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.focus.FocusClockUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.net.URI

private val Context.famsDataStore: DataStore<Preferences> by preferencesDataStore(name = "fams_prefs")

enum class ThemeMode(val wireValue: String) {
    AUTO("auto"),
    LIGHT("light"),
    DARK("dark");

    fun next(): ThemeMode = when (this) {
        AUTO -> LIGHT
        LIGHT -> DARK
        DARK -> AUTO
    }

    companion object {
        fun fromWire(value: String?): ThemeMode =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: AUTO
    }
}

object ServerUrlNormalizer {
    const val DEFAULT_SERVER_URL = "https://192.168.1.60:8443"

    /**
     * Trims whitespace, removes trailing slashes, and validates that the URL uses https://
     * with a valid non-empty host (and optional valid port). Returns null if invalid.
     */
    fun normalizeAndValidate(raw: String): String? {
        val trimmed = raw.trim().trimEnd('/')
        if (trimmed.isEmpty()) return null
        if (!trimmed.startsWith("https://", ignoreCase = true)) return null
        if (trimmed.any { it.isWhitespace() }) return null

        val uri = try {
            URI(trimmed)
        } catch (_: Exception) {
            return null
        }

        if (!"https".equals(uri.scheme, ignoreCase = true)) return null
        val host = uri.host ?: return null
        if (host.isBlank()) return null
        if (uri.userInfo != null || uri.query != null || uri.fragment != null) return null
        val port = uri.port
        if (port != -1 && port !in 1..65535) return null

        val cleanPath = uri.rawPath?.trimEnd('/').orEmpty()
        val hostPart = if (host.contains(":") && !host.startsWith("[")) "[$host]" else host
        val portPart = if (port != -1) ":$port" else ""
        return "https://$hostPart$portPart$cleanPath"
    }

    fun hostOf(normalizedUrl: String): String? = try {
        URI(normalizedUrl).host?.lowercase()
    } catch (_: Exception) {
        null
    }
}

class AppPreferences(private val context: Context) {
    private val serverUrlKey = stringPreferencesKey("server_url")
    private val themeModeKey = stringPreferencesKey("theme_mode")
    private val seenNotificationIdsKey = stringSetPreferencesKey("seen_notification_ids")
    private val notificationsBaselineSeededKey = booleanPreferencesKey("notifications_baseline_seeded")
    private val lastPromptedCheckinKey = stringPreferencesKey("last_prompted_checkin_key")

    val serverUrlFlow: Flow<String> = context.famsDataStore.data.map { prefs ->
        prefs[serverUrlKey]?.let { ServerUrlNormalizer.normalizeAndValidate(it) }
            ?: ServerUrlNormalizer.DEFAULT_SERVER_URL
    }

    val themeModeFlow: Flow<ThemeMode> = context.famsDataStore.data.map { prefs ->
        ThemeMode.fromWire(prefs[themeModeKey])
    }

    suspend fun getServerUrl(): String = serverUrlFlow.first()

    suspend fun setServerUrl(rawUrl: String): String? {
        val normalized = ServerUrlNormalizer.normalizeAndValidate(rawUrl) ?: return null
        context.famsDataStore.edit { prefs ->
            prefs[serverUrlKey] = normalized
        }
        return normalized
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.famsDataStore.edit { prefs ->
            prefs[themeModeKey] = mode.wireValue
        }
    }

    suspend fun getSeenNotificationIds(): Set<String> =
        context.famsDataStore.data.first()[seenNotificationIdsKey].orEmpty()

    suspend fun isNotificationsBaselineSeeded(): Boolean =
        context.famsDataStore.data.first()[notificationsBaselineSeededKey] ?: false

    suspend fun markNotificationsSeen(ids: Collection<String>, markBaselineSeeded: Boolean = true) {
        context.famsDataStore.edit { prefs ->
            val current = prefs[seenNotificationIdsKey].orEmpty()
            prefs[seenNotificationIdsKey] = FocusClockUtils.mergeSeenIds(current, ids)
            if (markBaselineSeeded) {
                prefs[notificationsBaselineSeededKey] = true
            }
        }
    }

    suspend fun clearNotificationTracking() {
        context.famsDataStore.edit { prefs ->
            prefs.remove(seenNotificationIdsKey)
            prefs.remove(notificationsBaselineSeededKey)
            prefs.remove(lastPromptedCheckinKey)
        }
    }

    suspend fun getLastPromptedCheckinKey(): String? =
        context.famsDataStore.data.first()[lastPromptedCheckinKey]

    suspend fun setLastPromptedCheckinKey(key: String?) {
        context.famsDataStore.edit { prefs ->
            if (key.isNullOrBlank()) prefs.remove(lastPromptedCheckinKey)
            else prefs[lastPromptedCheckinKey] = key
        }
    }
}
