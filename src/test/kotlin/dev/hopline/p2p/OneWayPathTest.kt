// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.p2p

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

/**
 * Two PCs where direct packets only arrive in one direction (a firewall on one of them), with a relay that works
 * both ways: the session has to stay on the relay.
 */
@Timeout(60)
class OneWayPathTest {
    private val loopback = InetAddress.getLoopbackAddress()

    /** Forwards what it receives to [target] and never brings anything back. */
    private inner class OneWayLink(private val target: Int) : AutoCloseable {
        private val socket = DatagramSocket(0, loopback)
        val candidate = Candidate("local4", Endpoint("127.0.0.1", socket.localPort))

        init {
            Thread({
                val buf = ByteArray(2048)
                try {
                    while (true) {
                        val packet = DatagramPacket(buf, buf.size)
                        socket.receive(packet)
                        if (packet.port != target) socket.send(DatagramPacket(buf, packet.length, loopback, target))
                    }
                } catch (_: Exception) {
                }
            }, "Test-OneWay").apply { isDaemon = true }.start()
        }

        override fun close() = socket.close()
    }

    @Test
    fun `a guest that hears the host directly but cannot answer connects through the relay`() = play(hostHears = false)

    @Test
    fun `a host that hears the guest directly but cannot answer stays on the relay`() = play(hostHears = true)

    private fun play(hostHears: Boolean) {
        val hostId = ByteArray(32) { 1 }
        val guestId = ByteArray(32) { 2 }
        val host = P2pEngine()
        val guest = P2pEngine()
        val server = ServerSocket(0, 5, loopback)
        val bridge = ServerSocket(0, 5, loopback)
        val link = OneWayLink(if (hostHears) host.localPort else guest.localPort)
        try {
            // The relay takes longer than the direct path, as in real life.
            host.attachRelay({ _, bytes -> later { guest.onRelayDatagram(hostId, bytes) } })
            guest.attachRelay({ _, bytes -> later { host.onRelayDatagram(guestId, bytes) } })
            host.start()
            guest.start()

            val hostKeys = Crypto.generateX25519KeyPair()
            val token = ByteArray(Crypto.TOKEN_SIZE) { 7 }
            val hello = Handshake.clientHello(SESSION)
            val connected = CompletableFuture<Boolean>()
            guest.addClientSession(
                SESSION, "host", token, hostKeys.public, hello,
                peerCandidates = if (hostHears) listOf(link.candidate) else emptyList(),
                onConnected = { connected.complete(it) },
                relayPeer = hostId,
            )
            host.addHostSession(
                SESSION, "guest", token, hostKeys.private, Crypto.encodePublicKey(hello.ephemeralKeyPair.public),
                peerCandidates = if (hostHears) emptyList() else listOf(link.candidate),
                gamePort = CompletableFuture.completedFuture(server.localPort),
                relayPeer = guestId,
            )
            assertTrue(connected.get(15, TimeUnit.SECONDS), "the guest connects")
            // Long enough for several direct probes to arrive.
            Thread.sleep(1_000)

            val game = Socket(loopback, bridge.localPort)
            guest.openClientStream(SESSION, 1L, bridge.accept())
            game.soTimeout = 10_000
            game.getOutputStream().write("hello".toByteArray())
            val inServer = server.accept()
            inServer.soTimeout = 10_000
            assertArrayEquals("hello".toByteArray(), read(inServer, 5))
            inServer.getOutputStream().write("world".toByteArray())
            assertArrayEquals("world".toByteArray(), read(game, 5))

            assertEquals("relay", host.stats().single().pathKind)
            assertEquals("relay", guest.stats().single().pathKind)

            // The log says whose packets are lost, on both sides.
            val hears = if (hostHears) host else guest
            val deaf = if (hostHears) guest else host
            val deadline = System.nanoTime() + 20_000_000_000L
            while ((hears.directReport == null || deaf.directReport == null) && System.nanoTime() < deadline) Thread.sleep(50)
            assertTrue(hears.directReport.orEmpty().contains("ours do not reach them"), hears.directReport)
            assertTrue(deaf.directReport.orEmpty().contains("none of their packets reach this PC"), deaf.directReport)
            game.close()
            inServer.close()
        } finally {
            guest.close()
            host.close()
            link.close()
            server.close()
            bridge.close()
        }
    }

    private fun read(socket: Socket, count: Int): ByteArray {
        val out = ByteArray(count)
        var at = 0
        while (at < count) {
            val n = socket.getInputStream().read(out, at, count - at)
            if (n < 0) break
            at += n
        }
        return out.copyOf(at)
    }

    private val relay = java.util.concurrent.Executors.newSingleThreadScheduledExecutor { r ->
        Thread(r, "Test-Relay").apply { isDaemon = true }
    }

    private fun later(deliver: () -> Unit): Boolean {
        relay.schedule(deliver, 40, TimeUnit.MILLISECONDS)
        return true
    }

    private companion object {
        const val SESSION = 4242
    }
}
