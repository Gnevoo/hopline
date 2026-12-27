// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.p2p

import dev.hopline.Hopline
import dev.hopline.util.Json
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/**
 * How a guest learns the host's current voice servers: its invite may be older than the host's voice mod, or name a
 * port of an earlier session. The guest asks over the established session, on a datagram channel of its own, and the
 * host answers. Only the guest starts: a host without this ignores the question (the channel's number is even, so
 * not even 1.0.0 takes it for a stream), and a guest without this never gets an answer it did not ask for.
 */
internal object VoiceQuery {
    const val CHANNEL = 7

    val ASK: ByteArray = "voice?".toByteArray(Charsets.UTF_8)

    private data class Answer(val vc: List<VoiceSpec>? = null)

    fun encodeAnswer(voices: List<VoiceSpec>): ByteArray = Json.compact.toJson(Answer(voices)).toByteArray(Charsets.UTF_8)

    /** The host's voice servers (none: an empty list), or null when [data] is not an answer. */
    fun decodeAnswer(data: ByteArray): List<VoiceSpec>? = try {
        Json.compact.fromJson(String(data, Charsets.UTF_8), Answer::class.java)?.vc?.let(P2pSignal::validVoices)
    } catch (_: Exception) {
        null
    }

    /** Host: answers the guests of [engine] with [voices]. */
    fun answer(engine: P2pEngine, voices: List<VoiceSpec>) {
        val answer = encodeAnswer(voices)
        engine.setDatagramHandler(CHANNEL) { sessionId, data ->
            if (data.contentEquals(ASK)) engine.sendDatagram(sessionId, answer, CHANNEL)
        }
    }
}

/**
 * The voice bridges of a guest's session. They start with what the invite says, so nothing waits for a host that
 * cannot answer, and follow the host's answer to [VoiceQuery] when it comes, usually long before the world loads.
 */
internal class GuestVoices(
    private val engine: P2pEngine,
    private val sessionId: Int,
    private val invited: List<VoiceSpec>,
    private val askMillis: Long = ASK_MILLIS,
) : AutoCloseable {
    /** [bridge] is null when it could not start (its local port is taken). */
    private class Running(val spec: VoiceSpec, val bridge: AutoCloseable?)

    private val lock = Any()
    private val running = LinkedHashMap<VoiceMod, Running>()
    private var noticeGiven = false

    @Volatile
    private var closed = false
    private var asker: Thread? = null

    fun start() {
        apply(invited)
        // "The host doesn't have it" waits until the host had its chance to say otherwise.
        val missing = synchronized(lock) { VoiceMod.entries.any { VoiceMods.installed(it) && it !in running } }
        if (!missing) giveNotice()
        asker = Thread({ ask() }, "Hopline-Voice-Ask").apply { isDaemon = true; start() }
    }

    private fun ask() {
        val answer = CompletableFuture<List<VoiceSpec>>()
        engine.setDatagramHandler(VoiceQuery.CHANNEL) { sid, data ->
            if (sid == sessionId) VoiceQuery.decodeAnswer(data)?.let { answer.complete(it) }
        }
        try {
            // Datagrams can get lost, and a host that just opened its world may not know its voice ports yet.
            val end = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(askMillis)
            var wait = FIRST_RETRY_MILLIS
            while (!closed && System.nanoTime() < end) {
                engine.sendDatagram(sessionId, VoiceQuery.ASK, VoiceQuery.CHANNEL)
                try {
                    apply(answer.get(wait, TimeUnit.MILLISECONDS))
                    break
                } catch (_: TimeoutException) {
                    wait = (wait * 2).coerceAtMost(MAX_RETRY_MILLIS)
                }
            }
        } catch (_: InterruptedException) {
            return
        } finally {
            engine.setDatagramHandler(VoiceQuery.CHANNEL, null)
        }
        giveNotice()
    }

    private fun apply(specs: List<VoiceSpec>) = synchronized(lock) {
        if (closed) return
        val wanted = LinkedHashMap<VoiceMod, VoiceSpec>()
        for (spec in specs) {
            val mod = VoiceMod.byId(spec.mod) ?: continue
            if (VoiceMods.installed(mod)) wanted.putIfAbsent(mod, spec)
        }
        for ((mod, old) in running.entries.toList()) {
            val spec = wanted[mod]
            if (spec == old.spec) continue
            Hopline.LOG.info("Voice chat: {} changed on the host since the invite", mod.displayName)
            val link = old.bridge as? GuestVoiceLink
            if (link != null && spec != null && spec.ch == old.spec.ch) {
                // The voice client may already have its socket: it stays, only the port moves.
                link.hostPort = spec.port
                running[mod] = Running(spec, link)
            } else {
                old.bridge?.close()
                running.remove(mod)
            }
        }
        for ((mod, spec) in wanted) {
            if (mod !in running) running[mod] = Running(spec, bridge(mod, spec))
        }
        val (active, failed) = running.entries.partition { it.value.bridge != null }
        VoiceStatus.guestBridges = active.map { VoiceEndpointInternal(it.key, it.value.spec.port) }
        VoiceStatus.guestFailed = failed.map { VoiceEndpointInternal(it.key, it.value.spec.port) }
        VoiceStatus.connectedAsGuest = true
    }

    private fun bridge(mod: VoiceMod, spec: VoiceSpec): AutoCloseable? =
        if (mod == VoiceMod.SVC && GuestVoiceLink.available) {
            GuestVoiceLink.start(engine, sessionId, spec.port, spec.ch)
        } else {
            GuestVoiceBridge.start(engine, sessionId, spec.port, spec.ch)
        }

    private fun giveNotice() = synchronized(lock) {
        if (closed || noticeGiven) return
        noticeGiven = true
        VoiceStatus.guestNoticePending = true
    }

    override fun close() {
        synchronized(lock) {
            if (closed) return
            closed = true
            running.values.forEach { it.bridge?.close() }
            running.clear()
        }
        asker?.interrupt()
    }

    private companion object {
        const val ASK_MILLIS = 10_000L
        const val FIRST_RETRY_MILLIS = 200L
        const val MAX_RETRY_MILLIS = 1_000L
    }
}
