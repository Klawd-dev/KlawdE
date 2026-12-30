package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemePalette
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.klawdEDataStore by preferencesDataStore(name = "klawde_prefs")

data class UserPreferences(
    val hasAuthToken: Boolean = false,
    val amoledDark: Boolean = true,
    val dynamicColor: Boolean = false,
    val palette: ThemePalette = ThemePalette.VOLT_INDIGO,
    val roundingThreshold: Float = 4.6f,
    val instantLaunchMyId: Boolean = false,
)

class AppPreferences(
    private val context: Context,
    private val tokenCipher: TokenCipher = TokenCipher(),
) {

    private object Keys {
        val AMOLED_DARK = booleanPreferencesKey("amoled_dark")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val PALETTE = stringPreferencesKey("theme_palette")
        val ROUNDING_THRESHOLD = floatPreferencesKey("rounding_threshold")
        val ENCRYPTED_TOKEN = stringPreferencesKey("encrypted_auth_token")
        val ENCRYPTED_COOKIES = stringPreferencesKey("encrypted_session_cookies")
        val INSTANT_LAUNCH_MYID = booleanPreferencesKey("instant_launch_myid")
    }

    val preferences: Flow<UserPreferences> = context.klawdEDataStore.data.map { prefs ->
        UserPreferences(
            hasAuthToken = !prefs[Keys.ENCRYPTED_TOKEN].isNullOrBlank() ||
                !prefs[Keys.ENCRYPTED_COOKIES].isNullOrBlank(),
            amoledDark = prefs[Keys.AMOLED_DARK] ?: true,
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
            palette = prefs[Keys.PALETTE]
                ?.let { name -> runCatching { ThemePalette.valueOf(name) }.getOrNull() }
                ?: ThemePalette.VOLT_INDIGO,
            roundingThreshold = prefs[Keys.ROUNDING_THRESHOLD] ?: 4.6f,
            instantLaunchMyId = prefs[Keys.INSTANT_LAUNCH_MYID] ?: false,
        )
    }

    suspend fun getDecryptedToken(): String? {
        val encoded = context.klawdEDataStore.data.first()[Keys.ENCRYPTED_TOKEN] ?: return null
        return tokenCipher.decrypt(encoded)
    }

    suspend fun getDecryptedCookies(): String? {
        val encoded = context.klawdEDataStore.data.first()[Keys.ENCRYPTED_COOKIES] ?: return null
        return tokenCipher.decrypt(encoded)
    }

    suspend fun saveEncryptedToken(plainToken: String, rawCookies: String? = null) {
        val encryptedToken = tokenCipher.encrypt(plainToken)
        val encryptedCookies = rawCookies?.takeIf { it.isNotBlank() }?.let { tokenCipher.encrypt(it) }
        context.klawdEDataStore.edit {
            it[Keys.ENCRYPTED_TOKEN] = encryptedToken
            if (encryptedCookies != null) {
                it[Keys.ENCRYPTED_COOKIES] = encryptedCookies
            }
        }
    }

    suspend fun clearSession() {
        context.klawdEDataStore.edit {
            it.remove(Keys.ENCRYPTED_TOKEN)
            it.remove(Keys.ENCRYPTED_COOKIES)
        }
    }

    suspend fun setAmoledDark(enabled: Boolean) {
        context.klawdEDataStore.edit { it[Keys.AMOLED_DARK] = enabled }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.klawdEDataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setPalette(palette: ThemePalette) {
        context.klawdEDataStore.edit { it[Keys.PALETTE] = palette.name }
    }

    suspend fun setRoundingThreshold(threshold: Float) {
        context.klawdEDataStore.edit { it[Keys.ROUNDING_THRESHOLD] = threshold }
    }

    suspend fun setInstantLaunchMyId(enabled: Boolean) {
        context.klawdEDataStore.edit { it[Keys.INSTANT_LAUNCH_MYID] = enabled }
    }
}
