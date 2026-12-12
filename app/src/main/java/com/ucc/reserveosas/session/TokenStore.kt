package com.ucc.reserveosas.session

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.gson.Gson
import com.ucc.reserveosas.model.User
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val Context.sessionStore by preferencesDataStore(name = "session")

/**
 * Keeps the sign-in so the user stays signed in: the token and the last known user, in DataStore,
 * both encrypted with a key that lives in the Android Keystore (API.md: never plain preferences).
 * The saved user lets the app open while offline.
 */
class TokenStore(private val context: Context) {
    data class Saved(val token: String, val user: User?)

    private val gson = Gson()

    suspend fun load(): Saved? = withContext(Dispatchers.IO) {
        val prefs = try {
            context.sessionStore.data.first()
        } catch (e: Exception) {
            emptyPreferences()
        }
        val stored = prefs[TOKEN] ?: return@withContext null
        val token = Crypto.decrypt(stored)
        if (token == null) {
            // Unreadable (for example restored from a backup of another phone): start over.
            clear()
            return@withContext null
        }
        val user = prefs[USER]
            ?.let { Crypto.decrypt(it) }
            ?.let { runCatching { gson.fromJson(it, User::class.java) }.getOrNull() }
        Saved(token, user)
    }

    suspend fun save(token: String, user: User) = withContext(Dispatchers.IO) {
        val encToken = Crypto.encrypt(token)
        val encUser = Crypto.encrypt(gson.toJson(user))
        context.sessionStore.edit {
            it[TOKEN] = encToken
            it[USER] = encUser
        }
    }

    suspend fun saveUser(user: User) = withContext(Dispatchers.IO) {
        val encUser = Crypto.encrypt(gson.toJson(user))
        context.sessionStore.edit { it[USER] = encUser }
    }

    suspend fun clear() = withContext(Dispatchers.IO) {
        try {
            context.sessionStore.edit { it.clear() }
        } catch (e: Exception) {
            // Nothing else to do: the token is also dropped from memory.
        }
    }

    private companion object {
        val TOKEN = stringPreferencesKey("token")
        val USER = stringPreferencesKey("user")
    }
}

/** AES-256-GCM with a non-exportable Keystore key. Stored value: Base64(IV + ciphertext). */
private object Crypto {
    private const val ALIAS = "reserveosas_session"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val IV_SIZE = 12

    private fun key(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val out = cipher.iv + cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(out, Base64.NO_WRAP)
    }

    fun decrypt(stored: String): String? = try {
        val bytes = Base64.decode(stored, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, 0, IV_SIZE))
        String(cipher.doFinal(bytes, IV_SIZE, bytes.size - IV_SIZE), Charsets.UTF_8)
    } catch (e: Exception) {
        null
    }
}
