// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.auth

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HeldPacketsTest {
    private val ran = ArrayList<Int>()

    @Test
    fun `held packets wait and then arrive in order`() {
        val held = HeldPackets()
        repeat(3) { n -> assertTrue(held.hold(10) { ran.add(n) }) }
        assertEquals(emptyList<Int>(), ran)
        held.deliver()
        assertEquals(listOf(0, 1, 2), ran)
        assertFalse(held.hold(10) { ran.add(3) }, "later packets go the usual way")
        held.deliver()
        assertEquals(listOf(0, 1, 2), ran)
    }

    @Test
    fun `a guest cannot fill the host's memory`() {
        val held = HeldPackets(maxCount = 2, maxBytes = 100)
        assertTrue(held.hold(101) { ran.add(0) })
        assertTrue(held.hold(60) { ran.add(1) })
        assertTrue(held.hold(60) { ran.add(2) })
        assertTrue(held.hold(40) { ran.add(3) })
        assertTrue(held.hold(0) { ran.add(4) })
        held.deliver()
        assertEquals(listOf(1, 3), ran)
    }

    @Test
    fun `nothing arrives after a wrong password`() {
        val held = HeldPackets()
        held.hold(1) { ran.add(0) }
        held.close()
        held.deliver()
        assertEquals(emptyList<Int>(), ran)
    }
}
