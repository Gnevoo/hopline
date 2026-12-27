// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.p2p

import dev.hopline.auth.AuthCore
import dev.hopline.p2p.relay.RelayFrames
import dev.hopline.p2p.relay.RelayIdentity
import dev.hopline.util.Blake3
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Published vectors, the same for every Minecraft version: Java 8 (1.16.5) does these with Bouncy
 * Castle and newer versions with the JDK, and players on both must understand each other.
 */
class CryptoVectorsTest {
    private fun hex(s: String): ByteArray = s.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    @Test
    fun `x25519 matches rfc 7748`() {
        val scalar = hex("a546e36bf0527c9d3b16154b82465edd62144c0ac1fc5a18506a2244ba449ac4")
        val point = hex("e6db6867583030db3594c1a424b15f7c726624ec26b3353b10a903a6d0ab1c4c")
        val key = Crypto.decodePrivateKey(scalar)
        assertArrayEquals(
            hex("c3da55379de9c6908e94ea4df28d084f32eccf03491c71f754b4075577a28552"),
            Crypto.x25519(key, Crypto.decodePublicKey(point)),
        )
        assertArrayEquals(scalar, Crypto.encodePrivateKey(key))
        assertArrayEquals(point, Crypto.encodePublicKey(Crypto.decodePublicKey(point)))
    }

    @Test
    fun `chacha20 poly1305 matches rfc 8439`() {
        val key = ByteArray(32) { (0x80 + it).toByte() }
        val nonce = hex("070000004041424344454647")
        val aad = hex("50515253c0c1c2c3c4c5c6c7")
        val plain = ("Ladies and Gentlemen of the class of '99: If I could offer you only one tip for the future, " +
            "sunscreen would be it.").toByteArray(Charsets.US_ASCII)
        val sealed = hex(
            "d31a8d34648e60db7b86afbc53ef7ec2a4aded51296e08fea9e2b5a736ee62d63dbea45e8ca9671282fafb69da92728b" +
                "1a71de0a9e060b2905d6a5b67ecd3b3692ddbd7f2d778b8c9803aee328091b58fab324e4fad675945585808b4831d7bc" +
                "3ff4def08e4b7a9de576d26586cec64b61161ae10b594f09e26a7e902ecbd0600691",
        )
        assertArrayEquals(sealed, Crypto.sealAead(key, nonce, plain, aad))
        assertArrayEquals(plain, Crypto.openAead(key, nonce, sealed, aad))
        assertNull(Crypto.openAead(key, nonce, sealed.copyOf().also { it[0] = (it[0] + 1).toByte() }, aad))
    }

    /** Test cases 13 to 15 of the GCM specification (McGrew and Viega), in the format of the join requests. */
    @Test
    fun `join requests match the aes 256 gcm vectors`() {
        val key = hex("feffe9928665731c6d6a8f9467308308feffe9928665731c6d6a8f9467308308")
        val plain = hex(
            "d9313225f88406e5a55909c5aff5269a86a7a9531534f7da2e4c303d8a318a72" +
                "1c3c0c95956809532fcf0e2449a6b525b16aedf5aa0de657ba637b391aafd255",
        )
        val sealed = hex(
            "cafebabefacedbaddecaf888" +
                "522dc1f099567d07f47f37a32a84427d643a8cdcbfe5c0c97598a2bd2555d1aa" +
                "8cb08e48590dbb3da7b08b1056828838c5f61e6393ba7a0abcc9f662898015ad" +
                "b094dac5d93471bdec1a502270e3cc6c",
        )
        fun open(key: ByteArray, payload: ByteArray) =
            SignalCrypto.open(key, Base64.getUrlEncoder().withoutPadding().encodeToString(payload))

        assertArrayEquals(plain, open(key, sealed))
        for (i in sealed.indices) assertNull(open(key, sealed.copyOf().also { it[i] = (it[i] + 1).toByte() }), "byte $i changed")
        val zeros = ByteArray(32)
        assertArrayEquals(ByteArray(0), open(zeros, ByteArray(12) + hex("530f8afbc74536b9a963b4f1c4cb738b")))
        assertArrayEquals(
            ByteArray(16),
            open(zeros, ByteArray(12) + hex("cea7403d4d606b6e074ec5d3baf39d18d0d1c8a799996bf0265b98b5d48ab919")),
        )
    }

    /** What released versions do with javax.crypto, against what this one does on the Java of this Minecraft version. */
    @Test
    fun `join requests are understood by released versions and the other way round`() {
        val random = java.util.Random(7)
        fun bytes(size: Int) = ByteArray(size).also(random::nextBytes)
        fun java(mode: Int, key: ByteArray, nonce: ByteArray, input: ByteArray) = Cipher.getInstance("AES/GCM/NoPadding").run {
            init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
            doFinal(input)
        }
        for (size in (0..70) + listOf(255, 256, 257, 1000, 4096, 20_000)) {
            val key = bytes(32)
            val plain = bytes(size)
            val sealed = Base64.getUrlDecoder().decode(SignalCrypto.seal(key, plain))
            assertArrayEquals(plain, java(Cipher.DECRYPT_MODE, key, sealed.copyOf(12), sealed.copyOfRange(12, sealed.size)), "sealed here, $size bytes")

            val nonce = bytes(12)
            val released = Base64.getUrlEncoder().withoutPadding().encodeToString(nonce + java(Cipher.ENCRYPT_MODE, key, nonce, plain))
            assertArrayEquals(plain, SignalCrypto.open(key, released), "sealed by javax.crypto, $size bytes")
        }
    }

    @Test
    fun `ed25519 and the saved relay identity match rfc 8032`(@TempDir dir: Path) {
        val seed = hex("9d61b19deffd5a60ba844af492ec2cc44449c5697b326919703bac031cae7f60")
        val public = hex("d75a980182b10ab7d54bfed3c964073a0ee172f3daa62325af021a68f707511a")
        val signature = hex(
            "e5564300c360ac729086e2cc806e828a84877f1eb8e5d974d873e065224901555fb8821590a33bacc61e39701cf9b46b" +
                "d25bf5f0595bbe24655141438e7a100b",
        )
        assertArrayEquals(signature, AuthCore.sign(seed, ByteArray(0)))
        assertTrue(AuthCore.verify(public, ByteArray(0), signature))

        // The identity file as Java writes it (PKCS#8 and X.509), so it survives a change of version.
        val file = dir.resolve("relay-identity.txt")
        val base64 = Base64.getEncoder()
        val saved = base64.encodeToString(hex("302e020100300506032b657004220420") + seed) + "\n" +
            base64.encodeToString(hex("302a300506032b6570032100") + public) + "\n"
        Files.write(file, saved.toByteArray(Charsets.US_ASCII))
        val identity = RelayIdentity.loadOrCreate(file)
        assertArrayEquals(public, identity.endpointId)
        assertEquals(saved, String(Files.readAllBytes(file), Charsets.US_ASCII))
        val challenge = ByteArray(RelayFrames.CHALLENGE_SIZE) { it.toByte() }
        assertArrayEquals(
            AuthCore.sign(seed, Blake3.deriveKey(RelayFrames.CHALLENGE_CONTEXT, challenge)),
            identity.signChallenge(challenge),
        )
    }
}
