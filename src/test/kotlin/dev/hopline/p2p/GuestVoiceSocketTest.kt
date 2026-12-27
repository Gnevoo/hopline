// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.p2p

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.nio.file.Path
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

@Timeout(value = 60, unit = TimeUnit.SECONDS)
class GuestVoiceSocketTest {
    private val loopback = InetAddress.getByName("127.0.0.1")

    @AfterEach
    fun reset() {
        GuestVoiceLink.current?.close()
        GuestVoiceLink.available = false
        VoiceMods.testInstalled = null
        VoiceMods.testHostPorts = null
    }

    @Test
    fun `packets for the host's voice server go through the session`() {
        val sent = ArrayList<ByteArray>()
        val link = GuestVoiceLink(25_000, { sent.add(it) })
        val socket = GuestVoiceLink.newSocket()!!
        assertTrue(socket.isClosed, "not open yet")
        socket.open()
        assertFalse(socket.isClosed)
        socket.send(byteArrayOf(1, 2), InetSocketAddress(loopback, 25_000))
        assertArrayEquals(byteArrayOf(1, 2), sent.single())
        link.fromHost(byteArrayOf(3))
        val got = socket.read()
        assertArrayEquals(byteArrayOf(3), got.data)
        assertEquals(InetSocketAddress(loopback, 25_000), got.from)
        socket.close()
    }

    @Test
    fun `any other address goes out as plain udp and its answer is read`() {
        DatagramSocket(InetSocketAddress(loopback, 0)).use { server ->
            val sent = ArrayList<ByteArray>()
            GuestVoiceLink(server.localPort + 1, { sent.add(it) })
            val socket = GuestVoiceLink.newSocket()!!
            socket.open()
            socket.send(byteArrayOf(7), InetSocketAddress(loopback, server.localPort))
            val p = DatagramPacket(ByteArray(16), 16)
            server.receive(p)
            server.send(DatagramPacket(byteArrayOf(8, 9), 2, p.socketAddress))
            assertArrayEquals(byteArrayOf(8, 9), socket.read().data)
            assertTrue(sent.isEmpty())
            socket.close()
        }
    }

    @Test
    fun `closing wakes the reader`() {
        GuestVoiceLink(25_000, {})
        val socket = GuestVoiceLink.newSocket()!!
        socket.open()
        val reader = CompletableFuture.supplyAsync { runCatching { socket.read() } }
        Thread.sleep(100)
        socket.close()
        assertTrue(reader.get(5, TimeUnit.SECONDS).exceptionOrNull() is IOException)
        assertTrue(socket.isClosed)
        assertThrows(IOException::class.java) { socket.read() }
    }

    @Test
    fun `a full queue keeps the newest packets`() {
        val link = GuestVoiceLink(25_000, {})
        val socket = GuestVoiceLink.newSocket()!!
        socket.open()
        repeat(600) { link.fromHost(byteArrayOf((it shr 8).toByte(), it.toByte())) }
        val first = socket.read().data
        assertEquals(600 - 512, (first[0].toInt() shl 8) or (first[1].toInt() and 0xFF))
        socket.close()
    }

    @Test
    fun `there is no socket of ours outside a session, and an old session does not end the new one`() {
        assertNull(GuestVoiceLink.newSocket())
        val old = GuestVoiceLink(25_000, {})
        val new = GuestVoiceLink(25_001, {})
        old.close()
        assertEquals(new, GuestVoiceLink.current)
        new.close()
        assertNull(GuestVoiceLink.newSocket())
    }

    @Test
    fun `voice works while another program holds the host's port number on this computer`(@TempDir tempDir: Path) {
        // The voice server holds that very port here, as another program would on a guest's computer.
        val voiceServer = DatagramSocket(InetSocketAddress(loopback, 0))
        Thread {
            val buf = ByteArray(2048)
            while (!voiceServer.isClosed) {
                try {
                    val p = DatagramPacket(buf, buf.size)
                    voiceServer.receive(p)
                    val reply = p.data.copyOf(p.length).reversedArray()
                    voiceServer.send(DatagramPacket(reply, reply.size, p.socketAddress))
                } catch (_: Exception) {
                    break
                }
            }
        }.apply { isDaemon = true; start() }
        VoiceMods.testInstalled = setOf(VoiceMod.SVC)
        VoiceMods.testHostPorts = mapOf(VoiceMod.SVC to voiceServer.localPort)
        GuestVoiceLink.available = true

        val backend = FolderSignalStore(tempDir.resolve("cloud"))
        val host = P2pHost(
            store = backend,
            roomId = "world-voice3",
            lanPort = ServerSocket(0).use { it.localPort },
            keyFile = tempDir.resolve("p2p-key"),
            stunServers = emptyList(),
            includeLoopback = true,
            candidateTransform = { cands -> cands.filter { it.endpoint.host == "127.0.0.1" } },
        )
        val offer = host.start()
        assertNotNull(offer)
        val client = P2pClient(
            store = backend,
            roomId = "world-voice3",
            offer = offer!!,
            stunServers = emptyList(),
            peerName = "Alex",
            includeLoopback = true,
            candidateTransform = { cands -> cands.filter { it.endpoint.host == "127.0.0.1" } },
        )
        try {
            assertNotNull(client.connect(timeoutMs = 12_000L))
            assertTrue(VoiceStatus.guestFailed.isEmpty())
            val socket = GuestVoiceLink.newSocket()!!
            socket.open()
            val sent = ByteArray(600) { it.toByte() }
            val answer = CompletableFuture.supplyAsync { socket.read().data }
            for (attempt in 0 until 20) {
                socket.send(sent, InetSocketAddress(loopback, voiceServer.localPort))
                if (runCatching { answer.get(500, TimeUnit.MILLISECONDS) }.isSuccess) break
            }
            assertArrayEquals(sent.reversedArray(), answer.get(1, TimeUnit.SECONDS))
            socket.close()
        } finally {
            client.close()
            host.stop()
            voiceServer.close()
        }
        assertNull(GuestVoiceLink.newSocket(), "the link ends with the session")
    }
}
