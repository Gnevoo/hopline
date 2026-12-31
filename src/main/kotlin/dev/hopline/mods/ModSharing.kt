// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mods

import com.google.gson.JsonObject
import dev.hopline.Hopline
import dev.hopline.util.parseJson
import dev.hopline.util.readUtf8
import dev.hopline.util.writeUtf8
import java.nio.file.Files
import java.nio.file.Path

/** Whether this player lets friends with the invite see which mods they play with. Nobody is told anything until it is turned on. */
internal class ModSharing(private val file: () -> Path) {
    private var known: Boolean? = null

    @get:Synchronized
    @set:Synchronized
    var enabled: Boolean
        get() = known ?: read().also { known = it }
        set(value) {
            known = value
            try {
                Files.createDirectories(file().parent)
                writeUtf8(file(), JsonObject().apply { addProperty("shareModList", value) }.toString())
            } catch (e: Exception) {
                Hopline.LOG.warn("Whether to share the mod list could not be saved: {}", e.toString())
            }
        }

    /** Anything but a clear yes is a no, also where there is no game to ask for its folder (the tests of 1.12.2). */
    private fun read(): Boolean = try {
        Files.exists(file()) && parseJson(readUtf8(file())).asJsonObject.get("shareModList").asBoolean
    } catch (_: Throwable) {
        false
    }

    companion object {
        val current = ModSharing { InstalledMods.gameDir().resolve("hopline/mod-list.json") }
    }
}
