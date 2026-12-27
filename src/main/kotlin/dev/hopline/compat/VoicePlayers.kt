// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.compat

import dev.hopline.p2p.VoiceMod
import net.minecraft.server.level.ServerPlayer

/** What Simple Voice Chat's plugin needs to know about Minecraft players. */
object VoicePlayers {
    /** The voice address to give [player] (a Minecraft server player) when the voice server had to move, or null. */
    @JvmStatic
    fun voiceHost(player: Any?): String? {
        val connection = (player as? ServerPlayer)?.connection ?: return null
        //? if >=1.19.4 {
        val remote = connection.remoteAddress
        //?} else
        /*val remote = connection.connection.remoteAddress*/
        return VoiceMod.SVC.hostPort.voiceHostFor(remote)
    }
}
