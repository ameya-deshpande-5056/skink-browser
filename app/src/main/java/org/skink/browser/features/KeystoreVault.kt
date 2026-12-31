package org.skink.browser.features

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

@Serializable
data class SavedCredential(
    val id: String,
    val origin: String,
    val username: String,
    val password: String,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Serializable
data class SavedAddress(
    val id: String,
    val fullName: String,
    val street: String,
    val city: String,
    val postalCode: String,
    val country: String
)

@Serializable
data class SavedCard(
    val id: String,
    val holderName: String,
    val last4: String,
    val encryptedNumber: String,
    val expMonth: Int,
    val expYear: Int
)

@Serializable
data class AutofillVaultData(
    val credentials: List<SavedCredential> = emptyList(),
    val addresses: List<SavedAddress> = emptyList(),
    val cards: List<SavedCard> = emptyList()
)

/**
 * Local-only AES-256-GCM vault backed by Android Keystore (no cloud sync).
 */
class KeystoreVault(context: Context) {
    private val vaultFile = File(context.filesDir, "skink_vault.enc")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        gen.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    fun load(): AutofillVaultData {
        if (!vaultFile.exists()) return AutofillVaultData()
        return runCatching {
            val raw = vaultFile.readText().split(":", limit = 2)
            val iv = Base64.decode(raw[0], Base64.NO_WRAP)
            val ct = Base64.decode(raw[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            val plain = String(cipher.doFinal(ct), Charsets.UTF_8)
            json.decodeFromString<AutofillVaultData>(plain)
        }.getOrDefault(AutofillVaultData())
    }

    fun save(data: AutofillVaultData) {
        val plain = json.encodeToString(data).toByteArray(Charsets.UTF_8)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        val ct = Base64.encodeToString(cipher.doFinal(plain), Base64.NO_WRAP)
        val tmp = File(vaultFile.parentFile, "${vaultFile.name}.tmp")
        tmp.writeText("$iv:$ct")
        if (!tmp.renameTo(vaultFile)) {
            tmp.copyTo(vaultFile, overwrite = true)
            tmp.delete()
        }
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "skink_autofill_vault_v1"
    }
}
