// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.voicechat

import dev.hopline.api.transport.HoplineVoice
import dev.hopline.api.transport.VoiceEndpoint
import dev.hopline.p2p.HostVoicePort
import dev.hopline.p2p.VoiceMod
import dev.hopline.p2p.VoiceMods
import dev.hopline.util.writeUtf8
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import su.plo.voice.api.server.event.socket.UdpServerCreateEvent
import su.plo.voice.api.server.socket.UdpServer
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.nio.file.Files
import java.nio.file.Path
import java.util.Optional
import java.util.concurrent.TimeUnit

@Timeout(value = 30, unit = TimeUnit.SECONDS)
class PlasmoVoiceAddonTest {
    @TempDir
    lateinit var config: Path

    /** Like Plasmo Voice's own server: a taken port is an error. */
    private class Server : UdpServer {
        private var socket: DatagramSocket? = null
        override fun start(ip: String, port: Int) {
            socket = DatagramSocket(port, InetAddress.getByName(ip))
        }
        override fun stop() {
            socket?.close()
        }
        override fun getRemoteAddress(): Optional<InetSocketAddress> =
            Optional.ofNullable(socket?.localSocketAddress as InetSocketAddress?)
    }

    private fun created(): UdpServer = UdpServerCreateEvent(Server()).also { PlasmoVoiceAddon().onUdpServerCreate(it) }.server

    @BeforeEach
    fun setUp() {
        VoiceMods.testInstalled = setOf(VoiceMod.PLASMO)
        VoiceMods.testConfigDir = config
    }

    @AfterEach
    fun tearDown() {
        VoiceMods.testInstalled = null
        VoiceMods.testConfigDir = null
        HostVoicePort.forgetOffers()
    }

    @Test
    fun `a taken port moves the voice server and the guests are offered the real one`() {
        DatagramSocket(0).use { sable ->
            val server = created()
            server.start("0.0.0.0", sable.localPort)
            val actual = server.remoteAddress.get().port
            assertNotEquals(sable.localPort, actual)
            assertEquals(listOf(VoiceEndpoint("plasmo", actual)), HoplineVoice.hostEndpoints(sable.localPort))
            server.stop()

            val again = created()
            again.start("0.0.0.0", sable.localPort)
            assertEquals(actual, again.remoteAddress.get().port, "a reload keeps the guests' port")
            again.stop()
        }
    }

    @Test
    fun `a free port is used as asked`() {
        val port = DatagramSocket(0).use { it.localPort }
        val server = created()
        server.start("0.0.0.0", port)
        assertEquals(port, server.remoteAddress.get().port)
        assertEquals(listOf(VoiceEndpoint("plasmo", port)), HoplineVoice.hostEndpoints(port))
        server.stop()
    }

    @Test
    fun `a port from the config is never changed`() {
        DatagramSocket(0).use { taken ->
            Files.createDirectories(config.resolve("plasmovoice"))
            writeUtf8(config.resolve("plasmovoice/config.toml"), "[host]\nip = \"0.0.0.0\"\nport = ${taken.localPort}\n")
            val server = created()
            assertEquals(true, runCatching { server.start("0.0.0.0", taken.localPort) }.isFailure)
            assertEquals(listOf(VoiceEndpoint("plasmo", taken.localPort)), HoplineVoice.hostEndpoints(25565))
        }
    }
}
