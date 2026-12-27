// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.p2p

import dev.hopline.Hopline
import dev.hopline.util.GamePort
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketAddress
import java.net.SocketException

/** The UDP socket of the host's voice server: like Simple Voice Chat's own, but a busy port makes it take another one. */
internal class HostVoiceSocket {
    @Volatile
    private var socket: DatagramSocket? = null

    val isClosed: Boolean get() = socket?.isClosed ?: true
    val localPort: Int get() = socket?.localPort ?: -1

    fun open(port: Int, bindAddress: String) {
        check(socket == null) { "Socket already opened" }
        val address = bindAddress.takeIf { it.isNotEmpty() }?.let { runCatching { InetAddress.getByName(it) }.getOrNull() }
        val opened = try {
            bind(port, address)
        } catch (_: SocketException) {
            bindElsewhere(port, address)
        }
        socket = opened
        VoiceMod.SVC.hostPort.opened(port, opened.localPort, this)
    }

    private fun bindElsewhere(port: Int, address: InetAddress?): DatagramSocket {
        val other = VoiceMod.SVC.hostPort.offeredFor(port)?.takeIf { it != port } ?: GamePort.free()
        val opened = try {
            bind(other, address)
        } catch (_: SocketException) {
            bind(0, address)
        }
        Hopline.LOG.info("Voice chat: another mod or program holds UDP port {}; the voice server uses {} instead", port, opened.localPort)
        return opened
    }

    private fun bind(port: Int, address: InetAddress?): DatagramSocket = try {
        DatagramSocket(port, address)
    } catch (e: SocketException) {
        // As Simple Voice Chat does: an address this computer does not have means any address.
        if (address == null || address.isAnyLocalAddress) throw e
        DatagramSocket(port)
    }

    fun read(): GuestVoiceSocket.Packet {
        val packet = DatagramPacket(ByteArray(BUFFER_SIZE), BUFFER_SIZE)
        checkNotNull(socket) { "Socket not opened yet" }.receive(packet)
        return GuestVoiceSocket.Packet(packet.data.copyOf(packet.length), System.currentTimeMillis(), packet.socketAddress)
    }

    fun send(data: ByteArray, address: SocketAddress) {
        socket?.send(DatagramPacket(data, data.size, address))
    }

    fun close() {
        VoiceMod.SVC.hostPort.closed(this)
        socket?.close()
    }

    companion object {
        private const val BUFFER_SIZE = 4096

        /** Only in the game client: on a dedicated server, Simple Voice Chat's own port is the owner's business. */
        @Volatile
        var enabled: Boolean = false

        /** The plugin is in place: every voice server from now on says which port it got. */
        @JvmStatic
        fun willOpen() {
            VoiceMod.SVC.hostPort.managed = true
        }

        @JvmStatic
        fun create(): HostVoiceSocket? = if (enabled) HostVoiceSocket() else null
    }
}
