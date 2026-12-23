package dev.noloquideus.nothingplayer.remote

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Android storage adapter. Existing account encryption and preferences are unchanged. */
class RemoteMusicRepository(context: Context) : RemoteMusicClient(AndroidRemoteAccountStore(context))

private class AndroidRemoteAccountStore(context: Context) : RemoteAccountStore {
    private val prefs = context.applicationContext.getSharedPreferences("remote_music", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    override fun save(accounts: List<RemoteAccount>) {
        val plaintext = json.encodeToString(accounts).toByteArray(Charsets.UTF_8)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val blob = cipher.iv + cipher.doFinal(plaintext)
        prefs.edit().putString("accounts", Base64.encodeToString(blob, Base64.NO_WRAP)).apply()
    }

    override fun load(): List<RemoteAccount> = runCatching {
        val encoded = prefs.getString("accounts", null) ?: return emptyList()
        val blob = Base64.decode(encoded, Base64.DEFAULT)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, blob.copyOfRange(0, 12)))
        json.decodeFromString<List<RemoteAccount>>(cipher.doFinal(blob.copyOfRange(12, blob.size)).toString(Charsets.UTF_8))
    }.getOrDefault(emptyList())

    private fun secretKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey("remote_music_accounts", null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder("remote_music_accounts", KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        return generator.generateKey()
    }

    override fun deviceId(): String = prefs.getString("device_id", null) ?: UUID.randomUUID().toString().also {
        prefs.edit().putString("device_id", it).apply()
    }
}
