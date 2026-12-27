// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.players

import dev.hopline.HookRegistration
import dev.hopline.Hopline
import net.minecraft.server.level.ServerPlayer
import java.util.concurrent.CopyOnWriteArrayList

data class AuthContext(val worldKey: String, val passwordsEnabled: Boolean)

/** What a player may do with `/skin`: nothing, change its own skin, or change anybody's. */
enum class SkinAccess { NONE, OWN, ALL }

/** Listener list shared by [PlayerHooks]; generic so unit tests need no Minecraft classes. */
internal object HookListeners {
    fun <T> register(listeners: MutableList<(T) -> Unit>, listener: (T) -> Unit): HookRegistration {
        listeners.add(listener)
        return HookRegistration { listeners.remove(listener) }
    }

    /** Runs every listener with [value]; one that throws is reported to [onError] and the others still run. */
    fun <T> forEach(listeners: List<(T) -> Unit>, value: T, onError: (Throwable) -> Unit) {
        for (l in listeners) {
            try {
                l(value)
            } catch (e: Throwable) {
                onError(e)
            }
        }
    }
}

object PlayerHooks {
    private val authProviders = CopyOnWriteArrayList<() -> AuthContext?>()
    private val joinedListeners = CopyOnWriteArrayList<(ServerPlayer) -> Unit>()
    private val skinAccessProviders = CopyOnWriteArrayList<(ServerPlayer) -> SkinAccess?>()

    /**
     * A mod that decides the auth domain of some worlds (e.g. PermaLAN: cloud id + its world settings).
     * Return null for worlds you do not handle. The most recently registered provider is asked first;
     * Hopline's own (its shared worlds) last.
     */
    @JvmStatic
    fun registerAuthContext(provider: () -> AuthContext?): HookRegistration {
        authProviders.add(0, provider)
        return HookRegistration { authProviders.remove(provider) }
    }

    /** Called on the server thread (login), may be called concurrently with registration. */
    @JvmStatic
    fun authContext(): AuthContext? {
        for (p in authProviders) {
            try {
                p()?.let { return it }
            } catch (e: Throwable) {
                Hopline.LOG.warn("Hopline hook failed: {}", e.toString())
            }
        }
        return HoplinePlayers.current()?.let { AuthContext(it.worldKey, it.policy.passwordsEnabled) }
    }

    /**
     * A mod with its own player permissions decides who may use `/skin` in its worlds. Return null for worlds or
     * players you do not decide about: the next provider is asked and, last, Hopline's own rule applies (the host
     * and operators change any skin, everyone else their own if the world allows it). The most recently registered
     * provider is asked first. A world with skins turned off refuses everybody before this is asked. Server thread.
     */
    @JvmStatic
    fun registerSkinAccess(provider: (ServerPlayer) -> SkinAccess?): HookRegistration {
        skinAccessProviders.add(0, provider)
        return HookRegistration { skinAccessProviders.remove(provider) }
    }

    /** What the registered providers say about [player], or null when none of them decides. */
    @JvmStatic
    fun skinAccess(player: ServerPlayer): SkinAccess? {
        for (p in skinAccessProviders) {
            try {
                p(player)?.let { return it }
            } catch (e: Throwable) {
                Hopline.LOG.warn("Hopline hook failed: {}", e.toString())
            }
        }
        return null
    }

    /** Called after a player joined the hosted world (server thread). Every listener runs; one that throws is logged. */
    @JvmStatic
    fun registerPlayerJoined(listener: (ServerPlayer) -> Unit): HookRegistration =
        HookListeners.register(joinedListeners, listener)

    @JvmStatic
    fun firePlayerJoined(player: ServerPlayer) =
        HookListeners.forEach(joinedListeners, player) { e ->
            Hopline.LOG.warn("Hopline hook failed: {}", e.toString())
        }
}
