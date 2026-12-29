// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mods

/** One mod to add, or to change when [replaces] has the jars it takes the place of. */
data class ModChange(val mod: SharedMod, val replaces: List<InstalledJar>)

/** Where another mod keeps a file. Nothing in this version reads from it: it is here for the mods that implement it. */
interface ModSource {
    fun has(mod: SharedMod): Boolean

    fun open(mod: SharedMod): java.io.InputStream
}
