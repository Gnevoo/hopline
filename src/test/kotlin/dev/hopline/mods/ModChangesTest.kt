// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mods

import dev.hopline.mods.apply.ModChangeHelper
import org.junit.jupiter.api.Assumptions
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.concurrent.TimeUnit
import java.util.jar.JarFile
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ModChangesTest {
    @TempDir
    lateinit var game: Path

    private val mods get() = game.resolve("mods")
    private val root get() = game.resolve("hopline/mods")
    private var clock = 1000L
    private fun open(locked: Boolean = false) = ModChanges(root, { mods }, locked) { clock++ }

    private fun ready(changes: ModChanges, mod: SharedMod, vararg replaces: InstalledJar): Pair<ModChange, Path> {
        val file = changes.stagedFile(mod.sha512)
        Files.createDirectories(file.parent)
        Files.write(file, "${mod.id} ${mod.version}".toByteArray())
        return ModChange(mod, replaces.toList()) to file
    }

    /** The game closes and starts again. */
    private fun restart(locked: Boolean = false): Pair<ModChanges, ModChanges.Outcome?> {
        ModChangeHelper.run(root)
        val next = open(locked)
        return next to next.settle()?.first
    }

    @Test
    fun `mods change when the game closes and an undo puts everything back`() {
        val old = installed(mods, "create", "5")
        installed(mods, "extra", "1")
        var changes = open()
        changes.queue("World", listOf(ready(changes, shared("create", "6"), old), ready(changes, shared("new", "1"))))
        assertEquals(setOf("create-5.jar", "extra-1.jar"), names(mods))

        var step = restart()
        assertEquals(ModChanges.Outcome.DONE, step.second)
        assertEquals(setOf("create-6.jar", "new-1.jar", "extra-1.jar"), names(mods))

        changes = step.first
        assertTrue(changes.queueUndo())
        assertEquals(3, names(mods).size)
        step = restart()
        assertEquals(ModChanges.Outcome.UNDONE, step.second)
        assertEquals(setOf("create-5.jar", "extra-1.jar"), names(mods))
        assertEquals("create 5", String(Files.readAllBytes(old.file)))
        assertNull(step.first.undoable())
        assertEquals(emptySet(), names(root.resolve("replaced")))
    }

    @Test
    fun `a new version with the same file name takes the place of the old one`() {
        val old = installed(mods, "a", "1")
        val changes = open()
        changes.queue("World", listOf(ready(changes, shared("a", "2", file = "a-1.jar"), old)))
        val (next, outcome) = restart()
        assertEquals(ModChanges.Outcome.DONE, outcome)
        assertEquals("a 2", String(Files.readAllBytes(old.file)))
        next.queueUndo()
        restart()
        assertEquals("a 1", String(Files.readAllBytes(old.file)))
    }

    @Test
    fun `a file already there under that name is not touched`() {
        val other = installed(mods, "a", "1")
        val changes = open()
        changes.queue("World", listOf(ready(changes, shared("b", "1", file = "A-1.jar").copy(file = "a-1.jar"))))
        restart()
        assertEquals("a 1", String(Files.readAllBytes(other.file)))
        assertEquals(setOf("a-1.jar", "a-1-2.jar"), names(mods))
    }

    @Test
    fun `when one file cannot be moved the others go back`() {
        val old = installed(mods, "a", "1")
        val changes = open()
        val change = ready(changes, shared("a", "2"), old)
        val gone = ready(changes, shared("b", "1"))
        changes.queue("World", listOf(change, gone))
        Files.delete(gone.second)
        val (next, outcome) = restart()
        assertEquals(ModChanges.Outcome.FAILED, outcome)
        assertEquals(setOf("a-1.jar"), names(mods))
        assertNull(next.pending())
        assertNull(next.undoable())
    }

    @Test
    fun `a run that was cut short is finished by the next one`() {
        val old = installed(mods, "a", "1")
        val changes = open()
        changes.queue("World", listOf(ready(changes, shared("a", "2"), old)))
        val (from, to) = ModChangeHelper.read(root.resolve(ModChangeHelper.PENDING)).first()
        Files.createDirectories(to.parent)
        Files.move(from, to)
        assertEquals(ModChanges.Outcome.DONE, restart().second)
        assertEquals(setOf("a-2.jar"), names(mods))
    }

    @Test
    fun `two changes before closing the game are done together`() {
        val a = installed(mods, "a", "1")
        val changes = open()
        changes.queue("One", listOf(ready(changes, shared("a", "2"), a), ready(changes, shared("b", "1"))))
        changes.queue("Two", listOf(ready(changes, shared("a", "3"), a)))
        val (next, _) = restart()
        assertEquals(setOf("a-3.jar", "b-1.jar"), names(mods))
        next.queueUndo()
        restart()
        assertEquals(setOf("a-1.jar"), names(mods))
    }

    @Test
    fun `cancelling keeps the mods as they are`() {
        val changes = open()
        changes.queue("World", listOf(ready(changes, shared("a", "1"))))
        changes.cancelPending()
        val (next, outcome) = restart()
        assertNull(outcome)
        assertNull(next.pending())
        assertEquals(emptySet(), names(mods))
    }

    @Test
    fun `a change that did not get its turn keeps waiting`() {
        val changes = open()
        changes.queue("World", listOf(ready(changes, shared("a", "1"))))
        val next = open()
        assertNull(next.settle())
        assertNotNull(next.pending())
    }

    @Test
    fun `an undo with nothing left to do says so and is forgotten`() {
        val changes = open()
        changes.queue("World", listOf(ready(changes, shared("a", "1"))))
        val (next, _) = restart()
        Files.delete(mods.resolve("a-1.jar"))
        assertFalse(next.queueUndo())
        assertNull(next.undoable())
    }

    @Test
    fun `where jars are locked the new version is written over the old file`() {
        val old = installed(mods, "create", "5")
        val changes = open(locked = true)
        changes.queue("World", listOf(ready(changes, shared("create", "6"), old), ready(changes, shared("new", "1"))))
        assertEquals(emptyList(), changes.toDelete())

        var (next, outcome) = restart(locked = true)
        assertEquals(ModChanges.Outcome.DONE, outcome)
        assertEquals(setOf("create-5.jar", "new-1.jar"), names(mods))
        assertEquals("create 6", String(Files.readAllBytes(old.file)))
        assertEquals(emptyList(), next.toDelete())

        // The undo writes the old version back. Nothing takes the place of the mod that was added: the player deletes it.
        assertTrue(next.queueUndo())
        assertEquals(listOf("new-1.jar"), next.toDelete().map { it.fileName.toString() })
        next = restart(locked = true).also { outcome = it.second }.first
        assertEquals(ModChanges.Outcome.UNDONE, outcome)
        assertEquals("create 5", String(Files.readAllBytes(old.file)))
        // It keeps saying so in the next games, until it is done.
        assertEquals(listOf("new-1.jar"), open(locked = true).toDelete().map { it.fileName.toString() })
        next.toDelete().forEach(Files::delete)
        assertEquals(setOf("create-5.jar"), names(mods))
        assertEquals(emptyList(), open(locked = true).toDelete())
    }

    @Test
    fun `where jars are locked a second change before closing takes the place of the first`() {
        val a = installed(mods, "a", "1")
        val changes = open(locked = true)
        changes.queue("One", listOf(ready(changes, shared("a", "2"), a), ready(changes, shared("b", "1"))))
        changes.queue("Two", listOf(ready(changes, shared("a", "3"), a)))
        val (next, _) = restart(locked = true)
        assertEquals(setOf("a-1.jar", "b-1.jar"), names(mods))
        assertEquals("a 3", String(Files.readAllBytes(a.file)))
        next.queueUndo()
        restart(locked = true)
        assertEquals("a 1", String(Files.readAllBytes(a.file)))
    }

    @Test
    fun `where jars are locked a change that fails writes the old contents back`() {
        val a = installed(mods, "a", "1")
        val b = installed(mods, "b", "1")
        val changes = open(locked = true)
        val gone = ready(changes, shared("b", "2"), b)
        changes.queue("World", listOf(ready(changes, shared("a", "2"), a), ready(changes, shared("c", "1")), gone))
        Files.delete(gone.second)
        assertEquals(ModChanges.Outcome.FAILED, restart(locked = true).second)
        assertEquals(setOf("a-1.jar", "b-1.jar"), names(mods))
        assertEquals("a 1", String(Files.readAllBytes(a.file)))
        assertEquals("b 1", String(Files.readAllBytes(b.file)))
    }

    @Test
    fun `where jars are locked cancelling leaves nothing to delete`() {
        val old = installed(mods, "a", "1")
        val changes = open(locked = true)
        changes.queue("World", listOf(ready(changes, shared("a", "2"), old)))
        changes.cancelPending()
        assertEquals(emptyList(), changes.toDelete())
        assertNull(restart(locked = true).second)
        assertEquals(setOf("a-1.jar"), names(mods))
    }

    /** A game with the jar of "a" open, from when it starts until it closes. */
    private fun play(old: Path, locked: Boolean) {
        val game = ProcessBuilder(
            File(System.getProperty("java.home"), "bin/java").path, "-cp", System.getProperty("java.class.path"),
            ClosingGame::class.java.name, root.toString(), mods.toString(), old.toString(), locked.toString(),
        ).inheritIO().start()
        assertTrue(game.waitFor(30, TimeUnit.SECONDS))
    }

    private fun jar(old: InstalledJar) = old.also {
        ZipOutputStream(Files.newOutputStream(it.file)).use { zip -> zip.putNextEntry(ZipEntry("a.txt")) }
    }

    @Test
    fun `where jars are locked the game writes the new ones while it closes`() {
        val old = jar(installed(mods, "a", "1"))
        val changes = open(locked = true)
        changes.queue("W\u00f6rld \u0141", listOf(ready(changes, shared("a", "2"), old)))
        play(old.file, locked = true)
        assertEquals(setOf("a-1.jar"), names(mods))
        assertEquals("a 2", String(Files.readAllBytes(old.file)))
        val next = open(locked = true)
        assertEquals(ModChanges.Outcome.DONE, next.settle()?.first)
        assertEquals(emptyList(), next.toDelete())
    }

    @Test
    fun `the game changes the mods itself while it closes`() {
        Assumptions.assumeFalse(System.getProperty("os.name").startsWith("Windows"))
        val old = jar(installed(mods, "a", "1"))
        val changes = open()
        changes.queue("World", listOf(ready(changes, shared("a", "2"), old)))
        play(old.file, locked = false)
        assertEquals(setOf("a-2.jar"), names(mods))
        assertEquals(ModChanges.Outcome.DONE, open().settle()?.first)
    }

}

/** A game that uses a mod's jar and closes. */
internal object ClosingGame {
    @JvmStatic
    fun main(args: Array<String>) {
        val changes = ModChanges(Paths.get(args[0]), { Paths.get(args[1]) }, args[3].toBoolean())
        changes.watchGame()
        opened = JarFile(args[2])
        Thread.sleep(300)
    }

    private var opened: JarFile? = null
}
