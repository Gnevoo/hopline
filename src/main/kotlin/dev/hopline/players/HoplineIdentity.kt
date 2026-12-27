// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.players

import dev.hopline.Hopline
import dev.hopline.compat.nameOrNull
import com.mojang.authlib.GameProfile
import dev.hopline.compat.offlineUuid
import dev.hopline.compat.singleplayerId
import dev.hopline.skins.SkinFetcher
import net.minecraft.client.Minecraft
import net.minecraft.server.MinecraftServer
import net.minecraft.world.level.storage.LevelResource

object HoplineIdentity {
    private const val LOAD_WAIT_MS = 15_000L
    private const val LATE_REGISTER_WAIT_MS = 120_000L

    private val lock = Any()

    @Volatile
    private var activeLevelId: String? = null

    @Volatile
    private var activeRegistryRef: IdentityRegistry? = null

    private var knownPlayersRef: KnownPlayers? = null

    @JvmStatic
    fun activate(levelId: String, registry: IdentityRegistry) {
        val previous: IdentityRegistry?
        synchronized(lock) {
            previous = activeRegistryRef
            activeLevelId = levelId
            activeRegistryRef = registry
        }
        if (previous != null && previous !== registry) {
            previous.close()
        }
        // World already open: import now, before any friend joins. Otherwise the host's own login does it.
        try {
            val server = Minecraft.getInstance().singleplayerServer
            if (server != null && dev.hopline.compat.levelIdOf(server) == levelId) knownPlayers(server, registry)
        } catch (t: Throwable) {
            Hopline.LOG.warn("Could not import the earlier players of '{}': {}", levelId, t.toString())
        }
    }

    @JvmStatic
    fun deactivate() {
        val previous: IdentityRegistry?
        synchronized(lock) {
            previous = activeRegistryRef
            activeLevelId = null
            activeRegistryRef = null
            knownPlayersRef = null
        }
        previous?.close()
    }

    @JvmStatic
    fun activeRegistry(): IdentityRegistry? = synchronized(lock) { activeRegistryRef }

    @JvmStatic
    fun isPremium(server: MinecraftServer, profile: GameProfile): Boolean {
        val name = profile.nameOrNull ?: return false
        val offlineId = offlineUuid(name)
        if (profile.id == offlineId) return false
        return server.usesAuthentication() || singleplayerId(server) == profile.id
    }

    @JvmStatic
    fun remap(server: MinecraftServer, profile: GameProfile): GameProfile {
        return try {
            val (expectedLevelId, registry) = synchronized(lock) {
                activeLevelId to activeRegistryRef
            }
            if (expectedLevelId == null || registry == null) {
                return profile
            }
            val levelId = dev.hopline.compat.levelIdOf(server) ?: return profile
            if (levelId != expectedLevelId) {
                return profile
            }
            if (profile.name.isNullOrBlank()) {
                return profile
            }
            if (!registry.awaitLoaded(LOAD_WAIT_MS)) {
                Hopline.LOG.warn(
                    "Identity registry for '{}' not loaded within {} ms; using incoming profile for {}",
                    levelId,
                    LOAD_WAIT_MS,
                    profile.name,
                )
                registerLate(registry, profile, isPremium(server, profile))
                return profile
            }
            knownPlayers(server, registry).importNamed()
            registry.resolve(profile, isPremium(server, profile))
        } catch (t: Throwable) {
            Hopline.LOG.warn("Identity remap failed for '{}': {}", profile.name, t.message)
            profile
        }
    }

    /** The importer of [registry]'s world, started the first time it is asked for. */
    private fun knownPlayers(server: MinecraftServer, registry: IdentityRegistry): KnownPlayers = synchronized(lock) {
        knownPlayersRef?.takeIf { it.registry === registry } ?: KnownPlayers(
            server.getWorldPath(LevelResource.PLAYER_DATA_DIR),
            Minecraft.getInstance().gameDirectory.toPath().resolve("usercache.json"),
            registry,
            SkinFetcher()::nameOf,
        ).also {
            knownPlayersRef = it
            it.start()
        }
    }

    /** Registers a profile that logged in before the registry loaded, so the next login maps to the same UUID. */
    private fun registerLate(registry: IdentityRegistry, profile: GameProfile, premium: Boolean) {
        val t = Thread({
            try {
                if (!registry.awaitLoaded(LATE_REGISTER_WAIT_MS)) return@Thread
                val canonical = registry.resolve(profile, premium)
                if (canonical.id != profile.id) {
                    Hopline.LOG.warn("{} joined with {} before identities loaded; registry says {}", profile.name, profile.id, canonical.id)
                } else {
                    Hopline.LOG.info("Registered {} in identity registry after late load", profile.name)
                }
            } catch (t: Throwable) {
                Hopline.LOG.warn("Late identity registration failed for '{}': {}", profile.name, t.message)
            }
        }, "Hopline-IdentityLate")
        t.isDaemon = true
        t.start()
    }
}
