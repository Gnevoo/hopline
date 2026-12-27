// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.p2p

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.TimeUnit

@Timeout(value = 30, unit = TimeUnit.SECONDS)
class HostVoiceSocketTest {
    @AfterEach
    fun tearDown() = HostVoicePort.forgetOffers()

    private val port = VoiceMod.SVC.hostPort
    private val loopback = InetAddress.getByName("127.0.0.1")
    private val lanGuest = InetSocketAddress(InetAddress.getByAddress(byteArrayOf(10, 0, 0, 2)), 50_000)

    @Test
    fun `a free port is used as asked and nobody is told anything`() {
        val free = DatagramSocket(0).use { it.localPort }
        val socket = HostVoiceSocket()
        socket.open(free, "")
        assertEquals(free, socket.localPort)
        assertEquals(free, port.actual(free))
        assertEquals(free, port.offer(free))
        assertNull(port.voiceHostFor(lanGuest))
        assertNull(port.voiceHostFor(null))
        socket.close()
        assertTrue(socket.isClosed)
    }

    @Test
    fun `a port held by another mod moves the voice server and everybody finds it`() {
        DatagramSocket(0).use { sable ->
            val socket = HostVoiceSocket()
            socket.open(sable.localPort, "")
            val actual = socket.localPort
            assertNotEquals(sable.localPort, actual)
            assertEquals(actual, port.actual(sable.localPort))
            assertEquals(1, port.actual(1), "other worlds are not affected")
            assertEquals("127.0.0.1:$actual", port.voiceHostFor(null), "the host's own game")
            assertEquals("$actual", port.voiceHostFor(lanGuest))
            assertEquals(actual, port.offer(sable.localPort), "add-on routes send straight to this port")
            assertEquals("127.0.0.1:$actual", port.voiceHostFor(InetSocketAddress(loopback, 50_000)), "tunnel guests: the offered one")

            DatagramSocket(InetSocketAddress(loopback, 0)).use { guest ->
                guest.send(java.net.DatagramPacket(byteArrayOf(5, 6), 2, loopback, actual))
                val got = socket.read()
                assertArrayEquals(byteArrayOf(5, 6), got.data)
                socket.send(byteArrayOf(7), got.from)
                val p = java.net.DatagramPacket(ByteArray(8), 8)
                guest.receive(p)
                assertEquals(1, p.length)
            }
            socket.close()
            assertEquals(sable.localPort, port.actual(sable.localPort))
        }
    }

    @Test
    fun `a voice server that restarts comes back on the port its guests know`() {
        DatagramSocket(0).use { sable ->
            val first = HostVoiceSocket().apply { open(sable.localPort, "") }
            val offered = port.offer(sable.localPort)
            first.close()
            val second = HostVoiceSocket().apply { open(sable.localPort, "") }
            assertEquals(offered, second.localPort)
            second.close()
        }
    }

    @Test
    fun `closing the socket from before does not forget the new one`() {
        DatagramSocket(0).use { sable ->
            val old = HostVoiceSocket().apply { open(0, "") }
            val new = HostVoiceSocket().apply { open(sable.localPort, "") }
            old.close()
            assertEquals(new.localPort, port.actual(sable.localPort))
            new.close()
        }
    }

    @Test
    fun `it is left alone on a dedicated server`() {
        HostVoiceSocket.enabled = false
        assertNull(HostVoiceSocket.create())
    }
}
