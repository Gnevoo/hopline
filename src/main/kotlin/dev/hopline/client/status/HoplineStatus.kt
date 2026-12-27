// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.client.status

import dev.hopline.client.ui.HoplineStatusScreen
import dev.hopline.compat.show
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen

/** Opens Hopline's world status screen (the same one "Invite friends" opens). Call on the client thread. */
object HoplineStatus {
    @JvmStatic
    fun open(parent: Screen?) {
        Minecraft.getInstance().show(HoplineStatusScreen(parent))
    }
}
