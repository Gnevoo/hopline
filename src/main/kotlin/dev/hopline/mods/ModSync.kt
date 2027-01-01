// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mods

import net.minecraft.client.gui.screens.Screen
import java.io.IOException

/**
 * What mods built on Hopline call about mod downloads. This version downloads and installs nothing: it never has a mod to
 * offer, and says that Modrinth was not asked.
 */
object ModSync {
    @JvmStatic
    fun missing(@Suppress("UNUSED_PARAMETER") list: SharedModList): List<ModChange> = emptyList()

    @JvmStatic
    fun onModrinth(@Suppress("UNUSED_PARAMETER") mods: List<SharedMod>): Set<String> =
        throw IOException("This version of Hopline does not look for mods on Modrinth")

    /** Never reached by who asks [missing] first. Kept so that those mods still compile and load. */
    @Suppress("UNUSED_PARAMETER")
    @JvmStatic
    fun screen(from: String, wanted: List<ModChange>, source: ModSource?, onBack: () -> Unit, onSkip: (() -> Unit)?): Screen =
        throw UnsupportedOperationException("This version of Hopline does not install mods")
}
