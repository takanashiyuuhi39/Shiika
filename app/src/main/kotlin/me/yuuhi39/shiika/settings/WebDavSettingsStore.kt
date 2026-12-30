package me.yuuhi39.shiika.settings

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

data class StoredWebDavSettings(
    val baseUrl: String = "",
    val username: String = "",
    val password: String = "",
    val remoteFileName: String = DEFAULT_REMOTE_FILE,
) {
    override fun toString(): String =
        "StoredWebDavSettings(baseUrl=$baseUrl, username=$username, password=***, remoteFileName=$remoteFileName)"

    companion object {
        const val DEFAULT_REMOTE_FILE = "shiika_backup.json"
    }
}

@Singleton
class WebDavSettingsStore internal constructor(
    context: Context,
    private val keyProvider: () -> SecretKey,
) {
    @Inject
    constructor(@ApplicationContext context: Context) : this(context, ::getOrCreateKey)

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): StoredWebDavSettings {
        // Legacy plaintext is removal-only, including when the keystore is unavailable.
        if (prefs.contains(LEGACY_PASSWORD)) prefs.edit().remove(LEGACY_PASSWORD).apply()
        val baseUrl = prefs.getString(KEY_BASE_URL, "").orEmpty()
        val username = prefs.getString(KEY_USERNAME, "").orEmpty()
        val remoteFile = prefs.getString(KEY_REMOTE_FILE, StoredWebDavSettings.DEFAULT_REMOTE_FILE)
            ?.takeIf { it.isNotBlank() } ?: StoredWebDavSettings.DEFAULT_REMOTE_FILE
        val password = decryptPassword(prefs.getString(KEY_PASSWORD_ENC, null))
        return StoredWebDavSettings(
            baseUrl = baseUrl,
            username = username,
            password = password,
            remoteFileName = remoteFile,
        )
    }

    /** True only after committing encrypted credentials or an explicit password removal. */
    fun save(settings: StoredWebDavSettings): Boolean {
        val editor = prefs.edit()
            .remove(LEGACY_PASSWORD)
            .putString(KEY_BASE_URL, settings.baseUrl.trim())
            .putString(KEY_USERNAME, settings.username)
            .putString(
                KEY_REMOTE_FILE,
                settings.remoteFileName.trim().ifEmpty { StoredWebDavSettings.DEFAULT_REMOTE_FILE },
            )

        val encrypted = settings.password.takeIf { it.isNotEmpty() }?.let(::encryptWithKeystore)
        // Never associate an older password with a newly edited account.
        if (encrypted == null) editor.remove(KEY_PASSWORD_ENC)
        else editor.putString(KEY_PASSWORD_ENC, encrypted)
        return editor.commit() && (settings.password.isEmpty() || encrypted != null)
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    private fun encryptWithKeystore(plain: String): String? = runCatching {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, keyProvider())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(iv.size + ciphertext.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(ciphertext, 0, combined, iv.size, ciphertext.size)
        Base64.getEncoder().encodeToString(combined)
    }.getOrNull()

    private fun decryptPassword(encrypted: String?): String {
        if (encrypted.isNullOrEmpty()) return ""
        return runCatching {
            val combined = Base64.getDecoder().decode(encrypted)
            if (combined.size <= GCM_IV_LENGTH) return@runCatching ""
            val iv = combined.copyOfRange(0, GCM_IV_LENGTH)
            val ciphertext = combined.copyOfRange(GCM_IV_LENGTH, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, keyProvider(), GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        }.getOrDefault("")
    }

    private companion object {
        private fun getOrCreateKey(): SecretKey {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = keyStore.getKey(KEY_ALIAS, null)
            if (existing is SecretKey) return existing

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

        const val PREFS_NAME = "shiika_webdav_prefs"
        const val KEY_BASE_URL = "base_url"
        const val KEY_USERNAME = "username"
        const val KEY_REMOTE_FILE = "remote_file"
        const val KEY_PASSWORD_ENC = "password_enc"
        const val LEGACY_PASSWORD = "password_plain"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "shiika_webdav_pwd_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_IV_LENGTH = 12
        const val GCM_TAG_BITS = 128
    }
}
