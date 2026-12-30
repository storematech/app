package com.quizmaker.android.core.supabase

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.jan.supabase.auth.SessionManager
import io.github.jan.supabase.auth.SettingsSessionManager
import io.github.jan.supabase.auth.user.UserSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.security.KeyStore
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/** Device-bound Supabase persistence. Migrate only after a durable encrypted write. */
@Singleton
class DeviceSessionManager @Inject constructor(@ApplicationContext context: Context) : SessionManager {
    private val prefs = context.getSharedPreferences("device_session_v1", Context.MODE_PRIVATE)
    private val legacy by lazy { SettingsSessionManager() }
    private val lock = Mutex()
    private val json = Json { ignoreUnknownKeys = true }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val alias = "yunolms.auth.v1"
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        val spec = KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256).build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            .apply { init(spec) }.generateKey()
    }

    private fun persist(session: UserSession) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val blob = cipher.iv + cipher.doFinal(json.encodeToString(UserSession.serializer(), session).toByteArray())
        check(prefs.edit().putBoolean("migrated", true)
            .putString("session", Base64.encodeToString(blob, Base64.NO_WRAP)).commit())
    }

    override suspend fun loadSession(): UserSession? = withContext(Dispatchers.IO) {
        lock.withLock {
            if (!prefs.getBoolean("migrated", false)) {
                val previous = legacy.loadSession() ?: return@withLock null
                persist(previous)
                legacy.deleteSession()
                return@withLock previous
            }
            val encoded = prefs.getString("session", null) ?: return@withLock null
            try {
                val blob = Base64.decode(encoded, Base64.NO_WRAP)
                require(blob.size >= 28)
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, blob, 0, 12))
                json.decodeFromString(UserSession.serializer(), cipher.doFinal(blob, 12, blob.size - 12).decodeToString())
            } catch (_: AEADBadTagException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
        }
    }

    override suspend fun saveSession(session: UserSession) = withContext(Dispatchers.IO) {
        lock.withLock {
            val migrate = !prefs.getBoolean("migrated", false)
            persist(session)
            if (migrate) legacy.deleteSession()
        }
    }

    override suspend fun deleteSession() = withContext(Dispatchers.IO) {
        lock.withLock {
            check(prefs.edit().putBoolean("migrated", true).remove("session").commit())
            legacy.deleteSession()
        }
    }
}
