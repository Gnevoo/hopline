// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.compat.java8

import org.bouncycastle.crypto.InvalidCipherTextException
import org.bouncycastle.crypto.modes.ChaCha20Poly1305
import org.bouncycastle.crypto.params.AEADParameters
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters
import org.bouncycastle.crypto.params.Ed25519PublicKeyParameters
import org.bouncycastle.crypto.params.KeyParameter
import org.bouncycastle.crypto.signers.Ed25519Signer
import org.bouncycastle.math.ec.rfc7748.X25519
import java.security.InvalidKeyException
import java.security.KeyPair
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom

/** A raw 32-byte key; [getEncoded] is [header] (the DER wrapping newer Java versions write) plus the key. */
internal abstract class RawKey(
    private val name: String,
    private val encoding: String,
    private val header: ByteArray,
    raw: ByteArray,
) : java.security.Key {
    val raw: ByteArray = raw.copyOf()

    init {
        if (raw.size != SIZE) throw InvalidKeyException("$name key must be $SIZE bytes, got ${raw.size}")
    }

    override fun getAlgorithm(): String = name
    override fun getFormat(): String = encoding
    override fun getEncoded(): ByteArray = header + raw
    override fun toString(): String = "$name key"

    companion object {
        const val SIZE = 32

        /** The key at the end of [encoded] once its DER [header] is checked. */
        fun unwrap(encoded: ByteArray, header: ByteArray): ByteArray {
            if (encoded.size != header.size + SIZE || !encoded.copyOf(header.size).contentEquals(header)) {
                throw InvalidKeyException("unexpected key encoding")
            }
            return encoded.copyOfRange(header.size, encoded.size)
        }

        fun publicHeader(curve: Int): ByteArray = byteArrayOf(0x30, 0x2a, 0x30, 0x05, 0x06, 0x03, 0x2b, 0x65, curve.toByte(), 0x03, 0x21, 0x00)

        fun privateHeader(curve: Int): ByteArray =
            byteArrayOf(0x30, 0x2e, 0x02, 0x01, 0x00, 0x30, 0x05, 0x06, 0x03, 0x2b, 0x65, curve.toByte(), 0x04, 0x22, 0x04, 0x20)
    }
}

/** X25519 (RFC 7748), which Java only has from version 11 on. */
internal object X25519Keys {
    private const val OID = 0x6e

    class Public(raw: ByteArray) : RawKey("X25519", "X.509", publicHeader(OID), raw), PublicKey
    class Private(raw: ByteArray) : RawKey("X25519", "PKCS#8", privateHeader(OID), raw), PrivateKey

    fun generate(): KeyPair {
        val secret = ByteArray(RawKey.SIZE)
        X25519.generatePrivateKey(SecureRandom(), secret)
        val public = ByteArray(RawKey.SIZE)
        X25519.generatePublicKey(secret, 0, public, 0)
        return KeyPair(Public(public), Private(secret))
    }

    fun agree(privateKey: PrivateKey, publicKey: PublicKey): ByteArray {
        val secret = ByteArray(RawKey.SIZE)
        // False for an all-zero result, i.e. a public key of small order: refused like newer Java does.
        if (!X25519.calculateAgreement((privateKey as Private).raw, 0, (publicKey as Public).raw, 0, secret, 0)) {
            throw InvalidKeyException("Point has small order")
        }
        return secret
    }
}

/** Ed25519 (RFC 8032), which Java only has from version 15 on. */
internal object Ed25519Keys {
    private const val OID = 0x70

    class Public(raw: ByteArray) : RawKey("Ed25519", "X.509", publicHeader(OID), raw), PublicKey
    class Private(raw: ByteArray) : RawKey("Ed25519", "PKCS#8", privateHeader(OID), raw), PrivateKey

    fun generate(): KeyPair {
        val seed = ByteArray(RawKey.SIZE).also(SecureRandom()::nextBytes)
        return KeyPair(Public(publicOf(seed)), Private(seed))
    }

    fun decodePublic(encoded: ByteArray): PublicKey = Public(RawKey.unwrap(encoded, RawKey.publicHeader(OID)))

    fun decodePrivate(encoded: ByteArray): PrivateKey = Private(RawKey.unwrap(encoded, RawKey.privateHeader(OID)))

    fun publicOf(seed: ByteArray): ByteArray = Ed25519PrivateKeyParameters(seed, 0).generatePublicKey().encoded

    fun sign(seed: ByteArray, message: ByteArray): ByteArray = Ed25519Signer().run {
        init(true, Ed25519PrivateKeyParameters(seed, 0))
        update(message, 0, message.size)
        generateSignature()
    }

    fun sign(key: PrivateKey, message: ByteArray): ByteArray = sign((key as Private).raw, message)

    fun verify(publicKey: ByteArray, message: ByteArray, signature: ByteArray): Boolean = Ed25519Signer().run {
        init(false, Ed25519PublicKeyParameters(publicKey, 0))
        update(message, 0, message.size)
        verifySignature(signature)
    }
}

/** ChaCha20-Poly1305 (RFC 8439), which Java only has from version 11 on. */
internal object ChaChaPoly {
    private const val TAG_BITS = 128

    fun seal(key: ByteArray, nonce: ByteArray, plaintext: ByteArray, aad: ByteArray): ByteArray =
        run(true, key, nonce, plaintext, aad)

    /** Null when the tag does not match. */
    fun open(key: ByteArray, nonce: ByteArray, sealed: ByteArray, aad: ByteArray): ByteArray? = try {
        run(false, key, nonce, sealed, aad)
    } catch (_: InvalidCipherTextException) {
        null
    }

    private fun run(encrypt: Boolean, key: ByteArray, nonce: ByteArray, input: ByteArray, aad: ByteArray): ByteArray {
        val cipher = ChaCha20Poly1305()
        cipher.init(encrypt, AEADParameters(KeyParameter(key), TAG_BITS, nonce, aad))
        val out = ByteArray(cipher.getOutputSize(input.size))
        val n = cipher.processBytes(input, 0, input.size, out, 0)
        cipher.doFinal(out, n)
        return out
    }
}
