package com.kalyx.app.data.crypto

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class EncryptedPayload(
    val ciphertextBase64: String,
    val ivBase64: String,
    val e2eeVersion: Int = 1
)

object KalyxE2EE {

    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val MASTER_KEY_ALIAS = "kalyx_e2ee_master_key_v1"
    private const val PREFS_NAME = "kalyx_e2ee_prefs"
    private const val PREF_WRAPPED_PRIV = "wrapped_ec_private_key"
    private const val PREF_PRIV_IV = "wrapped_ec_private_iv"
    private const val PREF_PUB_KEY = "ec_public_key_b64"
    private const val PREF_VERIFIED_PREFIX = "verified_safety_"

    private const val GCM_IV_LENGTH = 12
    private const val GCM_TAG_BITS = 128

    private val secureRandom = SecureRandom()

    @Volatile
    private var cachedKeyPair: KeyPair? = null

    /**
     * Ensures the current device has an EC P-256 identity keypair stored securely
     * (private key wrapped by Android Keystore AES-256-GCM) and returns the Base64 public key.
     */
    @Synchronized
    fun getOrCreatePublicKeyBase64(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existingPub = prefs.getString(PREF_PUB_KEY, null)
        val existingPriv = prefs.getString(PREF_WRAPPED_PRIV, null)
        val existingIv = prefs.getString(PREF_PRIV_IV, null)

        if (!existingPub.isNullOrBlank() && !existingPriv.isNullOrBlank() && !existingIv.isNullOrBlank()) {
            return existingPub
        }

        val kpg = KeyPairGenerator.getInstance("EC")
        kpg.initialize(ECGenParameterSpec("secp256r1"), secureRandom)
        val keyPair = kpg.generateKeyPair()

        val pubB64 = Base64.encodeToString(keyPair.public.encoded, Base64.NO_WRAP)
        val (wrappedPrivB64, privIvB64) = wrapPrivateKey(keyPair.private.encoded)

        prefs.edit()
            .putString(PREF_PUB_KEY, pubB64)
            .putString(PREF_WRAPPED_PRIV, wrappedPrivB64)
            .putString(PREF_PRIV_IV, privIvB64)
            .apply()

        cachedKeyPair = keyPair
        return pubB64
    }

    private fun getPrivateKey(context: Context): PrivateKey {
        cachedKeyPair?.private?.let { return it }

        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val wrappedB64 = prefs.getString(PREF_WRAPPED_PRIV, null)
            ?: error("E2EE private key missing; call getOrCreatePublicKeyBase64 first")
        val ivB64 = prefs.getString(PREF_PRIV_IV, null)
            ?: error("E2EE private key IV missing")

        val pkcs8Bytes = unwrapPrivateKey(wrappedB64, ivB64)
        val kf = KeyFactory.getInstance("EC")
        return kf.generatePrivate(PKCS8EncodedKeySpec(pkcs8Bytes))
    }

    fun decodePublicKey(publicKeyBase64: String): PublicKey {
        val bytes = Base64.decode(publicKeyBase64, Base64.NO_WRAP)
        val kf = KeyFactory.getInstance("EC")
        return kf.generatePublic(X509EncodedKeySpec(bytes))
    }

    /**
     * Encrypts plaintext using ECDH(myPriv, peerPub) -> HKDF-SHA256 -> AES-256-GCM
     * with a fresh random 12-byte IV and AAD bound to chatId + messageId.
     */
    fun encryptMessage(
        context: Context,
        peerPublicKeyBase64: String,
        chatId: String,
        messageId: String,
        plaintext: String
    ): EncryptedPayload {
        val aesKey = deriveConversationKey(context, peerPublicKeyBase64, chatId)
        val iv = ByteArray(GCM_IV_LENGTH).also { secureRandom.nextBytes(it) }
        val aad = "$chatId|$messageId".toByteArray(Charsets.UTF_8)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, aesKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(aad)
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))

        return EncryptedPayload(
            ciphertextBase64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP),
            ivBase64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        )
    }

    /**
     * Decrypts a message encrypted by encryptMessage(). Returns null if authentication fails.
     */
    fun decryptMessage(
        context: Context,
        peerPublicKeyBase64: String,
        chatId: String,
        messageId: String,
        ciphertextBase64: String,
        ivBase64: String
    ): String? = runCatching {
        val aesKey = deriveConversationKey(context, peerPublicKeyBase64, chatId)
        val iv = Base64.decode(ivBase64, Base64.NO_WRAP)
        val ciphertext = Base64.decode(ciphertextBase64, Base64.NO_WRAP)
        val aad = "$chatId|$messageId".toByteArray(Charsets.UTF_8)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, aesKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(aad)
        String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }.getOrNull()

    /**
     * Deterministic 60-digit Safety Number formatted in 12 groups of 5 digits.
     * Both users see the exact same number regardless of who is "self" or "peer".
     */
    fun computeSafetyNumber(
        myPublicKeyBase64: String,
        peerPublicKeyBase64: String
    ): String {
        val sorted = listOf(myPublicKeyBase64, peerPublicKeyBase64).sorted()
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("${sorted[0]}|${sorted[1]}".toByteArray(Charsets.UTF_8))

        // Build 12 deterministic 5-digit blocks (60 digits total)
        val blocks = (0 until 12).map { i ->
            val offset = (i * 2) % digest.size
            val b0 = digest[offset].toInt() and 0xFF
            val b1 = digest[(offset + 1) % digest.size].toInt() and 0xFF
            val b2 = digest[(offset + 2) % digest.size].toInt() and 0xFF
            val value = ((b0 shl 16) or (b1 shl 8) or b2) % 100_000
            "%05d".format(value)
        }
        return blocks.joinToString(" ")
    }

    fun isPeerVerified(context: Context, peerUid: String, safetyNumber: String): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString("$PREF_VERIFIED_PREFIX$peerUid", null) == safetyNumber
    }

    fun setPeerVerified(context: Context, peerUid: String, safetyNumber: String, verified: Boolean) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            if (verified) putString("$PREF_VERIFIED_PREFIX$peerUid", safetyNumber)
            else remove("$PREF_VERIFIED_PREFIX$peerUid")
        }.apply()
    }

    private fun deriveConversationKey(
        context: Context,
        peerPublicKeyBase64: String,
        chatId: String
    ): SecretKey {
        val myPrivate = getPrivateKey(context)
        val peerPublic = decodePublicKey(peerPublicKeyBase64)

        val agreement = KeyAgreement.getInstance("ECDH")
        agreement.init(myPrivate)
        agreement.doPhase(peerPublic, true)
        val sharedSecret = agreement.generateSecret()

        // HKDF-SHA256 Extract & Expand -> 32-byte AES-256 key
        val salt = "kalyx-e2ee-v1".toByteArray(Charsets.UTF_8)
        val info = "chat:$chatId".toByteArray(Charsets.UTF_8)
        val prk = hmacSha256(salt, sharedSecret)
        val okm = hmacSha256(prk, info + byteArrayOf(0x01))
        return SecretKeySpec(okm, 0, 32, "AES")
    }

    private fun hmacSha256(key: ByteArray, data: ByteArray): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        return mac.doFinal(data)
    }

    private fun getOrCreateMasterKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        (ks.getKey(MASTER_KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            MASTER_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        kg.init(spec)
        return kg.generateKey()
    }

    private fun wrapPrivateKey(rawPkcs8: ByteArray): Pair<String, String> {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateMasterKey())
        val encrypted = cipher.doFinal(rawPkcs8)
        return Base64.encodeToString(encrypted, Base64.NO_WRAP) to
            Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
    }

    private fun unwrapPrivateKey(wrappedB64: String, ivB64: String): ByteArray {
        val iv = Base64.decode(ivB64, Base64.NO_WRAP)
        val encrypted = Base64.decode(wrappedB64, Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateMasterKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(encrypted)
    }
}
