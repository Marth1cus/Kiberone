package com.kiberzapis.app.data.local

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.nio.ByteBuffer
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import java.util.UUID
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

private val Context.sessionDataStore by preferencesDataStore(name = "session")

internal data class AccessCredentials(val generation: String, val token: String)

@Singleton
class SessionManager @Inject constructor(@ApplicationContext private val context: Context) {
    private val userIdKey = longPreferencesKey("user_id")
    private val accessTokenKey = stringPreferencesKey("access_token_encrypted")
    private val refreshTokenKey = stringPreferencesKey("refresh_token_encrypted")
    private val generationKey = stringPreferencesKey("session_generation")
    private val themeModeKey = stringPreferencesKey("theme_mode")

    val userId: Flow<Long?> = context.sessionDataStore.data.map { preferences ->
        preferences[userIdKey]?.takeIf { it > 0 && preferences[refreshTokenKey] != null }
    }

    val themeMode: Flow<String> = context.sessionDataStore.data.map { preferences ->
        preferences[themeModeKey]?.takeIf { it in setOf("SYSTEM", "LIGHT", "DARK") } ?: "SYSTEM"
    }

    suspend fun saveThemeMode(value: String) {
        require(value in setOf("SYSTEM", "LIGHT", "DARK"))
        context.sessionDataStore.edit { it[themeModeKey] = value }
    }

    suspend fun saveTokens(userId: Long, accessToken: String, refreshToken: String) {
        context.sessionDataStore.edit {
            it[userIdKey] = userId
            it[generationKey] = UUID.randomUUID().toString()
            it[accessTokenKey] = TokenCipher.encrypt(accessToken)
            it[refreshTokenKey] = TokenCipher.encrypt(refreshToken)
        }
    }

    internal suspend fun accessCredentials(): AccessCredentials? {
        val preferences = context.sessionDataStore.data.first()
        val token = preferences[accessTokenKey]?.let(TokenCipher::decrypt) ?: return null
        return AccessCredentials(preferences[generationKey] ?: "legacy", token)
    }

    internal suspend fun replaceTokens(generation: String, accessToken: String, refreshToken: String): Boolean {
        var changed = false
        context.sessionDataStore.edit { settings ->
            if (settings[refreshTokenKey] != null && (settings[generationKey] ?: "legacy") == generation) {
                settings[accessTokenKey] = TokenCipher.encrypt(accessToken)
                settings[refreshTokenKey] = TokenCipher.encrypt(refreshToken)
                changed = true
            }
        }
        return changed
    }

    suspend fun refreshToken(generation: String? = null): String? {
        val settings = context.sessionDataStore.data.first()
        if (generation != null && (settings[generationKey] ?: "legacy") != generation) return null
        return settings[refreshTokenKey]?.let(TokenCipher::decrypt)
    }

    suspend fun clear(generation: String? = null) {
        context.sessionDataStore.edit { settings ->
            if (generation == null || (settings[generationKey] ?: "legacy") == generation) {
                settings.remove(userIdKey)
                settings.remove(generationKey)
                settings.remove(accessTokenKey)
                settings.remove(refreshTokenKey)
            }
        }
    }
}

private object TokenCipher {
    private const val ANDROID_KEY_STORE = "AndroidKeyStore"
    private const val ALIAS = "com.kiberzapis.app.session"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    fun encrypt(value: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        val packed = ByteBuffer.allocate(1 + cipher.iv.size + encrypted.size)
            .put(cipher.iv.size.toByte())
            .put(cipher.iv)
            .put(encrypted)
            .array()
        return Base64.encodeToString(packed, Base64.NO_WRAP)
    }

    fun decrypt(value: String): String? = runCatching {
        val packed = Base64.decode(value, Base64.NO_WRAP)
        val buffer = ByteBuffer.wrap(packed)
        val iv = ByteArray(buffer.get().toInt())
        buffer.get(iv)
        val encrypted = ByteArray(buffer.remaining())
        buffer.get(encrypted)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, iv))
        String(cipher.doFinal(encrypted), Charsets.UTF_8)
    }.getOrNull()

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
        (keyStore.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE)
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
}
