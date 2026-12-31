// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mods

import dev.hopline.Hopline
import dev.hopline.mods.apply.ModChangeHelper
import dev.hopline.util.Json
import dev.hopline.util.readUtf8
import dev.hopline.util.writeUtf8
import java.io.File
import java.io.RandomAccessFile
import java.nio.channels.FileLock
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.StandardCopyOption
import java.util.Base64

/**
 * A file a change puts in the mods folder ([target]) or takes out of it. [stored]: where it is while it is not there.
 * [byHand]: the player has to delete it, because the jar is locked until the game closes and there is no Hopline jar to run
 * [ModChangeHelper] from; [stored] is a copy.
 */
internal data class MovedMod(
    val ids: List<String>,
    val name: String,
    val version: String,
    val stored: String,
    val target: String,
    val byHand: Boolean = false,
)

/** A set of changes to the mods, waiting for the game to close or already done. [undoes]: the change it takes back. */
internal data class ModChangeSet(
    val id: Long,
    val from: String,
    val added: List<MovedMod>,
    val removed: List<MovedMod>,
    val undoes: Long? = null,
)

/**
 * The changes to the mods folder: they wait in [root] until the game is closed, and the jars they replace stay there so
 * that they can be put back. One [ModChangeSet] can be waiting at a time; a new one joins it. The game moves the
 * files while it closes. Where the jars of a running game are locked, [ModChangeHelper] does it right after, from [ownJar];
 * without that jar the new ones are put in and the player deletes the old ones: see [toDelete].
 */
internal class ModChanges(
    private val root: Path,
    private val modsFolder: () -> Path,
    /** Hopline's jar (or its folder of classes), or null when it is not a file of its own. */
    private val ownJar: () -> Path?,
    /** Windows locks the jars of a running game: they cannot be moved nor deleted before it has closed completely. */
    private val jarsAreLocked: Boolean = System.getProperty("os.name").orEmpty().startsWith("Windows"),
    private val now: () -> Long = System::currentTimeMillis,
) {
    /** [leftovers]: files a change that is done left for the player to delete. */
    private class State(
        var pending: ModChangeSet? = null,
        var history: List<ModChangeSet>? = null,
        var leftovers: List<String>? = null,
    )

    enum class Outcome { DONE, UNDONE, FAILED }

    private var state: State = load()
    private var gameLock: FileLock? = null

    fun stagedFile(sha512: String): Path = root.resolve("downloads").resolve("$sha512.jar")

    @Synchronized
    fun pending(): ModChangeSet? = state.pending

    /** The change [queueUndo] would take back: the last one, unless another is waiting. */
    @Synchronized
    fun undoable(): ModChangeSet? = if (state.pending != null) null else state.history.orEmpty().lastOrNull()

    /** The files the player has to delete with the game closed, for the change that waits and for those already done. */
    @Synchronized
    fun toDelete(): List<Path> =
        (state.leftovers.orEmpty() + state.pending?.removed.orEmpty().filter { it.byHand }.map { it.target })
            .distinct().map { Paths.get(it) }.filter { Files.exists(it) }

    /** Leaves [ready] (each change with its downloaded file) for when the game closes. */
    @Synchronized
    fun queue(from: String, ready: List<Pair<ModChange, Path>>) {
        val before = state.pending?.takeIf { it.undoes == null }
        val id = newId()
        val newIds = ready.flatMap { it.first.mod.ids }.toSet()
        val kept = before?.added.orEmpty().filter { old -> old.ids.none { it in newIds } }
        val removedBefore = before?.removed.orEmpty()
        val removed = removedBefore + ready.flatMap { it.first.replaces }.distinct()
            .filter { jar -> removedBefore.none { it.target == jar.file.toString() } }
            .map { leaving(MovedMod(it.ids, it.name, it.version, "", it.file.toString()), id) }
        val leaving = removed.filter { !it.byHand }.map { Paths.get(it.target) }.toSet()
        val names = kept.map { Paths.get(it.target).fileName.toString().lowercase() }.toHashSet()
        val folder = modsFolder()
        val added = kept + ready.map { (change, file) ->
            val name = ModFileNames.free(change.mod.file) { name ->
                name.lowercase() in names || folder.resolve(name).let { Files.exists(it) && it !in leaving }
            }
            names.add(name.lowercase())
            MovedMod(change.mod.ids, change.mod.name, change.mod.version, file.toString(), folder.resolve(name).toString())
        }
        wait(ModChangeSet(id, from, added, removed))
    }

    /** Puts back what the last change replaced and takes away what it added. False when there is nothing left to undo. */
    @Synchronized
    fun queueUndo(): Boolean {
        val last = undoable() ?: return false
        val id = newId()
        val removed = last.added.filter { Files.exists(Paths.get(it.target)) }
            .map { leaving(it, id) }
        val leaving = removed.filter { !it.byHand }.map { it.target }.toSet()
        val added = last.removed.filter { Files.exists(Paths.get(it.stored)) && (it.target in leaving || !Files.exists(Paths.get(it.target))) }
        if (removed.isEmpty() && added.isEmpty()) {
            state.history = state.history.orEmpty().dropLast(1)
            save()
            return false
        }
        wait(ModChangeSet(id, last.from, added, removed, undoes = last.id))
        return true
    }

    @Synchronized
    fun cancelPending() {
        Files.deleteIfExists(root.resolve(ModChangeHelper.PENDING))
        val copies = state.pending?.removed.orEmpty().filter { it.byHand }.map { Paths.get(it.stored) }
        state.pending = null
        save()
        copies.forEach { Files.deleteIfExists(it) }
        deleteTree(root.resolve("downloads"))
    }

    /** [mod] on its way out: moved when the game closes or, if it is locked until then, copied now for an undo. */
    private fun leaving(mod: MovedMod, id: Long): MovedMod {
        val file = Paths.get(mod.target)
        val stored = backup(id, file)
        val byHand = jarsAreLocked && ownJar() == null
        if (byHand) {
            Files.createDirectories(stored.parent)
            Files.copy(file, stored, StandardCopyOption.REPLACE_EXISTING)
        }
        return mod.copy(stored = stored.toString(), byHand = byHand)
    }

    private fun newId(): Long = maxOf(now(), (state.history.orEmpty().maxOfOrNull { it.id } ?: 0L) + 1)

    private fun backup(id: Long, file: Path): Path = root.resolve("replaced").resolve(id.toString()).resolve(file.fileName.toString())

    private fun wait(change: ModChangeSet) {
        Files.createDirectories(root)
        fun line(from: String, to: String) = listOf(from, to).joinToString("\t") { Base64.getEncoder().encodeToString(it.toByteArray(Charsets.UTF_8)) }
        val lines = listOf(ModChangeHelper.HEADER) + change.removed.filter { !it.byHand }.map { line(it.target, it.stored) } +
            change.added.map { line(it.stored, it.target) }
        state.pending = change
        save()
        replace(root.resolve(ModChangeHelper.PENDING), lines.joinToString("\n"))
    }

    /** When the game starts: what happened to the change that was waiting, or null when nothing did. */
    @Synchronized
    fun settle(): Pair<Outcome, ModChangeSet>? {
        val resultFile = root.resolve(ModChangeHelper.RESULT)
        if (!Files.exists(resultFile)) return null
        val result = readUtf8(resultFile)
        val change = state.pending
        state.pending = null
        var outcome: Pair<Outcome, ModChangeSet>? = null
        if (change != null && result == ModChangeHelper.OK) {
            if (change.undoes != null) {
                state.history = state.history.orEmpty().filter { it.id != change.undoes }
                outcome = Outcome.UNDONE to change
            } else {
                state.history = (state.history.orEmpty() + change).takeLast(KEPT_CHANGES)
                outcome = Outcome.DONE to change
            }
        } else if (change != null) {
            Hopline.LOG.warn("The mods could not be changed: {}", result)
            outcome = Outcome.FAILED to change
        }
        if (outcome != null && outcome.first != Outcome.FAILED) {
            val put = outcome.second.added.map { it.target }.toSet()
            val left = state.leftovers.orEmpty() + outcome.second.removed.filter { it.byHand }.map { it.target }
            state.leftovers = left.distinct().filter { it !in put && Files.exists(Paths.get(it)) }
        }
        save()
        Files.deleteIfExists(resultFile)
        deleteTree(root.resolve("downloads"))
        // Only what an undo can still put back stays. After a failure a jar may be nowhere else: nothing is deleted.
        if (outcome?.first != Outcome.FAILED) {
            val inUse = state.history.orEmpty().flatMap { it.removed }.map { Paths.get(it.stored).parent }.toSet()
            root.resolve("replaced").toFile().listFiles().orEmpty().filter { it.toPath() !in inUse }.forEach { deleteTree(it.toPath()) }
        }
        return outcome
    }

    /**
     * Moves the files when the game closes: inside the game itself or, if it would have to move jars that are locked until
     * the game is gone, with [ModChangeHelper], which waits for the lock this takes.
     */
    fun watchGame() {
        Files.createDirectories(root)
        if (jarsAreLocked) ownJar() // looked for now: later the game is closing
        gameLock = RandomAccessFile(root.resolve(ModChangeHelper.LOCK).toFile(), "rw").channel.tryLock()
        Runtime.getRuntime().addShutdownHook(Thread({
            try {
                val waiting = pending() ?: return@Thread
                if (jarsAreLocked && waiting.removed.any { !it.byHand }) startHelper() else ModChangeHelper.run(root, 0)
            } catch (e: Throwable) {
                Hopline.LOG.warn("The mods will be changed another time: {}", e.toString())
            }
        }, "Hopline-Mod-Changes"))
    }

    /**
     * The Java that runs the game runs [ModChangeHelper] from the jar already installed: nothing is written to the disk for
     * it. The paths are relative because Java for Windows misreads some letters in its arguments.
     */
    private fun startHelper() {
        val folder = root.toAbsolutePath().normalize()
        val jar = (ownJar() ?: throw IllegalStateException("Hopline's jar is gone")).toAbsolutePath().normalize()
        val from = if (jar.root == folder.root) folder.relativize(jar) else jar
        ProcessBuilder(java(), "-Xmx64m", "-cp", from.toString(), ModChangeHelper::class.java.name, ".")
            .directory(folder.toFile())
            .redirectErrorStream(true).redirectOutput(folder.resolve("helper.log").toFile())
            .start()
    }

    private fun java(): String {
        val bin = File(System.getProperty("java.home"), "bin")
        return listOf("javaw.exe", "java.exe", "java").map { File(bin, it) }.firstOrNull { it.isFile }?.path ?: "java"
    }

    private fun load(): State = try {
        val file = root.resolve(STATE)
        (if (Files.exists(file)) Json.compact.fromJson(readUtf8(file), State::class.java) else null) ?: State()
    } catch (e: Exception) {
        Hopline.LOG.warn("The list of mod changes is unreadable: {}", e.toString())
        State()
    }

    private fun save() {
        Files.createDirectories(root)
        replace(root.resolve(STATE), Json.compact.toJson(state))
    }

    private fun replace(file: Path, text: String) {
        val part = file.resolveSibling(file.fileName.toString() + ".part")
        writeUtf8(part, text)
        Files.move(part, file, StandardCopyOption.REPLACE_EXISTING)
    }

    private fun deleteTree(path: Path) {
        if (!path.toFile().deleteRecursively()) Hopline.LOG.debug("Could not delete all of {}", path)
    }

    private companion object {
        const val STATE = "changes.json"
        const val KEPT_CHANGES = 5
    }
}
