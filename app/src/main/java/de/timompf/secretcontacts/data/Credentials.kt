package de.timompf.secretcontacts.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class Account(val url: String, val username: String, val password: String)

/** Keeps the Baïkal login on the device. The password is encrypted with a key from the Android Keystore. */
class Credentials(context: Context) {
    private val prefs = context.getSharedPreferences("account", Context.MODE_PRIVATE)

    @Volatile private var cached: Account? = null
    @Volatile private var cacheValid = false

    /** The saved login. Decrypted once and then kept in memory. */
    fun load(): Account? {
        if (cacheValid) return cached
        return read().also {
            cached = it
            cacheValid = true
        }
    }

    private fun read(): Account? {
        val url = prefs.getString("url", null) ?: return null
        val user = prefs.getString("user", null) ?: return null
        val secret = prefs.getString("secret", null) ?: return null
        val password = runCatching { decrypt(secret) }.getOrNull() ?: return null
        return Account(url, user, password)
    }

    fun save(account: Account) {
        prefs.edit()
            .putString("url", account.url)
            .putString("user", account.username)
            .putString("secret", encrypt(account.password))
            .apply()
        cached = account
        cacheValid = true
    }

    fun clear() {
        prefs.edit().clear().apply()
        cached = null
        cacheValid = true
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    private fun encrypt(text: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val data = cipher.doFinal(text.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(data, Base64.NO_WRAP)
    }

    private fun decrypt(stored: String): String {
        val (iv, data) = stored.split(":", limit = 2)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)))
        return String(cipher.doFinal(Base64.decode(data, Base64.NO_WRAP)), Charsets.UTF_8)
    }

    private companion object {
        const val ALIAS = "baikal-account"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
