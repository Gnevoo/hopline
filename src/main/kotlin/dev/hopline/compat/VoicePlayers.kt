package dev.hopline.compat

import dev.hopline.p2p.VoiceMod
import net.minecraft.server.level.ServerPlayer

/** What Simple Voice Chat's plugin needs to know about Minecraft players. */
object VoicePlayers {
    /** The voice address to give [player] (a Minecraft server player) when the voice server had to move, or null. */
    @JvmStatic
    fun voiceHost(player: Any?): String? {
        val connection = (player as? ServerPlayer)?.connection ?: return null
        return VoiceMod.SVC.hostPort.voiceHostFor(connection.remoteAddress)
    }
}
