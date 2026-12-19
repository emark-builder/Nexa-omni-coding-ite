package com.example.core

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts optional user credentials (GitHub PAT, build server token) locally
 * using an Android Keystore AES-256-GCM hardware-backed key.
 */
class SecureCredentialStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null)
        if (existing is SecretKey) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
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
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val cipherText = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(iv.size + cipherText.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(cipherText, 0, combined, iv.size, cipherText.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String): String? = runCatching {
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        if (combined.size <= IV_LENGTH) return null
        val iv = combined.copyOfRange(0, IV_LENGTH)
        val cipherText = combined.copyOfRange(IV_LENGTH, combined.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        String(cipher.doFinal(cipherText), Charsets.UTF_8)
    }.getOrNull()

    fun saveGitHubToken(token: String) {
        if (token.isBlank()) {
            prefs.edit().remove(KEY_GITHUB_TOKEN).apply()
        } else {
            prefs.edit().putString(KEY_GITHUB_TOKEN, encrypt(token.trim())).apply()
        }
    }

    fun getGitHubToken(): String? {
        val encrypted = prefs.getString(KEY_GITHUB_TOKEN, null) ?: return null
        return decrypt(encrypted)
    }

    fun clearGitHubToken() {
        prefs.edit().remove(KEY_GITHUB_TOKEN).apply()
    }

    fun saveBuildServerToken(token: String) {
        if (token.isBlank()) {
            prefs.edit().remove(KEY_BUILD_TOKEN).apply()
        } else {
            prefs.edit().putString(KEY_BUILD_TOKEN, encrypt(token.trim())).apply()
        }
    }

    fun getBuildServerToken(): String? {
        val encrypted = prefs.getString(KEY_BUILD_TOKEN, null) ?: return null
        return decrypt(encrypted)
    }

    fun clearBuildServerToken() {
        prefs.edit().remove(KEY_BUILD_TOKEN).apply()
    }

    fun saveKeystoreAliasHint(alias: String) {
        prefs.edit().putString(KEY_SIGNING_ALIAS, alias.trim()).apply()
    }

    fun getKeystoreAliasHint(): String = prefs.getString(KEY_SIGNING_ALIAS, "").orEmpty()

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "nexa_omni_creds_key_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_LENGTH = 12
        private const val PREFS_NAME = "nexa_secure_creds"
        private const val KEY_GITHUB_TOKEN = "github_pat_enc"
        private const val KEY_BUILD_TOKEN = "build_token_enc"
        private const val KEY_SIGNING_ALIAS = "signing_alias_hint"
    }
}
