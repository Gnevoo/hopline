// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.client

import dev.hopline.HookRegistration
import dev.hopline.Hopline
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Player heads in the Tab list. Minecraft hides them when the connection is not encrypted, as in every world
 * open to non-premium players, but there Hopline sends everyone's skin and the heads are right.
 */
object TabHeads {
    private val worlds = CopyOnWriteArrayList<() -> Boolean>()

    @Volatile
    private var joinedByInvite = false

    /** A mod that joins worlds its own way (e.g. PermaLAN) says here when the current one syncs skins. Asked every frame. */
    @JvmStatic
    fun register(syncsSkins: () -> Boolean): HookRegistration {
        worlds.add(syncsSkins)
        return HookRegistration { worlds.remove(syncsSkins) }
    }

    /** Called every client tick, before [HoplineClient] forgets that the last join was an invite. */
    internal fun tick(inWorld: Boolean, lastJoinWasInvite: Boolean) {
        if (!inWorld) joinedByInvite = false else if (lastJoinWasInvite) joinedByInvite = true
    }

    /** Called from PlayerTabOverlayMixin with what Minecraft decided. */
    @JvmStatic
    fun shown(vanilla: Boolean): Boolean = vanilla || joinedByInvite || worlds.any { world ->
        try {
            world()
        } catch (e: Throwable) {
            Hopline.LOG.warn("Hopline hook failed: {}", e.toString())
            false
        }
    }
}
