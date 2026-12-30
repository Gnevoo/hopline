// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.client

import dev.hopline.client.settings.HoplineSettings
import dev.hopline.compat.chatMessage
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component

/**
 * `/hopline` where the loader has no client commands, or does not run the clicked ones: it is read from what the
 * player sends or clicks.
 */
object TypedCommands {
    /** Runs [message] if it is `/hopline`; false means it is not and has to be sent. */
    @JvmStatic
    fun run(message: String): Boolean {
        val words = message.trim().split(Regex("\\s+"))
        if (words[0] != "/hopline") return false
        val mc = Minecraft.getInstance()
        // Next tick: after the chat screen has closed, or it would close the new screen.
        when {
            words.size == 2 && words[1] == "invite" -> HoplineClient.openNextTick { HoplineClient.invite(mc) }
            words.size == 2 && words[1] == "settings" -> HoplineClient.openNextTick { HoplineSettings.open(null) }
            words.size == 4 && words[1] == "hint" && words[2] == "off" -> RouteHints.turnOff(mc, words[3])
            else -> mc.chatMessage(Component.literal("/hopline invite | settings | hint off <type>"))
        }
        return true
    }
}
