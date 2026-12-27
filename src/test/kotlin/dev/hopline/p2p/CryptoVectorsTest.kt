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
