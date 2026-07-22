package com.jingjing.xinyu.data.settings

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.jingjing.xinyu.domain.chat.PRIMARY_AGENT_ID
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class SecretStore(context: Context) {
    private val preferences = context.getSharedPreferences("wujian_secrets", Context.MODE_PRIVATE)

    fun hasApiKey(): Boolean = hasApiKey(PRIMARY_AGENT_ID)

    fun hasApiKey(agentId: String): Boolean {
        migrateLegacyPrimaryKeyIfNeeded(agentId)
        return preferences.contains(ciphertextKey(agentId)) && preferences.contains(ivKey(agentId))
    }

    fun readApiKey(): String = readApiKey(PRIMARY_AGENT_ID)

    fun readApiKey(agentId: String): String {
        migrateLegacyPrimaryKeyIfNeeded(agentId)
        val encrypted = preferences.getString(ciphertextKey(agentId), null) ?: return ""
        val iv = preferences.getString(ivKey(agentId), null) ?: return ""
        return runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                getOrCreateKey(),
                GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)),
            )
            cipher.doFinal(Base64.decode(encrypted, Base64.NO_WRAP)).toString(Charsets.UTF_8)
        }.getOrDefault("")
    }

    fun writeApiKey(value: String) = writeApiKey(PRIMARY_AGENT_ID, value)

    fun writeApiKey(agentId: String, value: String) {
        if (value.isBlank()) {
            clearApiKey(agentId)
            return
        }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        preferences.edit()
            .putString(ciphertextKey(agentId), Base64.encodeToString(encrypted, Base64.NO_WRAP))
            .putString(ivKey(agentId), Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .apply()
    }

    fun clearApiKey() = clearApiKey(PRIMARY_AGENT_ID)

    fun clearApiKey(agentId: String) {
        preferences.edit()
            .remove(ciphertextKey(agentId))
            .remove(ivKey(agentId))
            .apply()
    }

    private fun migrateLegacyPrimaryKeyIfNeeded(agentId: String) {
        if (agentId != PRIMARY_AGENT_ID) return
        if (preferences.contains(ciphertextKey(agentId)) && preferences.contains(ivKey(agentId))) return
        val legacyCiphertext = preferences.getString(KEY_CIPHERTEXT, null) ?: return
        val legacyIv = preferences.getString(KEY_IV, null) ?: return
        preferences.edit()
            .putString(ciphertextKey(agentId), legacyCiphertext)
            .putString(ivKey(agentId), legacyIv)
            .remove(KEY_CIPHERTEXT)
            .remove(KEY_IV)
            .apply()
    }

    private fun ciphertextKey(agentId: String): String = "agent_${stableId(agentId)}_ciphertext"

    private fun ivKey(agentId: String): String = "agent_${stableId(agentId)}_iv"

    private fun stableId(agentId: String): String = MessageDigest.getInstance("SHA-256")
        .digest(agentId.toByteArray(Charsets.UTF_8))
        .take(12)
        .joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build(),
        )
        return generator.generateKey()
    }

    private companion object {
        const val ANDROID_KEY_STORE = "AndroidKeyStore"
        const val KEY_ALIAS = "wujian_api_key_v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val KEY_CIPHERTEXT = "api_key_ciphertext"
        const val KEY_IV = "api_key_iv"
    }
}
