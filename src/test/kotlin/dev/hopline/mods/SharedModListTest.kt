// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mods

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SharedModListTest {
    @Test
    fun `a list survives the trip`() {
        val list = listOfMods(shared("create", "6.0"), shared("moonlight", "2.1", library = true))
        assertEquals(list, SharedModList.fromJson(list.toJson()))
    }

    @Test
    fun `the host says which mods nobody can join without`() {
        fun needed(list: SharedModList) = SharedModList.fromJson(list.toJson())!!.mods.filter { it.needed }.map { it.id }
        val blocks = setOf("minecraft", "create")
        assertEquals(listOf("create"), needed(InstalledMods.markNeeded(listOfMods(shared("create", "6"), shared("zoom", "1")), blocks)))
        // A host that does not say so, and mods that let in players without them.
        assertEquals(emptyList(), needed(listOfMods(shared("create", "6"))))
        assertEquals(emptyList(), needed(InstalledMods.markNeeded(listOfMods(shared("create", "6"), shared("polymer-core", "1")), blocks)))
    }

    @Test
    fun `names that could leave the mods folder are refused`() {
        for (bad in listOf("../evil.jar", "a/b.jar", "a\\b.jar", "C:x.jar", "evil.exe", ".hidden.jar", "con.jar", "x\n.jar", ".jar", "")) {
            assertFalse(ModFileNames.isSafe(bad), bad)
            assertNull(SharedModList.fromJson(listOfMods(shared("a", "1", file = bad)).toJson()), bad)
        }
        assertTrue(ModFileNames.isSafe("Create 1.20.1 [6.0+mc].jar"))
    }

    @Test
    fun `incomplete or wrong fields make the whole list unreadable`() {
        val good = String(listOfMods(shared("a", "1")).toJson())
        assertNotNull(SharedModList.fromJson(good.toByteArray()))
        val hash = shared("a", "1").sha512
        for (bad in listOf("", "null", "[]", "{}", good.replace(hash, "00"), good.replace("\"ids\":[\"a\"]", "\"ids\":[]"),
            good.replace("\"ids\":[\"a\"]", "\"ids\":[null]"), good.replace("\"size\":3", "\"size\":-1"), good.replace("\"sha1\"", "\"other\""))) {
            assertNull(SharedModList.fromJson(bad.toByteArray()), bad)
        }
    }

    @Test
    fun `text for the screen carries no formatting`() {
        val list = listOfMods(shared("a", "1").copy(name = "\u00a7aSafe\u202e\nname"))
        assertEquals("aSafename", SharedModList.fromJson(list.toJson())!!.mods.single().name)
    }

    @Test
    fun `a taken name gets a number`() {
        assertEquals("a-3.jar", ModFileNames.free("a.jar") { it in setOf("a.jar", "a-2.jar") })
    }
}
