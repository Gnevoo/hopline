// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mc

import dev.hopline.client.ConnectLogMask
import org.junit.jupiter.api.Test
import java.awt.image.BufferedImage
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OldSkinTest {
    /** Every pixel says where it was: red is x, green is y. */
    private fun skin() = BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB).apply {
        for (y in 0 until 64) for (x in 0 until 64) {
            val alpha = if (y in 32 until 48 && x != 41) 0 else 255
            setRGB(x, y, alpha shl 24 or (x shl 16) or (y shl 8))
        }
    }

    private fun BufferedImage.from(x: Int, y: Int): Pair<Int, Int> = getRGB(x, y).let { (it shr 16 and 0xFF) to (it shr 8 and 0xFF) }

    @Test
    fun `a skin becomes 64x32 with its second layer painted on`() {
        val old = oldSkin(skin(), slim = false)
        assertEquals(64 to 32, old.width to old.height)
        assertEquals(40 to 8, old.from(40, 8)) // the head's own second layer stays
        assertEquals(20 to 20, old.from(20, 20))
        assertEquals(41 to 36, old.from(41, 20)) // painted from below
    }

    @Test
    fun `a narrow arm is widened by a pixel on each wide side`() {
        val old = oldSkin(skin(), slim = true)
        assertEquals(listOf(40, 41, 42, 43, 44, 45, 46, 46, 47, 48, 49, 50, 51, 52, 53, 53), (40 until 56).map { old.from(it, 25).first })
        assertEquals(listOf(44, 45, 46, 46, 47, 48, 49, 49), (44 until 52).map { old.from(it, 17).first })
    }

    @Test
    fun `the line with a friend's address is dropped once`() {
        ConnectLogMask.arm("203.0.113.7", 25565)
        assertFalse(ConnectLogMask.isJoinLine("Something else"))
        assertTrue(ConnectLogMask.isJoinLine("Connecting to 203.0.113.7, 25565"))
        assertFalse(ConnectLogMask.isJoinLine("Connecting to play.example.org, 25565"))
    }
}
