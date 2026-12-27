// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.client

import dev.hopline.util.readUtf8
import dev.hopline.util.writeUtf8
import com.google.gson.JsonObject
import dev.hopline.util.parseJson
import dev.hopline.Hopline
import net.minecraft.client.Minecraft
import java.nio.file.Files
import java.nio.file.Path

/** Small per-player Hopline settings: `<gameDir>/hopline/settings.json`. */
internal object ClientPrefs {
    private val lock = Any()
    private var cache: JsonObject? = null

    private fun file(): Path = Minecraft.getInstance().gameDirectory.toPath().resolve("hopline/settings.json")

    private fun load(): JsonObject = synchronized(lock) {
        cache ?: runCatching {
            val f = file()
            if (Files.isRegularFile(f)) parseJson(readUtf8(f)).asJsonObject else JsonObject()
        }.getOrElse {
            Hopline.LOG.warn("Hopline settings unreadable, using defaults: {}", it.toString())
            JsonObject()
        }.also { cache = it }
    }

    private fun save(json: JsonObject) {
        runCatching {
            val f = file()
            Files.createDirectories(f.parent)
            writeUtf8(f, json.toString())
        }.onFailure { Hopline.LOG.warn("Could not save Hopline settings: {}", it.toString()) }
    }

    /** Whether route [type]'s slow-relay advice may be shown ("Don't show again" turns it off). */
    fun hintEnabled(type: String): Boolean =
        load().getAsJsonObject(HINTS)?.get(type)?.takeIf { it.isJsonPrimitive }?.asBoolean ?: true

    fun setHintEnabled(type: String, enabled: Boolean) {
        val json = synchronized(lock) {
            val root = load()
            val hints = root.getAsJsonObject(HINTS) ?: JsonObject().also { root.add(HINTS, it) }
            hints.addProperty(type, enabled)
            //? if >=1.18 {
            root.deepCopy()
            //?} else
            /*parseJson(root.toString()).asJsonObject*/
        }
        save(json)
    }

    private const val HINTS = "routeHints"
}
