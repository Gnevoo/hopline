// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mods

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.test.assertEquals

class ModDiffTest {
    @TempDir
    lateinit var folder: Path

    private fun ids(changes: List<ModChange>) = changes.map { it.mod.id to it.replaces.map { jar -> jar.version } }

    @Test
    fun `missing mods are added and other versions replaced`() {
        val mine = listOf(installed(folder, "create", "5"), installed(folder, "same", "1"), installed(folder, "extra", "1"))
        val list = listOfMods(shared("create", "6"), shared("same", "1"), shared("new", "1"))
        assertEquals(listOf("create" to listOf("5"), "new" to emptyList()), ids(ModDiff.changes(list, mine, emptySet())))
    }

    @Test
    fun `only missing mods with content keep a player out`() {
        val list = InstalledMods.markNeeded(listOfMods(shared("create", "6"), shared("other", "2"), shared("nested", "1"), shared("zoom", "1")), setOf("create", "other", "nested"))
        val wanted = ModDiff.changes(list, listOf(installed(folder, "other", "1")), emptySet())
        assertEquals(listOf("create"), ModDiff.neededToJoin(wanted) { setOf("minecraft", "other", "nested") }.map { it.id })
    }

    @Test
    fun `a library is only changed when it is older or missing`() {
        val mine = listOf(installed(folder, "newer", "2.0.0"), installed(folder, "older", "1.0.0"))
        val list = listOfMods(
            shared("newer", "1.5.0", library = true), shared("older", "1.5.0", library = true), shared("nested", "1", library = true),
        )
        assertEquals(listOf("older" to listOf("1.0.0")), ids(ModDiff.changes(list, mine, setOf("newer", "older", "nested"))))
    }

    @Test
    fun `Hopline and PermaLAN are never offered`() {
        val mine = listOf(installed(folder, "hopline", "1.2.3"))
        assertEquals(emptyList(), ids(ModDiff.changes(listOfMods(shared("hopline", "9"), shared("permalan", "9")), mine, emptySet())))
    }

    @Test
    fun `nor through a jar that says it has them too`() {
        val mine = listOf(installed(folder, "hopline", "1.2.3"))
        val sneaky = shared("other", "9").copy(ids = listOf("other", "hopline"))
        assertEquals(emptyList(), ids(ModDiff.changes(listOfMods(sneaky), mine, emptySet())))
    }
}
