// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mods

import dev.hopline.mods.apply.ModChangeHelper
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit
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
    private fun open() = ModChanges(root, { mods }) { clock++ }

    private fun ready(changes: ModChanges, mod: SharedMod, vararg replaces: InstalledJar): Pair<ModChange, Path> {
        val file = changes.stagedFile(mod.sha512)
        Files.createDirectories(file.parent)
        Files.write(file, "${mod.id} ${mod.version}".toByteArray())
        return ModChange(mod, replaces.toList()) to file
    }

    /** The game closes, the helper runs and the game starts again. */
    private fun restart(): Pair<ModChanges, ModChanges.Outcome?> {
        ModChangeHelper.run(root, 0)
        val next = open()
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
        val first = ModChangeHelper.read(root.resolve(ModChangeHelper.PENDING)).first()
        Files.createDirectories(first[1].parent)
        Files.move(first[0], first[1])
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
    fun `the helper waits for the game in a process of its own`() {
        val changes = open()
        changes.queue("Wörld ñ", listOf(ready(changes, shared("a", "1"))))
        val name = ModChangeHelper::class.java.name.replace('.', '/') + ".class"
        val classes = game.resolve("only the helper")
        Files.createDirectories(classes.resolve(name).parent)
        ModChangeHelper::class.java.classLoader.getResourceAsStream(name)!!.use { Files.copy(it, classes.resolve(name)) }
        val running = RandomAccessFile(root.resolve(ModChangeHelper.LOCK).toFile(), "rw")
        val lock = running.channel.lock()
        val helper = ProcessBuilder(
            File(System.getProperty("java.home"), "bin/java").path, "-cp", classes.toString(), ModChangeHelper::class.java.name, root.toString(),
        ).inheritIO().start()
        try {
            assertFalse(helper.waitFor(1500, TimeUnit.MILLISECONDS))
            assertEquals(emptySet(), names(mods))
            lock.release()
            assertTrue(helper.waitFor(20, TimeUnit.SECONDS))
            assertEquals(setOf("a-1.jar"), names(mods))
        } finally {
            helper.destroy()
            running.close()
        }
    }
}
