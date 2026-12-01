package id.enzy.lokerradar.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val Context.settingsStore by preferencesDataStore(name = "lokerradar_settings")

class SecurePreferences(private val context: Context) {
    private val encryptedKey = stringPreferencesKey("tavily_api_key_enc")
    private val intervalKey = intPreferencesKey("scan_interval_hours")
    private val queryCursorKey = intPreferencesKey("query_cursor")
    private val locationKey = stringPreferencesKey("preferred_location")
    private val radiusKey = intPreferencesKey("search_radius_km")
    private val themeKey = stringPreferencesKey("theme_mode")

    suspend fun saveApiKey(value: String) {
        val encrypted = if (value.isBlank()) "" else SecretBox.encrypt(value.trim())
        context.settingsStore.edit { it[encryptedKey] = encrypted }
    }

    suspend fun getApiKey(): String {
        val value = context.settingsStore.data.first()[encryptedKey].orEmpty()
        if (value.isBlank()) return ""
        return runCatching { SecretBox.decrypt(value) }.getOrDefault("")
    }

    suspend fun setInterval(hours: Int) {
        context.settingsStore.edit { it[intervalKey] = hours.coerceIn(3, 24) }
    }

    suspend fun getInterval(): Int = context.settingsStore.data.first()[intervalKey] ?: 6

    suspend fun getQueryCursor(): Int = context.settingsStore.data.first()[queryCursorKey] ?: 0

    suspend fun setQueryCursor(value: Int) {
        context.settingsStore.edit { it[queryCursorKey] = value.coerceAtLeast(0) }
    }

    suspend fun setLocation(value: String) {
        context.settingsStore.edit { it[locationKey] = value.trim() }
    }

    suspend fun getLocation(): String = context.settingsStore.data.first()[locationKey]
        ?: "Kabupaten Jeneponto, Sulawesi Selatan"

    suspend fun setRadius(value: Int) {
        context.settingsStore.edit { it[radiusKey] = value }
    }

    suspend fun getRadius(): Int = context.settingsStore.data.first()[radiusKey] ?: 50

    suspend fun setTheme(value: String) {
        context.settingsStore.edit { it[themeKey] = value }
    }

    suspend fun getTheme(): String = context.settingsStore.data.first()[themeKey] ?: "system"
}

/** Encrypts the API key at rest with an Android Keystore AES-GCM key. */
private object SecretBox {
    private const val ALIAS = "lokerradar_local_secret_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = store.getKey(ALIAS, null) as? SecretKey
        if (existing != null) return existing
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val combined = cipher.iv + encrypted
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    fun decrypt(encoded: String): String {
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        require(combined.size > 12) { "Encrypted API key is invalid" }
        val iv = combined.copyOfRange(0, 12)
        val ciphertext = combined.copyOfRange(12, combined.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
        return cipher.doFinal(ciphertext).toString(Charsets.UTF_8)
    }
}
