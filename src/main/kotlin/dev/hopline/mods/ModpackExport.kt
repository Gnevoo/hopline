// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mods

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import dev.hopline.util.Json
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Writes a .mrpack (Modrinth's modpack format): files Modrinth has go in as links, the others inside. */
internal object ModpackExport {
    class Result(val linked: Int, val inside: Int)

    /** Packs the mods of [list]. Throws when Modrinth cannot be asked. */
    fun write(target: Path, name: String, list: SharedModList, fileOf: (SharedMod) -> Path, modrinth: ModrinthFiles): Result {
        val urls = modrinth.find(list.mods.map { it.sha512 })
        val (linked, inside) = list.mods.partition { it.sha512 in urls }
        val index = JsonObject().apply {
            addProperty("formatVersion", 1)
            addProperty("game", "minecraft")
            addProperty("versionId", "1")
            addProperty("name", name)
            add("files", JsonArray().apply {
                for (mod in linked) add(JsonObject().apply {
                    addProperty("path", "mods/${mod.file}")
                    add("hashes", JsonObject().apply {
                        addProperty("sha1", mod.sha1)
                        addProperty("sha512", mod.sha512)
                    })
                    add("downloads", JsonArray().apply { add(JsonPrimitive(urls.getValue(mod.sha512))) })
                    addProperty("fileSize", mod.size)
                })
            })
            add("dependencies", JsonObject().apply {
                addProperty("minecraft", list.minecraft)
                addProperty(if (list.loader == "fabric") "fabric-loader" else list.loader, list.loaderVersion)
            })
        }
        Files.createDirectories(target.parent)
        val part = target.resolveSibling(target.fileName.toString() + ".part")
        try {
            ZipOutputStream(Files.newOutputStream(part)).use { zip ->
                zip.putNextEntry(ZipEntry("modrinth.index.json"))
                zip.write(Json.compact.toJson(index).toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                for (mod in inside) {
                    zip.putNextEntry(ZipEntry("overrides/mods/${mod.file}"))
                    Files.copy(fileOf(mod), zip)
                    zip.closeEntry()
                }
            }
            Files.move(part, target, StandardCopyOption.REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(part)
        }
        return Result(linked.size, inside.size)
    }
}
