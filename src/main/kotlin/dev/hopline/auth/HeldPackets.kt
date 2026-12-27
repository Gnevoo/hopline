// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.auth

/**
 * What a guest's other mods send while the password is still missing. Dropping it would be safe but final: many mods
 * ask for something once, on joining (Simple Voice Chat asks for its key), and would stay broken for the whole
 * session. So it waits here and is delivered, in order, once the password is right.
 */
class HeldPackets(private val maxCount: Int = 64, private val maxBytes: Int = 256 * 1024) {
    private val waiting = ArrayList<Runnable>()
    private var bytes = 0
    private var closed = false

    /** False when nothing is held any more and the packet must be handled as usual. Past the limits it is dropped. */
    @Synchronized
    fun hold(size: Int, deliver: Runnable): Boolean {
        if (closed) return false
        if (waiting.size < maxCount && size <= maxBytes - bytes) {
            waiting.add(deliver)
            bytes += size
        }
        return true
    }

    /** The password was right: everything held runs now, on the caller's thread. */
    fun deliver() = close().forEach(Runnable::run)

    /** Stops holding, and returns what was waiting. */
    @Synchronized
    fun close(): List<Runnable> {
        closed = true
        return ArrayList(waiting).also { waiting.clear() }
    }
}
