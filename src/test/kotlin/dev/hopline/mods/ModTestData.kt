// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mods

import dev.hopline.util.toHex
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

internal fun hash(algorithm: String, bytes: ByteArray): String = MessageDigest.getInstance(algorithm).digest(bytes).toHex()

internal fun shared(id: String, version: String, content: String = "$id $version", library: Boolean = false, file: String = "$id-$version.jar"): SharedMod {
    val bytes = content.toByteArray()
    return SharedMod(listOf(id), id, version, file, bytes.size.toLong(), hash("SHA-512", bytes), hash("SHA-1", bytes), library)
}

internal fun listOfMods(vararg mods: SharedMod) = SharedModList("1.21.1", "fabric", "0.16.0", mods.toList())

internal fun installed(folder: Path, id: String, version: String): InstalledJar {
    Files.createDirectories(folder)
    val file = folder.resolve("$id-$version.jar")
    Files.write(file, "$id $version".toByteArray())
    return InstalledJar(listOf(id), id, version, file)
}

internal fun names(folder: Path): Set<String> = folder.toFile().list().orEmpty().toSet()
