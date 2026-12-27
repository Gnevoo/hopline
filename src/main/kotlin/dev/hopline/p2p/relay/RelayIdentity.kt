// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.p2p.relay

import dev.hopline.Hopline
import java.nio.file.Files
import java.nio.file.Path
import java.security.KeyPair
//? if >=1.17 {
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
//?} else
/*import dev.hopline.compat.java8.Ed25519Keys*/

/**
 * This install's Ed25519 identity on the relays: [endpointId] is the raw 32-byte public key that
 * other peers address packets to. It only names us on the relay; Hopline's own end-to-end
 * encryption keys stay separate.
 */
internal class RelayIdentity(private val keyPair: KeyPair) {
    val endpointId: ByteArray = run {
        val encoded = keyPair.public.encoded
        encoded.copyOfRange(encoded.size - RelayFrames.KEY_SIZE, encoded.size)
    }

    /** Signs the relay challenge exactly as iroh-relay expects. */
    fun signChallenge(challenge: ByteArray): ByteArray {
        val message = dev.hopline.util.Blake3.deriveKey(RelayFrames.CHALLENGE_CONTEXT, challenge)
        //? if >=1.17 {
        return Signature.getInstance("Ed25519").run {
            initSign(keyPair.private)
            update(message)
            sign()
        }
        //?} else
        /*return Ed25519Keys.sign(keyPair.private, message)*/
    }

    override fun toString(): String = "RelayIdentity(${shortId(endpointId)})"

    companion object {
        fun generate(): RelayIdentity =
            //? if >=1.17 {
            RelayIdentity(KeyPairGenerator.getInstance("Ed25519").generateKeyPair())
            //?} else
            /*RelayIdentity(Ed25519Keys.generate())*/

        /** Loads the identity from [file], or creates and saves a new one there. */
        fun loadOrCreate(file: Path): RelayIdentity {
            try {
                if (Files.isRegularFile(file)) {
                    val lines = Files.readAllLines(file)
                    val decoder = java.util.Base64.getDecoder()
                    //? if >=1.17 {
                    val factory = KeyFactory.getInstance("Ed25519")
                    val private = factory.generatePrivate(PKCS8EncodedKeySpec(decoder.decode(lines[0].trim())))
                    val public = factory.generatePublic(X509EncodedKeySpec(decoder.decode(lines[1].trim())))
                    //?} else {
                    /*val private = Ed25519Keys.decodePrivate(decoder.decode(lines[0].trim()))
                    val public = Ed25519Keys.decodePublic(decoder.decode(lines[1].trim()))
                    *///?}
                    return RelayIdentity(KeyPair(public, private))
                }
            } catch (e: Exception) {
                Hopline.LOG.warn("Relay identity in {} is unreadable ({}); creating a new one", file, e.javaClass.simpleName)
            }
            val fresh = generate()
            val encoder = java.util.Base64.getEncoder()
            val text = encoder.encodeToString(fresh.keyPair.private.encoded) + "\n" +
                encoder.encodeToString(fresh.keyPair.public.encoded) + "\n"
            writeAtomic(file, text.toByteArray(Charsets.US_ASCII))
            restrictToOwner(file)
            return fresh
        }

        /** First 8 hex digits of an endpoint id, for logs. */
        fun shortId(id: ByteArray): String = id.take(4).joinToString("") { "%02x".format(it) }

        private fun restrictToOwner(file: Path) {
            try {
                val view = Files.getFileAttributeView(file, java.nio.file.attribute.PosixFileAttributeView::class.java)
                view?.setPermissions(java.nio.file.attribute.PosixFilePermissions.fromString("rw-------"))
            } catch (_: Exception) {
                // Windows: the config folder is already per-user.
            }
        }
    }
}

/** Writes [bytes] to [file] through a sibling temp file, so a crash never leaves it half-written. */
private fun writeAtomic(file: Path, bytes: ByteArray) {
    val target = file.toAbsolutePath()
    Files.createDirectories(target.parent)
    val tmp = Files.createTempFile(target.parent, target.fileName.toString(), ".tmp")
    try {
        Files.write(tmp, bytes)
        try {
            Files.move(tmp, target, java.nio.file.StandardCopyOption.ATOMIC_MOVE, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
        } catch (_: java.nio.file.AtomicMoveNotSupportedException) {
            Files.move(tmp, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
        }
    } finally {
        Files.deleteIfExists(tmp)
    }
}
