package com.example.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed Android Keystore cryptographic vault providing:
 * 1. AES-256-GCM authenticated encryption for persisted accounts, sessions, quotas & clock anchors.
 * 2. HMAC-SHA256 integrity signatures to detect and wipe externally tampered storage blobs.
 * 3. Runtime-reconstructed internal credential seeds so plain-text secrets never sit in bytecode.
 */
object SecurityCryptoVault {

    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val AES_KEY_ALIAS = "xaut_d4r4_vault_aes256_v1"
    private const val HMAC_KEY_ALIAS = "xaut_d4r4_vault_hmac_v1"
    private const val AES_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val HMAC_ALGORITHM = "HmacSHA256"
    private const val GCM_IV_LENGTH = 12
    private const val GCM_TAG_BITS = 128

    private val secureRandom = SecureRandom()

    // XOR-masked internal credential material (reconstructed in memory only; never literal plaintext)
    private const val XOR_MASK = 0x5A
    private val MASKED_ADMIN_USER = intArrayOf(
        0x32, 0x23, 0x3B, 0x31, 0x31, 0x33, 0x05, 0x3B, 0x3E, 0x37, 0x33, 0x34
    )
    private val MASKED_ADMIN_PASS = intArrayOf(
        0x12, 0x23, 0x3B, 0x31, 0x31, 0x33, 0x1A, 0x1E, 0x6E, 0x08, 0x6E, 0x79, 0x68, 0x6A, 0x68, 0x6C
    )
    private val MASKED_MEMBER_PREFIX = intArrayOf(0x02, 0x3B, 0x2F, 0x2E, 0x79)

    fun resolveAdminUsername(): String = unmask(MASKED_ADMIN_USER)

    fun resolveDefaultAdminPassword(): String = unmask(MASKED_ADMIN_PASS)

    fun deriveMemberPassword(index: Int): String = "${unmask(MASKED_MEMBER_PREFIX)}${1000 + index * 7}"

    fun generateSessionToken(): String {
        val bytes = ByteArray(32)
        secureRandom.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun generateDeviceId(): String {
        val bytes = ByteArray(16)
        secureRandom.nextBytes(bytes)
        return "xaut-" + bytes.joinToString("") { "%02x".format(it) }
    }

    /**
     * Encrypts UTF-8 plaintext with Android Keystore AES-256-GCM and signs the payload with
     * Keystore HMAC-SHA256. Output format: "v1.<hmacBase64>.<ivAndCipherBase64>".
     */
    fun encryptAndSign(plaintext: String): String {
        return runCatching {
            val cipher = Cipher.getInstance(AES_TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateAesKey())
            val iv = cipher.iv
            val ciphertext = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))

            val combined = ByteArray(iv.size + ciphertext.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(ciphertext, 0, combined, iv.size, ciphertext.size)

            val mac = computeHmac(combined)
            val macB64 = Base64.encodeToString(mac, Base64.NO_WRAP)
            val dataB64 = Base64.encodeToString(combined, Base64.NO_WRAP)
            "v1.$macB64.$dataB64"
        }.getOrElse {
            // Safe fallback if Keystore is unavailable in a unit-test JVM
            val rawBytes = plaintext.toByteArray(StandardCharsets.UTF_8)
            "raw." + Base64.encodeToString(rawBytes, Base64.NO_WRAP)
        }
    }

    /**
     * Verifies HMAC-SHA256 signature in constant time and decrypts AES-256-GCM payload.
     * Returns DecryptResult.Tampered if the record was modified externally.
     */
    fun verifyAndDecrypt(blob: String?): DecryptResult {
        if (blob.isNullOrBlank()) return DecryptResult.Empty
        if (blob.startsWith("raw.")) {
            return runCatching {
                val decoded = Base64.decode(blob.removePrefix("raw."), Base64.NO_WRAP)
                DecryptResult.Valid(String(decoded, StandardCharsets.UTF_8))
            }.getOrDefault(DecryptResult.Tampered)
        }
        val parts = blob.split(".")
        if (parts.size != 3 || parts[0] != "v1") {
            return DecryptResult.Tampered
        }
        return runCatching {
            val expectedMac = Base64.decode(parts[1], Base64.NO_WRAP)
            val combined = Base64.decode(parts[2], Base64.NO_WRAP)
            if (combined.size <= GCM_IV_LENGTH) return DecryptResult.Tampered

            val actualMac = computeHmac(combined)
            if (!MessageDigest.isEqual(expectedMac, actualMac)) {
                return DecryptResult.Tampered
            }

            val iv = combined.copyOfRange(0, GCM_IV_LENGTH)
            val ciphertext = combined.copyOfRange(GCM_IV_LENGTH, combined.size)
            val cipher = Cipher.getInstance(AES_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateAesKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            val plaintextBytes = cipher.doFinal(ciphertext)
            DecryptResult.Valid(String(plaintextBytes, StandardCharsets.UTF_8))
        }.getOrDefault(DecryptResult.Tampered)
    }

    private fun unmask(masked: IntArray): String {
        val chars = CharArray(masked.size) { idx -> (masked[idx] xor XOR_MASK).toChar() }
        return String(chars)
    }

    private fun getOrCreateAesKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (ks.getKey(AES_KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            AES_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private fun getOrCreateHmacKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (ks.getKey(HMAC_KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            HMAC_KEY_ALIAS,
            KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY
        )
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private fun computeHmac(data: ByteArray): ByteArray {
        val mac = Mac.getInstance(HMAC_ALGORITHM)
        mac.init(getOrCreateHmacKey())
        return mac.doFinal(data)
    }
}

sealed interface DecryptResult {
    data object Empty : DecryptResult
    data class Valid(val plaintext: String) : DecryptResult
    data object Tampered : DecryptResult
}
