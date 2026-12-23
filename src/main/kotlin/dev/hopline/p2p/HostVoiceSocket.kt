package dev.hopline.p2p

import dev.hopline.Hopline
import dev.hopline.join.TunnelGuests
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.SocketAddress
import java.net.SocketException

/**
 * Where the host's Simple Voice Chat server really listens. In a world opened to LAN it wants the game's port number
 * over UDP, but another mod may hold it already (Sable, of Create Aeronautics, always does). Then the voice server
 * would stay on a port that nobody is told about; [HostVoiceSocket] moves it to a free one and this remembers which.
 */
internal object HostVoicePort {
    private class Move(val wanted: Int, val actual: Int, val owner: HostVoiceSocket)

    @Volatile
    private var move: Move? = null

    /** The port the voice server listens on, given the one it [wanted] (the game's). */
    fun actual(wanted: Int): Int = move?.takeIf { it.wanted == wanted }?.actual ?: wanted

    /**
     * The "voice host" to give a player that connects from [remote], or null for the usual one. Guests of a tunnel get
     * the wanted port, the one in Hopline's offer: their packets reach the real one through [HostVoiceBridge]. It has to
     * be said, because Simple Voice Chat itself would tell them the real one.
     */
    @JvmStatic
    fun voiceHostFor(remote: SocketAddress?): String? {
        val move = move ?: return null
        return when {
            remote !is InetSocketAddress -> "127.0.0.1:${move.actual}" // the host's own game
            TunnelGuests.isLoopback(remote) -> "127.0.0.1:${move.wanted}"
            else -> move.actual.toString()
        }
    }

    internal fun moved(wanted: Int, actual: Int, owner: HostVoiceSocket) {
        move = Move(wanted, actual, owner)
    }

    internal fun closed(owner: HostVoiceSocket) {
        if (move?.owner === owner) move = null
    }
}

/** The UDP socket of the host's voice server: like Simple Voice Chat's own, but a busy port makes it take another one. */
internal class HostVoiceSocket {
    @Volatile
    private var socket: DatagramSocket? = null

    val isClosed: Boolean get() = socket?.isClosed ?: true
    val localPort: Int get() = socket?.localPort ?: -1

    fun open(port: Int, bindAddress: String) {
        check(socket == null) { "Socket already opened" }
        val address = bindAddress.takeIf { it.isNotEmpty() }?.let { runCatching { InetAddress.getByName(it) }.getOrNull() }
        socket = try {
            bind(port, address)
        } catch (_: SocketException) {
            bind(0, address).also {
                HostVoicePort.moved(port, it.localPort, this)
                Hopline.LOG.info("Voice chat: another mod or program holds UDP port {}; the voice server uses {} instead", port, it.localPort)
            }
        }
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
        HostVoicePort.closed(this)
        socket?.close()
    }

    companion object {
        private const val BUFFER_SIZE = 4096

        /** Only in the game client: on a dedicated server, Simple Voice Chat's own port is the owner's business. */
        @Volatile
        var enabled: Boolean = false

        @JvmStatic
        fun create(): HostVoiceSocket? = if (enabled) HostVoiceSocket() else null
    }
}
