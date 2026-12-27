// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.p2p

import dev.hopline.join.TunnelGuests
import java.net.InetSocketAddress
import java.net.SocketAddress
import java.util.concurrent.TimeUnit

/**
 * Where one voice mod's server on the host really listens. In a world opened to LAN both voice mods want the game's
 * port number over UDP, but another mod may hold it already (Sable, of Create Aeronautics, always does). Hopline then
 * moves the voice server to a free port, and this remembers which one, and which one the guests were given.
 */
internal class HostVoicePort {
    private class Server(val wanted: Int, val actual: Int, val owner: Any)

    /** A Java Object, for its wait and notifyAll. */
    @Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")
    private val lock = Object()
    private var server: Server? = null

    /** The game port and the voice port that went out in this world's invites. */
    private var offered: Pair<Int, Int>? = null

    /** Hopline takes part in opening this voice server, so [opened] will be called for it. */
    @Volatile
    var managed: Boolean = false

    fun opened(wanted: Int, actual: Int, owner: Any): Unit = synchronized(lock) {
        server = Server(wanted, actual, owner)
        lock.notifyAll()
    }

    fun closed(owner: Any): Unit = synchronized(lock) {
        if (server?.owner === owner) server = null
    }

    /** Sharing ended: the next world has invites of its own. */
    fun forgetOffer(): Unit = synchronized(lock) { offered = null }

    /** The port the voice server listens on now, given the one it wanted (the game's) or the one of the invites. */
    fun actual(port: Int): Int = synchronized(lock) {
        val s = server ?: return port
        if (s.wanted == port || offered == s.wanted to port) s.actual else port
    }

    /** A voice server that restarts in the same world should come back on the port its guests know. */
    fun offeredFor(wanted: Int): Int? = synchronized(lock) { offered?.takeIf { it.first == wanted }?.second }

    /**
     * The port to give to guests of the world on [wanted]; the same one for as long as it is shared. The voice server
     * moves a moment after the world opens, so this waits for it, up to [waitMillis]. Never call it on a game thread.
     */
    fun offer(wanted: Int, waitMillis: Long = OFFER_WAIT_MILLIS): Int = synchronized(lock) {
        offeredFor(wanted)?.let { return it }
        if (managed) {
            val end = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(waitMillis)
            while (server?.wanted != wanted) {
                val left = TimeUnit.NANOSECONDS.toMillis(end - System.nanoTime())
                if (left <= 0) break
                lock.wait(left)
            }
        }
        // Another route may have asked, and answered, during the wait.
        offeredFor(wanted) ?: actual(wanted).also { offered = wanted to it }
    }

    /**
     * Simple Voice Chat's "voice host" for a player that connects from [remote], or null for the usual one. Guests of
     * a tunnel get the port of the invites, on which their Hopline waits for them.
     */
    fun voiceHostFor(remote: SocketAddress?): String? = synchronized(lock) {
        val s = server ?: return null
        val told = offeredFor(s.wanted) ?: s.actual
        when {
            s.actual == s.wanted && told == s.actual -> null
            remote !is InetSocketAddress -> "127.0.0.1:${s.actual}" // the host's own game
            TunnelGuests.isLoopback(remote) -> "127.0.0.1:$told"
            else -> s.actual.toString()
        }
    }

    companion object {
        private const val OFFER_WAIT_MILLIS = 3_000L

        @JvmStatic
        fun forgetOffers() = VoiceMod.entries.forEach { it.hostPort.forgetOffer() }
    }
}
