// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mods

import com.google.gson.JsonObject
import dev.hopline.Hopline
import dev.hopline.invite.HopInvite
import dev.hopline.p2p.NtfySignal
import dev.hopline.p2p.P2pSignal
import dev.hopline.p2p.PresenceResponder
import dev.hopline.p2p.relay.RelayClient
import dev.hopline.p2p.relay.RelayIdentity
import dev.hopline.p2p.relay.RelayMap
import dev.hopline.p2p.relay.RelaySignal
import dev.hopline.util.Json
import dev.hopline.util.parseJson
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.concurrent.Future
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * How a guest asks the host which mods it plays with, before connecting: through the host's relay, sealed with the
 * invite's key like a presence ping. The guest asks for one piece after another. A host without this ignores the
 * question, and then the guest joins as it always did.
 */
internal object ModListQuery {
    private const val PIECE_BYTES = 8 * 1024
    private const val MAX_PIECES = 64
    private const val MAX_LIST_BYTES = 4 * 1024 * 1024
    private const val RETRY_MILLIS = 700L
    private const val WAIT_MILLIS = 15_000L
    private const val WAIT_UNSURE_MILLIS = 3_000L

    data class Piece(val n: String, val i: Int, val of: Int, val d: String)

    fun question(nonce: String, index: Int): ByteArray =
        JsonObject().apply { addProperty("n", nonce); addProperty("i", index) }.toString().toByteArray(Charsets.UTF_8)

    /**
     * Host: answers with pieces of [list]; not at all when it is too big to be passed this way. Without a [list] it only
     * says that there is none, so that the guest does not wait: nothing about the mods leaves this game.
     */
    class Host(list: SharedModList?) {
        private val shares = list != null
        private val packed = list?.let { pack(it.toJson()) } ?: ByteArray(0)
        private val pieces = (packed.size + PIECE_BYTES - 1) / PIECE_BYTES
        private val limit = PresenceResponder(sourceLimit = 2 * MAX_PIECES, globalLimit = 20 * MAX_PIECES)

        fun answer(source: ByteArray, question: ByteArray): ByteArray? = try {
            val asked = parseJson(String(question, Charsets.UTF_8)).asJsonObject
            val nonce = asked.get("n").asString
            val index = asked.get("i").asInt
            if (!shares && nonce.length <= 64 && limit.allow(source)) {
                Json.compact.toJson(Piece(nonce, index, 0, "")).toByteArray(Charsets.UTF_8)
            } else if (nonce.length > 64 || pieces > MAX_PIECES || index !in 0 until pieces || !limit.allow(source)) {
                null
            } else {
                val from = index * PIECE_BYTES
                val data = packed.copyOfRange(from, minOf(from + PIECE_BYTES, packed.size))
                Json.compact.toJson(Piece(nonce, index, pieces, Base64.getEncoder().encodeToString(data))).toByteArray(Charsets.UTF_8)
            }
        } catch (_: Exception) {
            null
        }
    }

    /** Guest: puts the pieces together, whatever the way they come. [ask] sends one question; [next] waits for one answer. */
    fun collect(nonce: String, deadlineNanos: Long, ask: (ByteArray) -> Unit, next: (millis: Long) -> ByteArray?): SharedModList? {
        val whole = ByteArrayOutputStream()
        var index = 0
        var of = 1
        while (index < of) {
            ask(question(nonce, index))
            val retryAt = System.nanoTime() + RETRY_MILLIS * 1_000_000L
            while (true) {
                val now = System.nanoTime()
                if (now >= deadlineNanos) return null
                if (now >= retryAt) break
                val piece = next(((minOf(deadlineNanos, retryAt) - now) / 1_000_000L).coerceAtLeast(1))?.let(::pieceOf) ?: continue
                if (piece.n != nonce || piece.i != index || piece.of !in 0..MAX_PIECES) continue
                if (piece.of == 0) return null // the host does not share its list
                whole.write(Base64.getDecoder().decode(piece.d))
                of = piece.of
                index++
                break
            }
        }
        return unpack(whole.toByteArray())?.let(SharedModList::fromJson)
    }

    private fun pieceOf(bytes: ByteArray): Piece? = try {
        parseJson(String(bytes, Charsets.UTF_8)).asJsonObject.let {
            Piece(it.get("n").asString, it.get("i").asInt, it.get("of").asInt, it.get("d").asString)
        }
    } catch (_: Exception) {
        null
    }

    /** The host's mods, or null when it does not say within [timeoutMillis]. Blocks. Never logs the invite. */
    fun fetch(invite: HopInvite, timeoutMillis: Long): SharedModList? {
        val deadline = System.nanoTime() + timeoutMillis * 1_000_000L
        var client: RelayClient? = null
        return try {
            val offer = invite.transports.firstOrNull { it.type == P2pSignal.TRANSPORT_TYPE }?.let(P2pSignal::decodeOffer) ?: return null
            val relayUrl = offer.relay ?: return null
            val hostId = offer.rid?.let { P2pSignal.decodeBase64(it) }?.takeIf { it.size == 32 } ?: return null
            if (RelayMap.relays().isEmpty()) return null
            val key = NtfySignal.key(invite.room, offer.pub)
            val answers = LinkedBlockingQueue<ByteArray>()
            val connected = java.util.concurrent.CountDownLatch(1)
            val relay = RelayClient(
                relayUrl = relayUrl,
                identity = RelayIdentity.generate(),
                authToken = RelayMap.tokenFor(relayUrl),
                onDatagram = { source, data ->
                    if (source.contentEquals(hostId)) {
                        RelaySignal.decode(data, RelaySignal.KIND_MODS_ANSWER)?.let { NtfySignal.open(key, it) }?.let(answers::add)
                    }
                },
                onStateChange = { if (it == RelayClient.State.CONNECTED) connected.countDown() },
            )
            client = relay
            relay.start()
            if (!connected.await((deadline - System.nanoTime()).coerceAtLeast(0), TimeUnit.NANOSECONDS)) return null
            collect(
                java.util.UUID.randomUUID().toString(), deadline,
                ask = { relay.send(hostId, RelaySignal.encode(RelaySignal.KIND_MODS, NtfySignal.seal(key, it))) },
                next = { answers.poll(it, TimeUnit.MILLISECONDS) },
            )
        } catch (e: InterruptedException) {
            null
        } catch (e: Exception) {
            Hopline.LOG.warn("The host's mods could not be asked for: {}", e.toString())
            null
        } finally {
            client?.let { runCatching { it.close() } }
        }
    }

    /**
     * The answer [asked] for with [invite], once there is a way to the host. The question goes through the relay, which
     * often takes longer than a direct way: entering without the answer ends in a disconnect when mods are missing.
     */
    fun await(
        asked: Future<SharedModList?>,
        invite: HopInvite,
        waitMillis: Long = if (invite.tellsMods) WAIT_MILLIS else WAIT_UNSURE_MILLIS,
    ): SharedModList? = try {
        asked.get(waitMillis, TimeUnit.MILLISECONDS)
            ?: null.also { Hopline.LOG.info("The host did not say which mods it has: joining without comparing them") }
    } catch (_: TimeoutException) {
        Hopline.LOG.warn("The host did not say which mods it has within {} ms: joining without comparing them", waitMillis)
        null
    }

    private fun pack(bytes: ByteArray): ByteArray =
        ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write(bytes) } }.toByteArray()

    /** Null when it is not gzip, or grows beyond what a list can be. */
    private fun unpack(bytes: ByteArray): ByteArray? = try {
        val out = ByteArrayOutputStream()
        GZIPInputStream(ByteArrayInputStream(bytes)).use { input ->
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                out.write(buffer, 0, n)
                if (out.size() > MAX_LIST_BYTES) return null
            }
        }
        out.toByteArray()
    } catch (_: java.io.IOException) {
        null
    }
}
