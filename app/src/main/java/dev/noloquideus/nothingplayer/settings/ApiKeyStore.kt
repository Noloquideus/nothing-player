package dev.noloquideus.nothingplayer.settings

import android.content.Context
import android.util.Base64
import java.nio.ByteBuffer
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Local-only BYOK storage. Nothing is bundled in the APK and values are never logged. */
class ApiKeyStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun get(provider: Provider): String? = preferences.getString(provider.preferenceKey, null)?.let(::decrypt)

    fun set(provider: Provider, value: String) {
        val clean = value.trim()
        if (clean.isBlank()) preferences.edit().remove(provider.preferenceKey).apply()
        else preferences.edit().putString(provider.preferenceKey, encrypt(clean)).apply()
    }

    fun clear(provider: Provider) = preferences.edit().remove(provider.preferenceKey).apply()

    enum class Provider(val preferenceKey: String) {
        GROQ("groq_key"),
        ACOUST_ID("acoustid_key"),
        ACOUST_ID_USER("acoustid_user_key"),
        AUDD("audd_key"),
        ACRCLOUD_HOST("acrcloud_host"),
        ACRCLOUD_KEY("acrcloud_key"),
        ACRCLOUD_SECRET("acrcloud_secret"),
        MUSIXMATCH("musixmatch_key"),
    }

    private fun encrypt(value: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(ByteBuffer.allocate(4 + cipher.iv.size + encrypted.size).apply {
            putInt(cipher.iv.size)
            put(cipher.iv)
            put(encrypted)
        }.array(), Base64.NO_WRAP)
    }

    private fun decrypt(value: String): String? = runCatching {
        val data = ByteBuffer.wrap(Base64.decode(value, Base64.NO_WRAP))
        val iv = ByteArray(data.int).also(data::get)
        val encrypted = ByteArray(data.remaining()).also(data::get)
        Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(TAG_BITS, iv))
        }.doFinal(encrypted).toString(Charsets.UTF_8)
    }.getOrNull()

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance("AES", ANDROID_KEYSTORE).apply {
            init(android.security.keystore.KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                android.security.keystore.KeyProperties.PURPOSE_ENCRYPT or android.security.keystore.KeyProperties.PURPOSE_DECRYPT,
            ).setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE)
                .setUserAuthenticationRequired(false)
                .build())
        }.generateKey()
    }

    private companion object {
        const val PREFS = "secure_api_keys"
        const val KEY_ALIAS = "nothing_player_api_keys"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val TAG_BITS = 128
    }
}
