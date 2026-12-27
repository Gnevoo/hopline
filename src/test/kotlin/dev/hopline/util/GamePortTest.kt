// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.util

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.net.DatagramSocket

class GamePortTest {
    @Test
    fun `the port is below the ones that systems hand out`() {
        repeat(20) { assertTrue(GamePort.free() in 20_000 until 32_000) }
    }

    @Test
    fun `a port taken only over udp is not free`() {
        DatagramSocket(0).use { assertFalse(GamePort.isFree(it.localPort)) }
    }
}
