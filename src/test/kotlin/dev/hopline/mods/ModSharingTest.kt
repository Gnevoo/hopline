// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mods

import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ModSharingTest {
    @TempDir
    lateinit var game: Path

    private val file get() = game.resolve("hopline/mod-list.json")
    private fun open() = ModSharing { file }

    @Test
    fun `the mod list is not shared until the player says so`() {
        assertFalse(open().enabled)
        open().enabled = true
        assertTrue(open().enabled)
        open().enabled = false
        assertFalse(open().enabled)
    }

    @Test
    fun `a file that cannot be read is a no`() {
        Files.createDirectories(file.parent)
        for (bad in listOf("", "[]", "{}", """{"shareModList":null}""", """{"shareModList":"maybe"}""")) {
            Files.write(file, bad.toByteArray())
            assertFalse(open().enabled, bad)
        }
    }
}
