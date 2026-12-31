// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mods

import dev.hopline.update.Versions

/** One mod to add, or to change when [replaces] has the jars it takes the place of. */
data class ModChange(val mod: SharedMod, val replaces: List<InstalledJar>)

/** What separates this game from somebody's list. */
object ModDiff {
    /**
     * What this game needs to have the mods of [list]. Mods it has besides those are left alone. [loadedIds]: every mod
     * running, also the ones inside other jars.
     */
    fun changes(list: SharedModList, installed: List<InstalledJar>, loadedIds: Set<String>): List<ModChange> {
        val changes = ArrayList<ModChange>()
        val used = HashSet<InstalledJar>()
        for (mod in list.mods) {
            if (mod.id in KnownMods.OWN) continue
            val same = installed.filter { it.id in mod.ids || mod.id in it.ids }
            if (same.isEmpty()) {
                // A library inside another mod's jar is enough.
                if (!(mod.library && mod.id in loadedIds)) changes.add(ModChange(mod, emptyList()))
                continue
            }
            if (same.any { it.version == mod.version }) continue
            if (mod.library && same.any { newerOrSame(it.version, mod.version) }) continue
            val replaced = same.filter { it.id !in KnownMods.OWN && used.add(it) }
            if (replaced.isNotEmpty()) changes.add(ModChange(mod, replaced))
        }
        return changes
    }

    /** The same, for this game right now. Empty when [list] is for another Minecraft or loader: its files would not work here. */
    fun forThisGame(list: SharedModList): List<ModChange> =
        if (!fitsThisGame(list)) emptyList() else changes(list, InstalledMods.jars(), InstalledMods.loadedIds())

    fun fitsThisGame(list: SharedModList): Boolean =
        list.loader == InstalledMods.loader && list.minecraft == dev.hopline.compat.mcVersionName()

    private fun newerOrSame(mine: String, theirs: String): Boolean =
        Versions.parse(mine) != null && Versions.parse(theirs) != null && !Versions.isNewer(theirs, mine)
}

/**
 * Where another mod can get the files Modrinth does not have, such as the cloud its worlds are in. Hopline itself only
 * downloads from Modrinth. Called off the render thread.
 */
interface ModSource {
    fun has(mod: SharedMod): Boolean

    /** The file of [mod]. Hopline checks what comes out: nothing with another hash is kept. */
    fun open(mod: SharedMod): java.io.InputStream
}

enum class ModOrigin {
    /** Modrinth has this very file. */
    MODRINTH,

    /** Only the [ModSource] has it: nobody has looked at it. */
    SOURCE,

    /** Nowhere to get it from: the player has to ask for it. */
    NONE,
}

data class PlannedMod(val change: ModChange, val origin: ModOrigin, internal val url: String? = null)
