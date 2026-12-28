package com.example.data.network

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import java.security.KeyStore
import java.util.concurrent.locks.ReentrantReadWriteLock
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlin.concurrent.read
import kotlin.concurrent.write

@Serializable
private data class StoredCookie(
    val hostKey: String,
    val name: String,
    val value: String,
    val expiresAt: Long,
    val domain: String,
    val path: String,
    val secure: Boolean,
    val httpOnly: Boolean,
    val hostOnly: Boolean,
    val persistent: Boolean,
) {
    fun toOkHttpCookie(): Cookie? = try {
        val builder = Cookie.Builder()
            .name(name)
            .value(value)
            .path(path)
            .apply {
                if (hostOnly) hostOnlyDomain(domain) else domain(domain)
                if (secure) secure()
                if (httpOnly) httpOnly()
                if (persistent) expiresAt(expiresAt)
            }
        builder.build()
    } catch (_: Exception) {
        null
    }

    companion object {
        fun fromOkHttp(hostKey: String, cookie: Cookie): StoredCookie = StoredCookie(
            hostKey = hostKey,
            name = cookie.name,
            value = cookie.value,
            expiresAt = cookie.expiresAt,
            domain = cookie.domain,
            path = cookie.path,
            secure = cookie.secure,
            httpOnly = cookie.httpOnly,
            hostOnly = cookie.hostOnly,
            persistent = cookie.persistent,
        )
    }
}

/**
 * Persistent host-scoped cookie jar encrypted at rest with an AES-256-GCM key
 * stored in the Android Keystore. Never logs cookie names or values.
 */
class EncryptedCookieJar(
    context: Context,
    private val json: Json = Json { ignoreUnknownKeys = true },
) : CookieJar {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val lock = ReentrantReadWriteLock()
    private val cookiesByHost = mutableMapOf<String, MutableList<StoredCookie>>()

    init {
        loadFromDisk()
    }

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isEmpty()) return
        val hostKey = url.host.lowercase()
        val now = System.currentTimeMillis()
        lock.write {
            val existing = cookiesByHost.getOrPut(hostKey) { mutableListOf() }
            for (cookie in cookies) {
                existing.removeAll {
                    it.name == cookie.name &&
                        it.domain.equals(cookie.domain, ignoreCase = true) &&
                        it.path == cookie.path
                }
                val isExpired = cookie.persistent && cookie.expiresAt <= now
                if (!isExpired && cookie.value.isNotEmpty()) {
                    existing.add(StoredCookie.fromOkHttp(hostKey, cookie))
                }
            }
            if (existing.isEmpty()) {
                cookiesByHost.remove(hostKey)
            }
            saveToDiskLocked()
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val hostKey = url.host.lowercase()
        val now = System.currentTimeMillis()
        var dirty = false
        val matched = lock.write {
            val stored = cookiesByHost[hostKey] ?: return@write emptyList()
            val valid = mutableListOf<Cookie>()
            val iterator = stored.iterator()
            while (iterator.hasNext()) {
                val entry = iterator.next()
                if (entry.persistent && entry.expiresAt <= now) {
                    iterator.remove()
                    dirty = true
                    continue
                }
                val okCookie = entry.toOkHttpCookie()
                if (okCookie == null) {
                    iterator.remove()
                    dirty = true
                    continue
                }
                if (okCookie.matches(url)) {
                    valid.add(okCookie)
                }
            }
            if (stored.isEmpty()) {
                cookiesByHost.remove(hostKey)
                dirty = true
            }
            if (dirty) {
                saveToDiskLocked()
            }
            valid
        }
        return matched
    }

    fun hasSessionCookie(host: String): Boolean {
        val hostKey = host.lowercase()
        val now = System.currentTimeMillis()
        return lock.read {
            cookiesByHost[hostKey]?.any {
                it.name == SESSION_COOKIE_NAME &&
                    (!it.persistent || it.expiresAt > now) &&
                    it.value.isNotEmpty()
            } == true
        }
    }

    fun clearForHost(host: String) {
        val hostKey = host.lowercase()
        lock.write {
            if (cookiesByHost.remove(hostKey) != null) {
                saveToDiskLocked()
            }
        }
    }

    fun clearAll() {
        lock.write {
            cookiesByHost.clear()
            prefs.edit().remove(KEY_ENCRYPTED_COOKIES).apply()
        }
    }

    private fun loadFromDisk() {
        val encoded = prefs.getString(KEY_ENCRYPTED_COOKIES, null) ?: return
        lock.write {
            try {
                val plain = decrypt(encoded) ?: return@write
                val list = json.decodeFromString<List<StoredCookie>>(plain)
                val now = System.currentTimeMillis()
                cookiesByHost.clear()
                for (cookie in list) {
                    if (cookie.persistent && cookie.expiresAt <= now) continue
                    cookiesByHost.getOrPut(cookie.hostKey.lowercase()) { mutableListOf() }.add(cookie)
                }
            } catch (_: Exception) {
                // Corrupt or invalidated key material: wipe safely instead of crashing.
                cookiesByHost.clear()
                prefs.edit().remove(KEY_ENCRYPTED_COOKIES).apply()
            }
        }
    }

    private fun saveToDiskLocked() {
        try {
            val allPersistent = cookiesByHost.values.flatten()
            if (allPersistent.isEmpty()) {
                prefs.edit().remove(KEY_ENCRYPTED_COOKIES).apply()
                return
            }
            val payload = json.encodeToString(allPersistent)
            val encrypted = encrypt(payload)
            prefs.edit().putString(KEY_ENCRYPTED_COOKIES, encrypted).apply()
        } catch (_: Exception) {
            // Do not crash or log sensitive cookie content on keystore errors.
        }
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encrypt(plainText: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(1 + iv.size + cipherBytes.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(cipherBytes, 0, combined, 1 + iv.size, cipherBytes.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String): String? {
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        if (combined.size < 2) return null
        val ivLen = combined[0].toInt() and 0xFF
        if (ivLen <= 0 || combined.size <= 1 + ivLen) return null
        val iv = combined.copyOfRange(1, 1 + ivLen)
        val cipherBytes = combined.copyOfRange(1 + ivLen, combined.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(128, iv))
        val plainBytes = cipher.doFinal(cipherBytes)
        return String(plainBytes, Charsets.UTF_8)
    }

    companion object {
        const val SESSION_COOKIE_NAME = "fams_session"
        private const val PREFS_NAME = "fams_secure_cookies"
        private const val KEY_ENCRYPTED_COOKIES = "encrypted_jar"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "fams_cookie_jar_aes_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
