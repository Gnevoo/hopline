// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mods

import dev.hopline.util.toHex
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

internal class ModDownloads(private val modrinth: ModrinthFiles, private val source: ModSource?, private val changes: ModChanges) {
    /** Where each of [wanted] can come from. Throws when Modrinth cannot be asked. */
    fun plan(wanted: List<ModChange>): List<PlannedMod> {
        val urls = modrinth.find(wanted.map { it.mod.sha512 })
        return wanted.map { change ->
            val url = urls[change.mod.sha512]
            val origin = when {
                url != null -> ModOrigin.MODRINTH
                source != null && source.has(change.mod) -> ModOrigin.SOURCE
                else -> ModOrigin.NONE
            }
            PlannedMod(change, origin, url)
        }
    }

    /** Downloads [mods], checks every byte and leaves them ready for when the game closes. All or nothing. */
    fun fetch(mods: List<PlannedMod>, from: String, isCancelled: () -> Boolean, onBytes: (total: Long) -> Unit) {
        var total = 0L
        val ready = mods.map { planned ->
            val mod = planned.change.mod
            val file = changes.stagedFile(mod.sha512)
            if (!isComplete(file, mod)) {
                val before = total
                val input = when (planned.origin) {
                    ModOrigin.MODRINTH -> modrinth.open(planned.url!!)
                    ModOrigin.SOURCE -> source!!.open(mod)
                    ModOrigin.NONE -> throw IOException("${mod.name} cannot be downloaded")
                }
                input.use { save(it, mod, file, isCancelled) { bytes -> onBytes(before + bytes) } }
            }
            total += mod.size
            onBytes(total)
            planned.change to file
        }
        if (isCancelled()) throw CancelledDownload()
        changes.queue(from, ready)
    }

    private fun isComplete(file: Path, mod: SharedMod): Boolean =
        Files.isRegularFile(file) && Files.size(file) == mod.size && FileHashes.of(file).sha512 == mod.sha512

    private fun save(input: InputStream, mod: SharedMod, file: Path, isCancelled: () -> Boolean, onBytes: (Long) -> Unit) {
        Files.createDirectories(file.parent)
        val part = file.resolveSibling(file.fileName.toString() + ".part")
        try {
            val digest = MessageDigest.getInstance("SHA-512")
            var size = 0L
            Files.newOutputStream(part).use { output ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    if (isCancelled()) throw CancelledDownload()
                    val n = input.read(buffer)
                    if (n < 0) break
                    size += n
                    if (size > mod.size) throw IOException("${mod.name} is bigger than announced")
                    digest.update(buffer, 0, n)
                    output.write(buffer, 0, n)
                    onBytes(size)
                }
            }
            if (digest.digest().toHex() != mod.sha512) throw IOException("${mod.name} is not the announced file")
            Files.move(part, file, StandardCopyOption.REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(part)
        }
    }
}

internal class CancelledDownload : IOException("Cancelled")
