// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.p2p

import dev.hopline.Hopline
import dev.hopline.util.GamePort
import java.io.IOException
import java.net.InetSocketAddress
import java.nio.channels.DatagramChannel

/** The UDP port of the host's Plasmo Voice server in a world opened to LAN; `PlasmoVoiceAddon` asks before it starts. */
object PlasmoHostPort {
    private val port get() = VoiceMod.PLASMO.hostPort

    /** The add-on is in place: every voice server from now on asks here first. */
    @JvmStatic
    fun willOpen() {
        port.managed = true
    }

    /**
     * The port to start on instead of [wanted] on address [ip]: the same one if it is free. Plasmo Voice tells its
     * guests the port it really has, unless its config names one; so a port from the config is never changed.
     */
    @JvmStatic
    fun choose(ip: String, wanted: Int): Int {
        if (wanted <= 0 || VoiceMods.plasmoPort(0) != 0 || isFree(ip, wanted)) return wanted
        val other = port.offeredFor(wanted)?.takeIf { it != wanted && isFree(ip, it) } ?: GamePort.free()
        Hopline.LOG.info("Voice chat: another mod or program holds UDP port {}; Plasmo Voice uses {} instead", wanted, other)
        return other
    }

    @JvmStatic
    fun started(wanted: Int, actual: Int, server: Any) = port.opened(wanted, actual, server)

    @JvmStatic
    fun stopped(server: Any) = port.closed(server)

    private fun isFree(ip: String, port: Int): Boolean = try {
        DatagramChannel.open().use { it.bind(InetSocketAddress(ip, port)) }
        true
    } catch (_: IOException) {
        false
    }
}
