// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mods

import dev.hopline.Hopline
import dev.hopline.api.sync.HostLink
import dev.hopline.api.sync.ModFileSource
import dev.hopline.util.toHex
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

/** [host]: who gives what Modrinth does not have, through one of [sources]; null when it is not known. */
internal class ModDownloads(
    private val modrinth: ModrinthFiles,
    private val changes: ModChanges,
    private val host: HostLink? = null,
    private val sources: List<ModFileSource> = emptyList(),
) {
    /** Where each of [wanted] comes from. Throws when Modrinth cannot be asked. */
    fun plan(wanted: List<ModChange>): List<PlannedMod> {
        val urls = modrinth.find(wanted.map { it.mod.sha512 })
        val given = givenByHost(wanted.map { it.mod }.filter { it.sha512 !in urls })
        return wanted.map { change ->
            val hash = change.mod.sha512
            when {
                hash in urls -> PlannedMod(change, ModOrigin.MODRINTH, url = urls[hash])
                hash in given -> PlannedMod(change, ModOrigin.HOST, source = given[hash])
                else -> PlannedMod(change, ModOrigin.NONE)
            }
        }
    }

    private fun givenByHost(mods: List<SharedMod>): Map<String, ModFileSource> {
        val given = HashMap<String, ModFileSource>()
        if (host == null || mods.isEmpty()) return given
        for (source in sources) {
            try {
                source.available(host, mods).forEach { if (it !in given) given[it] = source }
            } catch (e: Exception) {
                Hopline.LOG.warn("The host's files could not be asked for: {}", e.toString())
            }
        }
        return given
    }

    /** Downloads [mods], checks every byte and leaves them ready for when the game closes. All or nothing. */
    fun fetch(mods: List<PlannedMod>, from: String, isCancelled: () -> Boolean, onBytes: (total: Long) -> Unit) {
        var total = 0L
        val ready = mods.map { planned ->
            val mod = planned.change.mod
            val file = changes.stagedFile(mod.sha512)
            if (!isComplete(file, mod)) {
                val before = total
                if (planned.source != null && host != null) {
                    val given = planned.source.fetch(host, mod, { isCancelled() }, { bytes -> onBytes(before + bytes.coerceIn(0, mod.size)) })
                    Files.newInputStream(given).use { save(it, mod, file, isCancelled) {} }
                } else {
                    val url = planned.url ?: throw IOException("${mod.name} cannot be downloaded")
                    modrinth.open(url).use { save(it, mod, file, isCancelled) { bytes -> onBytes(before + bytes) } }
                }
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
