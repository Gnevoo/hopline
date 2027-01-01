// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mods

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertEquals
import kotlin.test.assertNull

class HandDownloadsTest {
    @TempDir
    lateinit var folder: Path

    private fun put(name: String, content: String): Path = folder.resolve(name).also { Files.write(it, content.toByteArray()) }

    @Test
    fun `a file is recognised by its contents and not by its name`() {
        val a = shared("a", "1")
        val b = shared("b", "1")
        val hand = HandDownloads { listOf(folder) }
        assertEquals(emptyMap(), hand.find(listOf(a, b)))
        put("b-1.jar", "b 2") // the name and size of b, but another version
        put("a-1.zip", "a 1")
        assertEquals(emptyMap(), hand.find(listOf(a, b)))
        val file = put("a-1 (1).jar", "a 1")
        assertEquals(mapOf(a.sha512 to file), hand.find(listOf(a, b)))
        Files.delete(file)
        assertEquals(emptyMap(), hand.find(listOf(a, b)))
    }

    @Test
    fun `a folder that is not there has nothing`() {
        assertEquals(emptyMap(), HandDownloads { listOf(folder.resolve("gone")) }.find(listOf(shared("a", "1"))))
    }

    @Test
    fun `the page is always CurseForge's`() {
        val mod = shared("x", "1").copy(name = "A&b=/../@evil.com #1")
        assertEquals(
            "https://www.curseforge.com/minecraft/search?class=mc-mods&version=1.21.1&search=A%26b%3D%2F..%2F%40evil.com+%231",
            HandDownloads.searchPage(mod, "1.21.1"),
        )
    }

    @Test
    fun `the downloads folder of Linux is read from its settings`() {
        val dirs = folder.resolve("user-dirs.dirs")
        assertNull(HandDownloads.linuxFolder(dirs, folder))
        Files.write(dirs, listOf("# comment", "XDG_DOWNLOAD_DIR=\"\$HOME/Descargas\""))
        assertEquals(folder.resolve("Descargas"), HandDownloads.linuxFolder(dirs, folder))
        // Without a folder of its own the settings say the home folder: that one is not looked at.
        Files.write(dirs, listOf("XDG_DOWNLOAD_DIR=\"\$HOME/\""))
        assertNull(HandDownloads.linuxFolder(dirs, folder))
    }
}
