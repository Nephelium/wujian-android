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

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal fun serviceOrigin(url: String): String? {
    val parsed = url.toHttpUrlOrNull()?.takeIf { it.isHttps && it.username.isEmpty() && it.password.isEmpty() } ?: return null
    return parsed.newBuilder().encodedPath("/").query(null).fragment(null).build().toString()
}

enum class ApiKeyState {
    DIFFERENT_SERVICE,
    MISSING,
    AVAILABLE,

    /** Ciphertext exists but the device key cannot decrypt it, e.g. after a system restore or device transfer. */
    UNREADABLE,
}

/** Message shown when a role cannot be called because its key is missing or no longer decryptable. */
fun missingApiKeyMessage(state: ApiKeyState, roleName: String): String = when (state) {
    ApiKeyState.DIFFERENT_SERVICE -> "服务地址已变更，请为${roleName}重新填写此服务的 API Key"
    ApiKeyState.UNREADABLE -> "${roleName}的 API Key 已无法在本机解密（常见于换机或系统恢复），请重新填写"
    else -> "请先为${roleName}填写 API Key"
}

class SecretStore(
    context: Context,
    private val legacyUrls: suspend () -> Map<String, String> = { emptyMap() },
) {
    private val migration = Mutex()
    private val preferences = context.getSharedPreferences("wujian_secrets", Context.MODE_PRIVATE)

    suspend fun prepare() = withContext(Dispatchers.IO) {
        migration.withLock {
            if (preferences.getBoolean("origins_initialized", false)) return@withLock
            migrateLegacyPrimaryKeyIfNeeded(PRIMARY_AGENT_ID)
            val editor = preferences.edit()
            legacyUrls().forEach { (id, url) ->
                if (preferences.contains(ciphertextKey(id))) serviceOrigin(url)?.let { editor.putString(originKey(id), it) }
            }
            check(editor.putBoolean("origins_initialized", true).commit()) { "无法保存服务绑定" }
        }
    }

    suspend fun readApiKey(agentId: String, baseUrl: String): String = withContext(Dispatchers.IO) {
        prepare()
        synchronized(this@SecretStore) {
            if (matches(agentId, baseUrl)) decrypt(agentId).getOrDefault("") else ""
        }
    }

    private fun matches(id: String, url: String): Boolean =
        serviceOrigin(url)?.let { it == preferences.getString(originKey(id), null) } == true

    suspend fun apiKeyState(agentId: String, baseUrl: String): ApiKeyState = withContext(Dispatchers.IO) {
        prepare()
        synchronized(this@SecretStore) {
            when {
                !preferences.contains(ciphertextKey(agentId)) -> ApiKeyState.MISSING
                !matches(agentId, baseUrl) -> ApiKeyState.DIFFERENT_SERVICE
                decrypt(agentId).getOrNull().isNullOrBlank() -> ApiKeyState.UNREADABLE
                else -> ApiKeyState.AVAILABLE
            }
        }
    }

    private fun decrypt(agentId: String): Result<String> {
        val encrypted = preferences.getString(ciphertextKey(agentId), null) ?: return Result.success("")
        val iv = preferences.getString(ivKey(agentId), null) ?: return Result.success("")
        return runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                getOrCreateKey(),
                GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)),
            )
            cipher.doFinal(Base64.decode(encrypted, Base64.NO_WRAP)).toString(Charsets.UTF_8)
        }
    }

    suspend fun writeApiKey(agentId: String, baseUrl: String, value: String) = withContext(Dispatchers.IO) {
        prepare()
        synchronized(this@SecretStore) {
            if (value.isBlank()) removeKey(agentId) else encrypt(agentId, baseUrl, value)
        }
    }

    private fun encrypt(agentId: String, baseUrl: String, value: String) {
        val origin = requireNotNull(serviceOrigin(baseUrl)) { "需要有效的 HTTPS 服务地址" }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        check(preferences.edit()
            .putString(originKey(agentId), origin)
            .putString(ciphertextKey(agentId), Base64.encodeToString(encrypted, Base64.NO_WRAP))
            .putString(ivKey(agentId), Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .commit()) { "无法写入密钥存储" }
    }

    private fun originKey(id: String) = "agent_${stableId(id)}_origin"

    suspend fun clearApiKey(agentId: String) = withContext(Dispatchers.IO) {
        prepare()
        synchronized(this@SecretStore) { removeKey(agentId) }
    }

    private fun removeKey(agentId: String) {
        check(preferences.edit()
            .remove(originKey(agentId))
            .remove(ciphertextKey(agentId))
            .remove(ivKey(agentId))
            .commit()) { "无法清除密钥" }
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
