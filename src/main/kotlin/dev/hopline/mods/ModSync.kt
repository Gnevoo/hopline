// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mods

import java.io.IOException

/**
 * What PermaLAN 1.3.12 calls about mod downloads. This version downloads and installs nothing: it never has a mod to
 * offer, and says that Modrinth was not asked.
 */
object ModSync {
    @JvmStatic
    fun missing(@Suppress("UNUSED_PARAMETER") list: SharedModList): List<ModChange> = emptyList()

    @JvmStatic
    fun onModrinth(@Suppress("UNUSED_PARAMETER") mods: List<SharedMod>): Set<String> =
        throw IOException("This version of Hopline does not look for mods on Modrinth")
}
