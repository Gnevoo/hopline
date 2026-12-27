// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.client

import dev.hopline.client.ui.HoplineJoinScreen
import dev.hopline.compat.markPinged
import dev.hopline.compat.markUnreachable
import dev.hopline.compat.mcProtocolVersion
import dev.hopline.compat.mcVersionName
import dev.hopline.compat.show
import dev.hopline.invite.HopInviteCodec
import dev.hopline.invite.InviteScheme
import dev.hopline.util.Hashing
import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.multiplayer.ServerData
import net.minecraft.network.chat.Component
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException

/** Hopline's own `hop1:` invites. */
internal object HopScheme : InviteScheme {
    override val prefix: String = HopInviteCodec.PREFIX

    override fun nameOf(text: String): String? = HopInviteCodec.decode(text)?.name?.ifBlank { "Hopline" }

    override fun join(parent: Screen, data: ServerData) {
        val invite = HopInviteCodec.decode(data.ip)
        if (invite == null) {
            InviteFields.invalidToast()
            return
        }
        Minecraft.getInstance().show(HoplineJoinScreen(parent, invite))
    }

    /**
     * Asks the host, through its relay, whether it is online (cached 30 s); an invite without a relay
     * keeps the old "joinable" text. Never blocks the caller: the probe runs on a small daemon pool.
     */
    override fun ping(data: ServerData, onCompleted: Runnable?) {
        val invite = HopInviteCodec.decode(data.ip)
        if (invite == null) {
            Minecraft.getInstance().execute {
                data.showMotd(Component.translatable("hopline.serverlist.invalid").withStyle(ChatFormatting.RED))
                fill(data)
                data.ping = 0L
                markPinged(data)
                onCompleted?.run()
            }
            return
        }
        val key = Hashing.sha256Hex(data.ip)
        try {
            presenceExecutor.execute {
                var result: PresenceResult = PresenceResult.Unknown
                try {
                    result = presenceCache.get(key) { PresenceProbe.probe(invite) }
                } catch (_: Exception) {
                    result = PresenceResult.Offline
                } finally {
                    val view = presenceView(result)
                    Minecraft.getInstance().execute {
                        try {
                            data.showMotd(Component.translatable(view.motdKey).withStyle(view.motdColor))
                            fill(data)
                            data.ping = view.ping
                            if (view.reachable) markPinged(data) else markUnreachable(data)
                        } finally {
                            onCompleted?.run()
                        }
                    }
                }
            }
        } catch (_: RejectedExecutionException) {
            Minecraft.getInstance().execute { onCompleted?.run() }
        }
    }

    private fun ServerData.showMotd(text: Component) {
        //? if >=1.16 || <1.13 {
        motd = text
        //?} else
        /*motd = text.coloredString*/
    }

    private fun fill(data: ServerData) {
        //? if >=1.16 {
        data.status = Component.literal("Hopline")
        data.playerList = emptyList()
        data.version = Component.literal(mcVersionName())
        data.protocol = mcProtocolVersion()
        //?} else if >=1.13 {
        /*data.status = "Hopline"
        data.playerList = ""
        data.version = mcVersionName()
        data.protocol = mcProtocolVersion()
        *///?} else {
        /*data.status = Component.literal("Hopline")
        data.playerList = ""
        data.gameVersion = mcVersionName()
        data.version = mcProtocolVersion()
        *///?}
    }

    private val presenceCache = PresenceCache()
    private val presenceExecutor = Executors.newFixedThreadPool(2) { r ->
        Thread(r, "hopline-presence").apply { isDaemon = true }
    }
}
