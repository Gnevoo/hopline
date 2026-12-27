// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.p2p

import dev.hopline.Hopline
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.atomic.AtomicBoolean
//? if >=1.17 {
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
//?} else
/*import dev.hopline.compat.java8.AesGcm*/

/**
 * AES-GCM sealing shared by the ntfy channel and the encrypted cloud signaling file.
 * Payload = nonce (12 bytes) || ciphertext+tag, encoded as URL-safe base64 without padding.
 */
internal object SignalCrypto {
    private const val NONCE_SIZE = 12
    private const val TAG_BITS = 128
    private const val TAG_BYTES = TAG_BITS / 8

    private val secureRandom = SecureRandom()
    private val b64Encoder = Base64.getUrlEncoder().withoutPadding()
    private val b64Decoder = Base64.getUrlDecoder()
    private val failureLogged = AtomicBoolean()

    fun seal(key: ByteArray, plain: ByteArray): String {
        require(key.size == 32) { "signal key must be 32 bytes" }
        val nonce = ByteArray(NONCE_SIZE)
        secureRandom.nextBytes(nonce)
        val ciphertext = encrypt(key, nonce, plain)
        val payload = ByteArray(NONCE_SIZE + ciphertext.size)
        System.arraycopy(nonce, 0, payload, 0, NONCE_SIZE)
        System.arraycopy(ciphertext, 0, payload, NONCE_SIZE, ciphertext.size)
        return b64Encoder.encodeToString(payload)
    }

    /** Null when [text] was not sealed with [key]. A Java that cannot decrypt at all also leaves a warning, once. */
    fun open(key: ByteArray, text: String): ByteArray? {
        if (key.size != 32) return null
        val payload = try {
            b64Decoder.decode(text)
        } catch (_: IllegalArgumentException) {
            return null
        }
        if (payload.size < NONCE_SIZE + TAG_BYTES) return null
        return try {
            decrypt(key, payload.copyOfRange(0, NONCE_SIZE), payload.copyOfRange(NONCE_SIZE, payload.size))
        } catch (e: Exception) {
            if (failureLogged.compareAndSet(false, true)) {
                Hopline.LOG.warn(
                    "P2P: this Java ({}) cannot decrypt join requests, so nobody can join over the internet: {}",
                    System.getProperty("java.version"), e.toString(),
                )
            }
            null
        }
    }

    //? if >=1.17 {
    private fun encrypt(key: ByteArray, nonce: ByteArray, plain: ByteArray): ByteArray =
        cipher(Cipher.ENCRYPT_MODE, key, nonce).doFinal(plain)

    /** Null when the tag does not match. */
    private fun decrypt(key: ByteArray, nonce: ByteArray, sealed: ByteArray): ByteArray? = try {
        cipher(Cipher.DECRYPT_MODE, key, nonce).doFinal(sealed)
    } catch (_: AEADBadTagException) {
        null
    }

    private fun cipher(mode: Int, key: ByteArray, nonce: ByteArray): Cipher =
        Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, nonce))
        }
    //?} else {
    /*// Early Java 8 updates refuse 256-bit keys: see AesGcm.
    private fun encrypt(key: ByteArray, nonce: ByteArray, plain: ByteArray): ByteArray = AesGcm.seal(key, nonce, plain)

    private fun decrypt(key: ByteArray, nonce: ByteArray, sealed: ByteArray): ByteArray? = AesGcm.open(key, nonce, sealed)
    *///?}
}
