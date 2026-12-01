package com.example.security

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.crypto.SecretKey

private val Context.noteberryDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "noteberry_preferences"
)

data class AppSecurityPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val pinHash: String? = null,
    val pinSalt: String? = null,
    val biometricEnabled: Boolean = false,
    val lockOnBackground: Boolean = true,
    val autoSyncEnabled: Boolean = true,
    val lastSyncEpochMs: Long = 0L,
    val wrappedVaultKey: String? = null,
    val wrappedVaultKeyIv: String? = null,
    val vaultUserId: String? = null
) {
    val isPinEnabled: Boolean get() = !pinHash.isNullOrBlank() && !pinSalt.isNullOrBlank()
    val hasLocalVaultKey: Boolean get() = !wrappedVaultKey.isNullOrBlank() && !wrappedVaultKeyIv.isNullOrBlank()
}

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val LOCK_ON_BACKGROUND = booleanPreferencesKey("lock_on_background")
        val AUTO_SYNC_ENABLED = booleanPreferencesKey("auto_sync_enabled")
        val LAST_SYNC_MS = longPreferencesKey("last_sync_ms")
        val WRAPPED_VAULT_KEY = stringPreferencesKey("wrapped_vault_key")
        val WRAPPED_VAULT_KEY_IV = stringPreferencesKey("wrapped_vault_key_iv")
        val VAULT_USER_ID = stringPreferencesKey("vault_user_id")
    }

    val preferencesFlow: Flow<AppSecurityPreferences> = context.noteberryDataStore.data.map { prefs ->
        val rawTheme = prefs[Keys.THEME_MODE]
        val theme = ThemeMode.entries.firstOrNull { it.name == rawTheme } ?: ThemeMode.SYSTEM
        AppSecurityPreferences(
            themeMode = theme,
            pinHash = prefs[Keys.PIN_HASH],
            pinSalt = prefs[Keys.PIN_SALT],
            biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false,
            lockOnBackground = prefs[Keys.LOCK_ON_BACKGROUND] ?: true,
            autoSyncEnabled = prefs[Keys.AUTO_SYNC_ENABLED] ?: true,
            lastSyncEpochMs = prefs[Keys.LAST_SYNC_MS] ?: 0L,
            wrappedVaultKey = prefs[Keys.WRAPPED_VAULT_KEY],
            wrappedVaultKeyIv = prefs[Keys.WRAPPED_VAULT_KEY_IV],
            vaultUserId = prefs[Keys.VAULT_USER_ID]
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.noteberryDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun savePin(pin: String) {
        val salt = VaultCryptoManager.generateSaltBase64(16)
        val hash = VaultCryptoManager.hashPin(pin, salt)
        context.noteberryDataStore.edit { prefs ->
            prefs[Keys.PIN_SALT] = salt
            prefs[Keys.PIN_HASH] = hash
        }
    }

    suspend fun clearPin() {
        context.noteberryDataStore.edit { prefs ->
            prefs.remove(Keys.PIN_HASH)
            prefs.remove(Keys.PIN_SALT)
            prefs[Keys.BIOMETRIC_ENABLED] = false
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.noteberryDataStore.edit { it[Keys.BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun setLockOnBackground(enabled: Boolean) {
        context.noteberryDataStore.edit { it[Keys.LOCK_ON_BACKGROUND] = enabled }
    }

    suspend fun setAutoSyncEnabled(enabled: Boolean) {
        context.noteberryDataStore.edit { it[Keys.AUTO_SYNC_ENABLED] = enabled }
    }

    suspend fun setLastSyncEpochMs(epochMs: Long) {
        context.noteberryDataStore.edit { it[Keys.LAST_SYNC_MS] = epochMs }
    }

    suspend fun saveWrappedVaultKey(userId: String, vaultKey: SecretKey) {
        val (wrapped, iv) = VaultCryptoManager.wrapVaultKeyForLocalStorage(vaultKey)
        context.noteberryDataStore.edit { prefs ->
            prefs[Keys.WRAPPED_VAULT_KEY] = wrapped
            prefs[Keys.WRAPPED_VAULT_KEY_IV] = iv
            prefs[Keys.VAULT_USER_ID] = userId
        }
    }

    suspend fun clearWrappedVaultKey() {
        context.noteberryDataStore.edit { prefs ->
            prefs.remove(Keys.WRAPPED_VAULT_KEY)
            prefs.remove(Keys.WRAPPED_VAULT_KEY_IV)
            prefs.remove(Keys.VAULT_USER_ID)
        }
    }
}
