// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.client.ui

import dev.hopline.client.HoplineClient
import dev.hopline.client.settings.HoplineSettings
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

/**
 * The buttons Hopline adds to vanilla's screens. They are made here and not in the mixins because a mixin that
 * mentions Hopline's own Button makes Forge 1.14 load it too early (see DECISIONS.md).
 */
object MenuButtons {
    /** "Invite friends", in the pause menu. */
    @JvmStatic
    fun invite(mc: Minecraft): AbstractWidget =
        Button.builder(Component.translatable("hopline.invite.button")) { HoplineClient.invite(mc) }
            .bounds(5, 5, 110, 20)
            .tooltip(Tooltip.create(Component.translatable("hopline.invite.button_tooltip")))
            .build()

    /** The gear in the server list. */
    @JvmStatic
    fun settings(screen: Screen): AbstractWidget =
        Button.builder(Component.literal("\u2699")) { HoplineSettings.open(screen) }
            .bounds(screen.width - 24, 4, 20, 20)
            .tooltip(Tooltip.create(Component.translatable("hopline.settings.title")))
            .build()
}
