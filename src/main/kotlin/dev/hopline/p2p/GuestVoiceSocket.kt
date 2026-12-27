// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.p2p

import dev.hopline.Hopline
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import java.net.SocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.LinkedBlockingQueue

/**
 * Guest side of Simple Voice Chat without any local UDP port: its API lets us be the socket of its client
 * ([GuestVoiceSocket]), so the voice packets go straight into the P2P session. [GuestVoiceBridge], which needs the
 * host's port number to be free on this computer, stays for Plasmo Voice and for when the API is not there.
 */
internal class GuestVoiceLink(
    @Volatile var hostPort: Int,
    private val toHost: (ByteArray) -> Unit,
    private val onClose: () -> Unit = {},
) : AutoCloseable {
    private val sockets = CopyOnWriteArrayList<GuestVoiceSocket>()

    init {
        current = this
    }

    /** A packet from the host's voice server. */
    fun fromHost(data: ByteArray) = sockets.forEach { it.offer(data) }

    internal fun send(data: ByteArray) = toHost(data)

    internal fun attach(socket: GuestVoiceSocket) {
        sockets.add(socket)
    }

    internal fun detach(socket: GuestVoiceSocket) {
        sockets.remove(socket)
    }

    override fun close() {
        if (current === this) current = null
        onClose()
        sockets.clear()
    }

    companion object {
        /** Set once Simple Voice Chat has registered our plugin (HoplineVoicechatPlugin). */
        @Volatile
        @JvmStatic
        var available: Boolean = false

        /** The P2P session this game is in as a guest, when its host has Simple Voice Chat. */
        @Volatile
        var current: GuestVoiceLink? = null
            private set

        fun start(engine: P2pEngine, sessionId: Int, hostPort: Int, channel: Int): GuestVoiceLink {
            val link = GuestVoiceLink(
                hostPort,
                toHost = { engine.sendDatagram(sessionId, it, channel) },
                onClose = { engine.setDatagramHandler(channel, null) },
            )
            engine.setDatagramHandler(channel) { sid, data -> if (sid == sessionId) link.fromHost(data) }
            Hopline.LOG.info("Voice chat: carried over P2P (host's UDP port {}, no local port needed)", hostPort)
            return link
        }

        /** The socket for a voice client that is about to connect; null outside a P2P session (use the default one). */
        @JvmStatic
        fun newSocket(): GuestVoiceSocket? = current?.let { GuestVoiceSocket(it) }
    }
}

/**
 * The UDP socket of a voice client. Packets for the host's voice server (loopback, the host's port) go through
 * [link]; anything else goes out as plain UDP, so a server with a voice address of its own keeps working.
 */
internal class GuestVoiceSocket(private val link: GuestVoiceLink) {
    class Packet(val data: ByteArray, val time: Long, val from: SocketAddress)

    private val queue = LinkedBlockingQueue<Packet>(QUEUE_SIZE)
    private val lock = Any()
    private var udp: DatagramSocket? = null

    @Volatile
    private var opened = false

    @Volatile
    private var closed = false

    val isClosed: Boolean get() = !opened || closed

    fun open() {
        link.attach(this)
        opened = true
    }

    /** Blocks until a packet arrives; throws once the socket is closed. */
    fun read(): Packet {
        if (isClosed) throw IOException("Voice socket is closed")
        val packet = queue.take()
        if (packet === END) throw IOException("Voice socket was closed")
        return packet
    }

    fun send(data: ByteArray, address: SocketAddress) {
        if (isClosed) return
        if (address is InetSocketAddress && address.port == link.hostPort && address.address?.isLoopbackAddress == true) {
            link.send(data)
        } else {
            plainUdp()?.send(DatagramPacket(data, data.size, address))
        }
    }

    internal fun offer(data: ByteArray) = offer(Packet(data, System.currentTimeMillis(), InetSocketAddress(VoiceChat.LOOPBACK, link.hostPort)))

    private fun offer(packet: Packet) {
        if (closed) return
        // Late voice is useless: a full queue drops its oldest packet.
        while (!queue.offer(packet)) queue.poll()
    }

    private fun plainUdp(): DatagramSocket? = synchronized(lock) {
        if (closed) return null
        udp ?: DatagramSocket().also { socket ->
            udp = socket
            Thread({ pump(socket) }, "Hopline-Voice-UDP").apply { isDaemon = true }.start()
        }
    }

    private fun pump(socket: DatagramSocket) {
        val buf = ByteArray(4096)
        while (!socket.isClosed) {
            try {
                val p = DatagramPacket(buf, buf.size)
                socket.receive(p)
                offer(Packet(p.data.copyOf(p.length), System.currentTimeMillis(), p.socketAddress))
            } catch (_: IOException) {
                // A port that nobody listens on answers with an error on Windows; only closing ends this.
            }
        }
    }

    fun close() {
        synchronized(lock) {
            if (closed) return
            closed = true
            udp?.close()
        }
        link.detach(this)
        while (!queue.offer(END)) queue.poll()
    }

    private companion object {
        const val QUEUE_SIZE = 512
        val END = Packet(ByteArray(0), 0L, InetSocketAddress(0))
    }
}
