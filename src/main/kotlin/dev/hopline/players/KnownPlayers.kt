// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.players

import com.google.gson.JsonObject
import com.mojang.authlib.GameProfile
import dev.hopline.Hopline
import dev.hopline.util.parseJson
import dev.hopline.util.str
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID

/**
 * Players who already had progress in a world before it had an identity registry.
 *
 * Vanilla LAN and mods like Essential save them under their Mojang UUID. A shared world lets
 * non-premium accounts in by default (offline mode), where the same person arrives with a UUID made
 * from their name: with nothing recorded in [registry] they were taken for a new player and lost their
 * inventory, advancements and statistics. Recording their Mojang UUID first keeps them.
 *
 * [userCache] is the game's usercache.json, the names this PC has seen; [lookup] asks for the others.
 */
internal class KnownPlayers(
    private val playerData: Path,
    private val userCache: Path,
    val registry: IdentityRegistry,
    private val lookup: (UUID) -> String?,
) {
    private var saved: Map<UUID, Long> = emptyMap()
    private var unnamed: List<UUID> = emptyList()
    private var namedDone = false

    /** Imports in the background, once the registry has loaded. */
    fun start() {
        val t = Thread({
            if (registry.awaitLoaded(LOAD_WAIT_MS)) {
                importNamed()
                importUnnamed()
            }
        }, "Hopline-KnownPlayers")
        t.isDaemon = true
        t.start()
    }

    /** Records the players whose name this PC knows. Reads local files only, and only the first time. */
    @Synchronized
    fun importNamed() {
        if (namedDone) return
        namedDone = true
        try {
            saved = savedPlayers()
            val recorded = registry.snapshot().players.values.flatMap { listOfNotNull(it.uuid, it.mojang) }.toSet()
            // Newest first: if two accounts have used the same name, the last one to play keeps it.
            val pending = saved.entries
                .filter { it.key.version() == 4 && it.key !in recorded }
                .sortedByDescending { it.value }
                .map { it.key }
            if (pending.isEmpty()) return
            val names = cachedNames()
            unnamed = pending.filter { it !in names }
            for (id in pending) names[id]?.let { record(id, it) }
        } catch (e: Exception) {
            Hopline.LOG.warn("Could not import the world's earlier players: {}", e.toString())
        }
    }

    /** Records the rest, asking for each name; the first [lookup] that throws ends it until the next time. */
    fun importUnnamed() {
        val ids = synchronized(this) { unnamed.also { unnamed = emptyList() } }
        try {
            for (id in ids.take(MAX_LOOKUPS)) lookup(id)?.let { record(id, it) }
        } catch (e: Exception) {
            Hopline.LOG.warn("Could not look up the names of the world's earlier players: {}", e.toString())
        }
    }

    private fun record(id: UUID, name: String) {
        // Played later without a premium account: that is where their latest progress is.
        val offline = saved[offlineId(name)]
        if (offline != null && offline >= saved.getValue(id)) return
        // A name already recorded keeps its UUID; the registry only notes the Mojang one.
        val canonical = registry.resolve(GameProfile(id, name), true)
        Hopline.LOG.info("Earlier player {} recorded in the identity registry (keeps their data: {})", name, canonical.id == id)
    }

    /** UUID and last save time of every player with a data file. */
    private fun savedPlayers(): Map<UUID, Long> {
        if (!Files.isDirectory(playerData)) return emptyMap()
        val out = HashMap<UUID, Long>()
        Files.newDirectoryStream(playerData, "*.dat").use { files ->
            for (file in files) {
                val id = parseId(file.fileName.toString().removeSuffix(".dat")) ?: continue
                out[id] = Files.getLastModifiedTime(file).toMillis()
            }
        }
        return out
    }

    private fun cachedNames(): Map<UUID, String> {
        if (!Files.isRegularFile(userCache)) return emptyMap()
        return try {
            val out = HashMap<UUID, String>()
            for (element in parseJson(String(Files.readAllBytes(userCache), StandardCharsets.UTF_8)).asJsonArray) {
                val entry = element as? JsonObject ?: continue
                val id = entry.str("uuid")?.let { parseId(it) } ?: continue
                val name = entry.str("name") ?: continue
                if (name.isNotBlank()) out[id] = name
            }
            out
        } catch (e: Exception) {
            Hopline.LOG.warn("Could not read {}: {}", userCache, e.toString())
            emptyMap()
        }
    }

    private fun parseId(text: String): UUID? = try {
        UUID.fromString(text).takeIf { it.toString().equals(text, ignoreCase = true) }
    } catch (_: IllegalArgumentException) {
        null
    }

    /** The UUID an offline-mode server gives a player with this name. */
    private fun offlineId(name: String): UUID =
        UUID.nameUUIDFromBytes("OfflinePlayer:$name".toByteArray(StandardCharsets.UTF_8))

    private companion object {
        const val LOAD_WAIT_MS = 120_000L
        const val MAX_LOOKUPS = 50
    }
}
