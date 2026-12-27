// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.client.ui

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

class PageMathTest {
    @Test
    fun `counts pages, with one for an empty list`() {
        assertEquals(listOf(1, 1, 1, 2, 2, 3), listOf(0, 1, 7, 8, 14, 15).map { PageMath.count(it, 7) })
    }
}
