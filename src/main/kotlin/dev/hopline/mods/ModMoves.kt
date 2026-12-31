// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mods

import dev.hopline.util.readUtf8
import dev.hopline.util.writeUtf8
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.StandardCopyOption
import java.util.Base64

/**
 * The file moves that wait for the game to close, in one folder: [PENDING] (one "from[tab]to" per line, both Base64 of
 * the UTF-8 path, after a header) and, once done, [RESULT].
 */
internal object ModMoves {
    const val PENDING = "pending.txt"
    const val RESULT = "result.txt"
    const val OK = "ok"
    private const val HEADER = "hopline-mods 1"

    fun encode(moves: List<Pair<String, String>>): String =
        (listOf(HEADER) + moves.map { (from, to) -> encode(from) + "\t" + encode(to) }).joinToString("\n")

    private fun encode(path: String) = Base64.getEncoder().encodeToString(path.toByteArray(Charsets.UTF_8))

    fun read(pending: Path): List<Pair<Path, Path>> {
        val lines = readUtf8(pending).split('\n')
        if (lines.first() != HEADER) throw IOException("Unknown format of $pending")
        return lines.drop(1).filter { it.isNotEmpty() }.map { line ->
            val (from, to) = line.split('\t').map { Paths.get(String(Base64.getDecoder().decode(it), Charsets.UTF_8)) }
            from to to
        }
    }

    /** Does what [PENDING] says and writes [RESULT]. All or nothing; a run that was cut short is resumed. */
    fun run(folder: Path): Boolean {
        val pending = folder.resolve(PENDING)
        if (!Files.exists(pending)) return false
        var outcome = OK
        val done = ArrayList<Pair<Path, Path>>()
        try {
            for (move in read(pending)) {
                move(move.first, move.second)
                done.add(move)
            }
        } catch (e: Exception) {
            outcome = "failed $e"
            for ((from, to) in done.asReversed()) {
                try {
                    move(to, from)
                } catch (undo: Exception) {
                    outcome += "; could not put back $from: $undo"
                }
            }
        }
        writeUtf8(folder.resolve(RESULT), outcome)
        Files.deleteIfExists(pending)
        return outcome == OK
    }

    private fun move(from: Path, to: Path) {
        if (!Files.exists(from) && Files.exists(to)) return // done by a run that was cut short
        if (Files.exists(to)) throw IOException("Already there: $to")
        Files.createDirectories(to.parent)
        try {
            Files.move(from, to, StandardCopyOption.ATOMIC_MOVE)
        } catch (_: AtomicMoveNotSupportedException) {
            // Another drive.
            val part = to.resolveSibling(to.fileName.toString() + ".part")
            Files.copy(from, part, StandardCopyOption.REPLACE_EXISTING)
            try {
                Files.delete(from)
            } catch (e: IOException) {
                Files.deleteIfExists(part)
                throw e
            }
            Files.move(part, to)
        }
    }
}
