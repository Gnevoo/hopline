// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.p2p

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

@Timeout(value = 30, unit = TimeUnit.SECONDS)
class HostVoicePortTest {
    private val tunnelGuest = InetSocketAddress(InetAddress.getByName("127.0.0.1"), 50_000)
    private val port = HostVoicePort()

    @Test
    fun `an offer waits for the voice server to move`() {
        port.managed = true
        port.opened(24_454, 24_454, this) // its port before the world is shared
        val mover = thread {
            Thread.sleep(300)
            port.opened(25_000, 21_000, this)
        }
        assertEquals(21_000, port.offer(25_000, 10_000))
        mover.join()
        assertEquals("127.0.0.1:21000", port.voiceHostFor(tunnelGuest))
    }

    @Test
    fun `a voice server that comes too late is still found through the bridge`() {
        port.managed = true
        assertEquals(25_000, port.offer(25_000, 50))
        port.opened(25_000, 21_000, this)
        assertEquals(25_000, port.offer(25_000, 50), "every route offers the same port")
        assertEquals(21_000, port.actual(25_000))
        assertEquals("127.0.0.1:25000", port.voiceHostFor(tunnelGuest))
    }

    @Test
    fun `a restarted voice server keeps its guests even on another port`() {
        port.opened(25_000, 21_000, "old")
        assertEquals(21_000, port.offer(25_000))
        port.closed("old")
        port.opened(25_000, 22_000, "new")
        assertEquals(22_000, port.actual(21_000))
        assertEquals("127.0.0.1:21000", port.voiceHostFor(tunnelGuest))
        assertEquals("127.0.0.1:22000", port.voiceHostFor(null))
    }

    @Test
    fun `without Hopline in the voice mod there is nothing to wait for`() {
        val start = System.nanoTime()
        assertEquals(25_000, port.offer(25_000, 10_000))
        assertTrue(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start) < 5_000)
        assertNull(port.voiceHostFor(tunnelGuest))
    }

    @Test
    fun `the next world gets an offer of its own`() {
        port.opened(25_000, 21_000, this)
        port.offer(25_000)
        port.closed(this)
        port.forgetOffer()
        port.opened(25_000, 25_000, this)
        assertEquals(25_000, port.offer(25_000))
        assertNull(port.voiceHostFor(tunnelGuest))
    }
}
