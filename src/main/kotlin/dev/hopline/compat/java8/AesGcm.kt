// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.compat.java8

import org.bouncycastle.crypto.InvalidCipherTextException
import org.bouncycastle.crypto.engines.AESEngine
import org.bouncycastle.crypto.modes.GCMBlockCipher
import org.bouncycastle.crypto.params.AEADParameters
import org.bouncycastle.crypto.params.KeyParameter

/**
 * AES-256-GCM without Java's own cipher: until 8u161 that one refuses keys over 128 bits ("Illegal key size"),
 * and the Java that Mojang's launcher installs on Windows for these Minecraft versions is 8u51.
 */
internal object AesGcm {
    private const val TAG_BITS = 128

    /** The ciphertext followed by its 16-byte tag, as `AES/GCM/NoPadding` returns it. */
    fun seal(key: ByteArray, nonce: ByteArray, plaintext: ByteArray): ByteArray = run(true, key, nonce, plaintext)

    /** Null when the tag does not match. */
    fun open(key: ByteArray, nonce: ByteArray, sealed: ByteArray): ByteArray? = try {
        run(false, key, nonce, sealed)
    } catch (_: InvalidCipherTextException) {
        null
    }

    private fun run(encrypt: Boolean, key: ByteArray, nonce: ByteArray, input: ByteArray): ByteArray {
        val cipher = GCMBlockCipher.newInstance(AESEngine.newInstance())
        cipher.init(encrypt, AEADParameters(KeyParameter(key), TAG_BITS, nonce))
        val out = ByteArray(cipher.getOutputSize(input.size))
        val n = cipher.processBytes(input, 0, input.size, out, 0)
        cipher.doFinal(out, n)
        return out
    }
}
