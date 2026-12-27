// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.p2p

import dev.hopline.api.transport.Text
import dev.hopline.transport.Transport
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.nio.file.Path
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

/** Guests whose invite is older than the host's voice mods or their ports. */
@Timeout(value = 60, unit = TimeUnit.SECONDS)
class GuestVoicesTest {
    private val loopback = InetAddress.getByName("127.0.0.1")
    private val open = ArrayList<AutoCloseable>()

    @AfterEach
    fun reset() {
        open.asReversed().forEach { it.close() }
        GuestVoiceLink.current?.close()
        GuestVoiceLink.available = false
        VoiceMods.testInstalled = null
        VoiceMods.testHostPorts = null
        VoiceMods.testGuestPorts = null
        VoiceStatus.guestBridges = emptyList()
        VoiceStatus.guestFailed = emptyList()
        VoiceStatus.connectedAsGuest = false
        VoiceStatus.guestNoticePending = false
        VoiceStatus.hosting = emptyList()
    }

    /** A voice server that answers every packet with its bytes reversed. */
    private fun voiceServer(): DatagramSocket {
        val server = DatagramSocket(InetSocketAddress(loopback, 0)).also { open.add(it) }
        Thread {
            val buf = ByteArray(2048)
            while (!server.isClosed) {
                try {
                    val p = DatagramPacket(buf, buf.size)
                    server.receive(p)
                    val reply = p.data.copyOf(p.length).reversedArray()
                    server.send(DatagramPacket(reply, reply.size, p.socketAddress))
                } catch (_: Exception) {
                    break
                }
            }
        }.apply { isDaemon = true; start() }
        return server
    }

    private fun host(dir: Path, voices: Map<VoiceMod, Int>): Pair<P2pHost, Transport> {
        VoiceMods.testInstalled = voices.keys
        VoiceMods.testHostPorts = voices
        val host = P2pHost(
            store = FolderSignalStore(dir.resolve("cloud")),
            roomId = "world-old-invite",
            lanPort = ServerSocket(0).use { it.localPort },
            keyFile = dir.resolve("p2p-key"),
            stunServers = emptyList(),
            includeLoopback = true,
            candidateTransform = { cands -> cands.filter { it.endpoint.host == "127.0.0.1" } },
        )
        return host to host.start()!!
    }

    /** The invite of an earlier session of the same world, whose host had [voices]. */
    private fun savedInvite(dir: Path, voices: Map<VoiceMod, Int>): Transport {
        val (host, offer) = host(dir, voices)
        host.stop()
        return offer
    }

    private fun join(dir: Path, offer: Transport) {
        val client = P2pClient(
            store = FolderSignalStore(dir.resolve("cloud")),
            roomId = "world-old-invite",
            offer = offer,
            stunServers = emptyList(),
            peerName = "Alex",
            includeLoopback = true,
            candidateTransform = { cands -> cands.filter { it.endpoint.host == "127.0.0.1" } },
        )
        open.add(client)
        assertNotNull(client.connect(timeoutMs = 12_000L))
    }

    private fun waitFor(what: String, condition: () -> Boolean) {
        val end = System.nanoTime() + TimeUnit.SECONDS.toNanos(10)
        while (!condition()) {
            assertTrue(System.nanoTime() < end, "Timed out waiting for: $what")
            Thread.sleep(20)
        }
    }

    private fun assertEcho(socket: GuestVoiceSocket, port: Int) {
        val sent = ByteArray(600) { it.toByte() }
        val answer = CompletableFuture.supplyAsync { socket.read().data }
        for (attempt in 0 until 20) {
            socket.send(sent, InetSocketAddress(loopback, port))
            if (runCatching { answer.get(500, TimeUnit.MILLISECONDS) }.isSuccess) break
        }
        assertArrayEquals(sent.reversedArray(), answer.get(1, TimeUnit.SECONDS))
    }

    @Test
    fun `an invite from before the host had voice chat still gets voice`(@TempDir dir: Path) {
        val old = savedInvite(dir, emptyMap())
        assertNull(P2pSignal.decodeOffer(old)!!.vc)
        val server = voiceServer()
        val (host, _) = host(dir, mapOf(VoiceMod.SVC to server.localPort))
        open.add(AutoCloseable { host.stop() })
        VoiceStatus.hosting = emptyList() // host and guest share this process
        GuestVoiceLink.available = true

        join(dir, old)
        waitFor("the host's answer") { VoiceStatus.guestNoticePending }
        assertEquals(listOf(Text("hopline.status.voice.ok", "Simple Voice Chat")), VoiceStatus.takeGuestNotice())
        val socket = GuestVoiceLink.newSocket()!!
        socket.open()
        assertEcho(socket, server.localPort)
        socket.close()
    }

    @Test
    fun `voice follows ports that changed since the invite`(@TempDir dir: Path) {
        val old = savedInvite(dir, mapOf(VoiceMod.SVC to 24_454, VoiceMod.PLASMO to 24_455))
        val svc = voiceServer()
        val plasmo = voiceServer()
        val plasmoGuest = DatagramSocket(0).use { it.localPort }
        val (host, _) = host(dir, mapOf(VoiceMod.SVC to svc.localPort, VoiceMod.PLASMO to plasmo.localPort))
        open.add(AutoCloseable { host.stop() })
        GuestVoiceLink.available = true
        VoiceMods.testGuestPorts = mapOf(VoiceMod.PLASMO to plasmoGuest)

        join(dir, old)
        waitFor("the new ports") {
            VoiceStatus.guestBridges.map { it.port } == listOf(svc.localPort, plasmo.localPort)
        }
        val socket = GuestVoiceLink.newSocket()!!
        socket.open()
        assertEcho(socket, svc.localPort)
        socket.close()
        DatagramSocket(InetSocketAddress(loopback, 0)).use { client ->
            client.soTimeout = 1_000
            val got = (0 until 10).firstNotNullOfOrNull {
                client.send(DatagramPacket(byteArrayOf(1, 2, 3), 3, loopback, plasmoGuest))
                val p = DatagramPacket(ByteArray(16), 16)
                runCatching { client.receive(p); p.data.copyOf(p.length) }.getOrNull()
            }
            assertArrayEquals(byteArrayOf(3, 2, 1), got)
        }
    }

    @Test
    fun `a voice mod the host removed is reported as missing`(@TempDir dir: Path) {
        val old = savedInvite(dir, mapOf(VoiceMod.SVC to 24_454))
        val (host, _) = host(dir, emptyMap())
        open.add(AutoCloseable { host.stop() })
        VoiceMods.testInstalled = setOf(VoiceMod.SVC) // the guest still has it
        GuestVoiceLink.available = true

        join(dir, old)
        waitFor("the host's answer") { VoiceStatus.guestBridges.isEmpty() }
        assertNull(GuestVoiceLink.newSocket())
        assertEquals(listOf(Text("hopline.status.voice.host_none", "Simple Voice Chat")), VoiceStatus.texts())
    }

    @Test
    fun `an older host that never answers leaves the invite's voice as it is`() {
        VoiceMods.testInstalled = setOf(VoiceMod.SVC, VoiceMod.PLASMO)
        GuestVoiceLink.available = true
        val engine = P2pEngine()
        open.add(AutoCloseable { engine.close() })
        val voices = GuestVoices(engine, 1, listOf(VoiceSpec("svc", 24_454, 0)), askMillis = 500)
        open.add(voices)
        voices.start()
        val link = GuestVoiceLink.current
        assertEquals(24_454, link?.hostPort)
        assertFalse(VoiceStatus.guestNoticePending, "Plasmo Voice is only missing once the host had time to answer")
        waitFor("the guest to give up") { VoiceStatus.guestNoticePending }
        assertSame(link, GuestVoiceLink.current)
        assertEquals(listOf(VoiceEndpointInternal(VoiceMod.SVC, 24_454)), VoiceStatus.guestBridges)
        voices.close()
        assertNull(GuestVoiceLink.current)
    }

    @Test
    fun `a socket that is already open moves to the new port`() {
        val sent = ArrayList<ByteArray>()
        val link = GuestVoiceLink(25_000, { sent.add(it) })
        val socket = GuestVoiceLink.newSocket()!!
        socket.open()
        link.hostPort = 25_001
        socket.send(byteArrayOf(1), InetSocketAddress(loopback, 25_001))
        assertArrayEquals(byteArrayOf(1), sent.single())
        link.fromHost(byteArrayOf(2))
        assertEquals(InetSocketAddress(loopback, 25_001), socket.read().from)
        socket.close()
    }

    @Test
    fun `answers survive the trip and bad ones are ignored`() {
        val voices = listOf(VoiceSpec("svc", 24_454, 0), VoiceSpec("plasmo", 24_455, 1))
        assertEquals(voices, VoiceQuery.decodeAnswer(VoiceQuery.encodeAnswer(voices)))
        assertEquals(emptyList<VoiceSpec>(), VoiceQuery.decodeAnswer(VoiceQuery.encodeAnswer(emptyList())))
        assertEquals(
            listOf(VoiceSpec("svc", 1, 0)),
            VoiceQuery.decodeAnswer("""{"vc":[{"mod":"svc","port":0,"ch":0},null,{"port":5},{"mod":"svc","port":1,"ch":0}]}""".toByteArray()),
        )
        for (bad in listOf("voice?", "{}", "[]", "null", "{\"vc\":3}", "")) {
            assertNull(VoiceQuery.decodeAnswer(bad.toByteArray()), bad)
        }
    }

    @Test
    fun `older hosts do not take the question for a stream`() {
        // Every version ignores an unknown even conversation number from a guest; an odd one opens a stream.
        assertEquals(0L, (0xFFFFFFFFL - VoiceQuery.CHANNEL) and 1L)
    }
}
