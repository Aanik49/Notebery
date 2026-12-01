package com.example.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class EncryptedEnvelope(
    val ciphertextBase64: String,
    val ivBase64: String,
    val contentHashHex: String
)

/**
 * Zero-knowledge End-to-End Encryption engine for Noteberry.
 * - Derives a 256-bit AES vault key from the user's passphrase via PBKDF2WithHmacSHA256 (210,000 iterations).
 * - Encrypts/decrypts all notes and flashcards client-side using AES-256-GCM with fresh 96-bit IVs.
 * - Wraps the derived vault key locally with Android Keystore so the user doesn't retype their passphrase every launch.
 * - Hashes PIN codes with per-device salted SHA-256 for app & private note lock.
 */
object VaultCryptoManager {
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEYSTORE_WRAP_ALIAS = "noteberry_e2ee_wrap_key_v1"
    private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val GCM_IV_BYTES = 12
    const val KDF_ITERATIONS = 210_000
    private const val KDF_KEY_BITS = 256
    private const val VAULT_VERIFIER_PLAINTEXT = "NOTEBERRY_E2EE_VAULT_VERIFIER_V1"

    private val secureRandom = SecureRandom()

    fun generateSaltBase64(byteCount: Int = 16): String {
        val bytes = ByteArray(byteCount)
        secureRandom.nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    fun generateRecoveryPassphrase(): String {
        val words = listOf(
            "berry", "velvet", "ink", "paper", "clover", "plum", "meadow", "spark",
            "cedar", "lumen", "prism", "amber", "frost", "willow", "quartz", "sage",
            "coral", "harbor", "orbit", "canvas", "sonnet", "breeze", "cobalt", "maple"
        )
        return (1..6).joinToString("-") { words[secureRandom.nextInt(words.size)] }
    }

    fun deriveVaultKey(passphrase: String, saltBase64: String, iterations: Int = KDF_ITERATIONS): SecretKey {
        val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, KDF_KEY_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val keyBytes = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return SecretKeySpec(keyBytes, "AES")
    }

    fun encryptText(plaintext: String, vaultKey: SecretKey): EncryptedEnvelope {
        val iv = ByteArray(GCM_IV_BYTES)
        secureRandom.nextBytes(iv)
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, vaultKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val ciphertextB64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP)
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        return EncryptedEnvelope(
            ciphertextBase64 = ciphertextB64,
            ivBase64 = ivB64,
            contentHashHex = sha256Hex(ciphertextB64)
        )
    }

    fun decryptText(ciphertextBase64: String, ivBase64: String, vaultKey: SecretKey): String {
        val iv = Base64.decode(ivBase64, Base64.NO_WRAP)
        val ciphertext = Base64.decode(ciphertextBase64, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, vaultKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        val plainBytes = cipher.doFinal(ciphertext)
        return String(plainBytes, Charsets.UTF_8)
    }

    fun createKeyVerifier(vaultKey: SecretKey): Pair<String, String> {
        val env = encryptText(VAULT_VERIFIER_PLAINTEXT, vaultKey)
        return env.ciphertextBase64 to env.ivBase64
    }

    fun verifyKey(vaultKey: SecretKey, verifierCiphertext: String, verifierIv: String): Boolean {
        return try {
            decryptText(verifierCiphertext, verifierIv, vaultKey) == VAULT_VERIFIER_PLAINTEXT
        } catch (_: Exception) {
            false
        }
    }

    fun keyFingerprint(vaultKey: SecretKey): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(vaultKey.encoded)
        return digest.take(8).joinToString(":") { "%02X".format(it) }
    }

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun hashPin(pin: String, saltBase64: String): String {
        val spec = PBEKeySpec(pin.toCharArray(), Base64.decode(saltBase64, Base64.NO_WRAP), 60_000, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val hash = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return Base64.encodeToString(hash, Base64.NO_WRAP)
    }

    fun verifyPin(pin: String, saltBase64: String, expectedHashBase64: String): Boolean {
        val candidate = hashPin(pin, saltBase64)
        return MessageDigest.isEqual(
            candidate.toByteArray(Charsets.UTF_8),
            expectedHashBase64.toByteArray(Charsets.UTF_8)
        )
    }

    // Wrap raw 256-bit vault key using Android Keystore AES-GCM key so it stays hardware-backed locally
    fun wrapVaultKeyForLocalStorage(vaultKey: SecretKey): Pair<String, String> {
        val wrapKey = getOrCreateKeystoreWrapKey()
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, wrapKey)
        val wrapped = cipher.doFinal(vaultKey.encoded)
        return Base64.encodeToString(wrapped, Base64.NO_WRAP) to Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
    }

    fun unwrapVaultKeyFromLocalStorage(wrappedBase64: String, ivBase64: String): SecretKey? {
        return try {
            val wrapKey = getOrCreateKeystoreWrapKey()
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            val iv = Base64.decode(ivBase64, Base64.NO_WRAP)
            cipher.init(Cipher.DECRYPT_MODE, wrapKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            val rawKey = cipher.doFinal(Base64.decode(wrappedBase64, Base64.NO_WRAP))
            SecretKeySpec(rawKey, "AES")
        } catch (_: Exception) {
            null
        }
    }

    private fun getOrCreateKeystoreWrapKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = keyStore.getKey(KEYSTORE_WRAP_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEYSTORE_WRAP_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }
}
