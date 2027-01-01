// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mods

import java.net.URLEncoder
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * The mods Modrinth does not have: the player downloads them with the browser, and here their files are recognised in the
 * downloads folder. Only jars of exactly the size of a mod that is missing are read, and only one with its very SHA-512
 * counts. Nothing in that folder is changed.
 */
internal class HandDownloads(private val folders: () -> List<Path> = ::downloadFolders) {
    private data class Seen(val file: Path, val size: Long, val modified: Long)

    private val read = HashMap<Seen, String>()

    /** The file of each of [mods] that is there, by SHA-512. */
    @Synchronized
    fun find(mods: List<SharedMod>): Map<String, Path> {
        val sizes = mods.map { it.size }.toSet()
        val hashes = mods.map { it.sha512 }.toSet()
        val found = HashMap<String, Path>()
        for (file in folders().flatMap { it.toFile().listFiles().orEmpty().toList() }) {
            if (!file.name.endsWith(".jar", ignoreCase = true) || !file.isFile || file.length() !in sizes) continue
            val seen = Seen(file.toPath(), file.length(), file.lastModified())
            val hash = try {
                read.getOrPut(seen) { FileHashes.of(seen.file).sha512 }
            } catch (_: java.io.IOException) {
                continue // still being written
            }
            if (hash in hashes) found[hash] = seen.file
        }
        return found
    }

    companion object {
        /**
         * CurseForge's own search page for [mod]. The address is always CurseForge's: the list comes from somebody else, so
         * only the mod's name is taken from it.
         */
        fun searchPage(mod: SharedMod, minecraft: String): String =
            "https://www.curseforge.com/minecraft/search?class=mc-mods&version=${encode(minecraft)}&search=${encode(mod.name.take(MAX_NAME))}"

        private fun encode(text: String): String = URLEncoder.encode(text, "UTF-8")

        private const val MAX_NAME = 80

        private fun downloadFolders(): List<Path> {
            val home = Paths.get(System.getProperty("user.home"))
            val config = System.getenv("XDG_CONFIG_HOME")?.takeIf { it.isNotEmpty() }?.let { Paths.get(it) } ?: home.resolve(".config")
            return listOfNotNull(home.resolve("Downloads"), linuxFolder(config.resolve("user-dirs.dirs"), home))
                .map { it.toAbsolutePath().normalize() }.distinct().filter { Files.isDirectory(it) }
        }

        /** Linux names the folder in the player's language and writes where it is in [file]. */
        internal fun linuxFolder(file: Path, home: Path): Path? = try {
            Files.readAllLines(file).firstOrNull { it.startsWith("XDG_DOWNLOAD_DIR=") }?.substringAfter('=')?.trim('"', ' ')
                ?.replace("\$HOME", home.toString())?.let { Paths.get(it) }
                ?.takeIf { it.isAbsolute && it.normalize() != home.toAbsolutePath().normalize() }
        } catch (_: Exception) {
            null
        }
    }
}
