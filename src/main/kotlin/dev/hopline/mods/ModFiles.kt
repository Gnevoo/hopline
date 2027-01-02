// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mods

import dev.hopline.Hopline
import dev.hopline.util.Json
import dev.hopline.util.toHex
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

/** A mod jar of this game. [ids]: the mods it declares, not those of other jars inside it. [clientOnly]: nobody else needs it. */
data class InstalledJar(
    val ids: List<String>,
    val name: String,
    val version: String,
    val file: Path,
    val clientOnly: Boolean = false,
) {
    val id: String get() = ids.first()
}

/** One mod file of a [SharedModList]. [library]: adds nothing to a world, so a newer version is as good. */
data class SharedMod(
    val ids: List<String>,
    val name: String,
    val version: String,
    val file: String,
    val size: Long,
    val sha512: String,
    val sha1: String,
    val library: Boolean = false,
) {
    val id: String get() = ids.first()

    /**
     * It adds blocks, items or creatures: every loader turns away a player without them. Only the host knows. Outside the
     * constructor because other mods were compiled against that one.
     */
    var needed: Boolean = false
        internal set
}

/** The mods somebody plays with, enough for a friend to get the same files. */
data class SharedModList(
    val minecraft: String,
    val loader: String,
    val loaderVersion: String,
    val mods: List<SharedMod>,
) {
    fun toJson(): ByteArray = Json.compact.toJson(this).toByteArray(Charsets.UTF_8)

    companion object {
        const val MAX_MODS = 2000
        private val SHA512 = Regex("[0-9a-f]{128}")
        private val SHA1 = Regex("[0-9a-f]{40}")
        private val ID = Regex("[A-Za-z0-9_.+-]{1,128}")

        private class RawMod {
            var ids: List<String?>? = null
            var name: String? = null
            var version: String? = null
            var file: String? = null
            var size: Long? = null
            var sha512: String? = null
            var sha1: String? = null
            var library: Boolean? = null
            var needed: Boolean? = null
        }

        private class RawList {
            var minecraft: String? = null
            var loader: String? = null
            var loaderVersion: String? = null
            var mods: List<RawMod?>? = null
        }

        /** Null when [bytes] is not a list this version understands. It may come from anybody: every field is checked. */
        fun fromJson(bytes: ByteArray): SharedModList? = try {
            val raw = Json.compact.fromJson(String(bytes, Charsets.UTF_8), RawList::class.java)
            val mods = raw.mods!!
            require(mods.size <= MAX_MODS)
            SharedModList(plain(raw.minecraft!!), plain(raw.loader!!), plain(raw.loaderVersion.orEmpty()), mods.map { check(it!!) })
        } catch (e: Exception) {
            null
        }

        private fun check(raw: RawMod): SharedMod {
            val ids = raw.ids!!.map { it!! }
            require(ids.isNotEmpty() && ids.all(ID::matches))
            require(raw.size!! > 0)
            require(SHA512.matches(raw.sha512!!) && SHA1.matches(raw.sha1!!))
            require(ModFileNames.isSafe(raw.file!!))
            return SharedMod(
                ids, plain(raw.name.orEmpty()).ifBlank { ids.first() }, plain(raw.version.orEmpty()), raw.file!!,
                raw.size!!, raw.sha512!!, raw.sha1!!, raw.library ?: false,
            ).also { it.needed = raw.needed ?: false }
        }

        /** Shown on screens: no formatting codes, no line breaks, no endless text. */
        private fun plain(text: String): String =
            text.filter { !it.isISOControl() && it != '\u00a7' && Character.getType(it) != Character.FORMAT.toInt() }.take(100)
    }
}

object ModFileNames {
    private val RESERVED = Regex("(?i)(con|prn|aux|nul|com[0-9]|lpt[0-9])(\\..*)?")

    /** A plain "name.jar" on every system: it can only end up inside the mods folder. */
    fun isSafe(name: String): Boolean =
        name.length in 5..200 && name.endsWith(".jar", ignoreCase = true) && !name.startsWith(".") &&
            name.none { it.isISOControl() || it in "\\/:*?\"<>|" } && !RESERVED.matches(name)

    /** [name], or "name-2.jar" and so on while [taken] says there is one already. */
    fun free(name: String, taken: (String) -> Boolean): String {
        if (!taken(name)) return name
        val base = name.dropLast(4)
        return generateSequence(2) { it + 1 }.map { "$base-$it.jar" }.first { !taken(it) }
    }
}

/** This game's own mods, as the loader entry point describes them. */
object InstalledMods {
    @JvmField
    var provider: () -> List<InstalledJar> = { emptyList() }

    /** "fabric", "forge" or "neoforge". */
    @Volatile
    var loader: String = ""

    /** The mods folder; the entry point says when the loader uses another one. */
    @JvmField
    var folder: () -> Path = { gameDir().resolve("mods") }

    @JvmField
    var gameDir: () -> Path = { net.minecraft.client.Minecraft.getInstance().gameDirectory.toPath() }

    private val hashes = java.util.concurrent.ConcurrentHashMap<Path, FileHashes>()

    fun jars(): List<InstalledJar> = try {
        // Only what is in the mods folder can be changed there: not the loader, nor jars unpacked from other jars.
        val inside = folder().toAbsolutePath().normalize()
        provider().filter {
            it.file.fileSystem == inside.fileSystem && it.file.toAbsolutePath().normalize().startsWith(inside) && Files.isRegularFile(it.file)
        }
    } catch (e: Exception) {
        Hopline.LOG.warn("Could not list the installed mods: {}", e.toString())
        emptyList()
    }

    /** Every mod running, also the ones inside other jars. */
    fun loadedIds(): Set<String> = Hopline.modListProvider().mapTo(HashSet()) { it.substringBeforeLast('@') }

    fun loaderVersion(): String {
        val id = if (loader == "fabric") "fabricloader" else loader
        return Hopline.modListProvider().firstOrNull { it.substringBefore('@') == id }?.substringAfter('@').orEmpty()
    }

    /** What others need to play with these mods. Reads every jar the first time: not for the render thread. */
    fun shared(isLibrary: (InstalledJar) -> Boolean = { it.ids.all(KnownMods.LIBRARIES::contains) }): SharedModList =
        list(jars().filter { jar -> !jar.clientOnly && jar.ids.none { it in KnownMods.CLIENT_ONLY || it in KnownMods.OWN } }, isLibrary)

    /**
     * Says which mods of [list] a player needs to get in, going by what this game has registered. Not with Polymer, whose
     * mods let players in without them.
     */
    internal fun markNeeded(list: SharedModList, registered: Set<String> = dev.hopline.compat.registeredNamespaces()): SharedModList {
        if (list.mods.any { mod -> mod.ids.any { it.startsWith("polymer") } }) return list
        for (mod in list.mods) mod.needed = mod.ids.any(registered::contains)
        return list
    }

    fun list(jars: List<InstalledJar>, isLibrary: (InstalledJar) -> Boolean = { false }): SharedModList = SharedModList(
        dev.hopline.compat.mcVersionName(), loader, loaderVersion(),
        jars.filter { ModFileNames.isSafe(it.file.fileName.toString()) }.map { jar ->
            val hash = hashes.getOrPut(jar.file) { FileHashes.of(jar.file) }
            SharedMod(jar.ids, jar.name, jar.version, jar.file.fileName.toString(), hash.size, hash.sha512, hash.sha1, isLibrary(jar))
        }.sortedBy { it.id },
    )
}

internal data class FileHashes(val size: Long, val sha1: String, val sha512: String) {
    companion object {
        fun of(file: Path): FileHashes {
            val sha1 = MessageDigest.getInstance("SHA-1")
            val sha512 = MessageDigest.getInstance("SHA-512")
            var size = 0L
            Files.newInputStream(file).use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    sha1.update(buffer, 0, n)
                    sha512.update(buffer, 0, n)
                    size += n
                }
            }
            return FileHashes(size, sha1.digest().toHex(), sha512.digest().toHex())
        }
    }
}
