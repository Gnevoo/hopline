// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mc

import dev.hopline.compat.translationKey
import io.netty.handler.timeout.ReadTimeoutHandler
import net.minecraft.network.NetworkManager
import java.util.UUID
import java.util.concurrent.TimeUnit

/** 1.7.10 has no keep-alive check: a connection closes when nothing at all arrives for a while. */
object ReadTimeouts {
    /** Forge's own on a host; a client has 20 seconds. */
    private val VANILLA_MILLIS = cpw.mods.fml.common.network.internal.FMLNetworkHandler.READ_TIMEOUT * 1000L

    /** Gives [connection] at least [millis] of silence. */
    @JvmStatic
    fun extend(connection: NetworkManager, millis: Long) {
        val pipeline = connection.channel()?.pipeline() ?: return
        if (millis < VANILLA_MILLIS || pipeline.get("timeout") !is ReadTimeoutHandler) return
        pipeline.replace("timeout", "timeout", ReadTimeoutHandler(millis, TimeUnit.MILLISECONDS))
    }
}

object DisconnectReasons {
    /** 1.7.10 sends these in English only; newer versions as texts to translate, whose keys Hopline looks at. */
    private val PLAIN = mapOf(
        "Server closed" to "multiplayer.disconnect.server_shutdown",
        "You are not white-listed on this server!" to "multiplayer.disconnect.not_whitelisted",
    )

    @JvmStatic
    fun key(reason: Component?): String? = translationKey(reason) ?: PLAIN[reason?.unformattedText]
}

/** The id this player has in the world they are in: the host decides it. */
object OwnId {
    @Volatile
    private var id: UUID? = null

    @JvmStatic
    fun set(given: UUID?) {
        id = given
    }

    @JvmStatic
    fun orElse(own: UUID): UUID = id ?: own
}
