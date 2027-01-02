// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mods

import dev.hopline.compat.registeredNamespaces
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

    /**
     * The mods of [wanted] without which the host's game will not let this one in. Empty too when the host does not say
     * (Hopline up to 1.3.5). [registered]: a mod inside another mod's jar is there although its own file is not.
     */
    internal fun neededToJoin(wanted: List<ModChange>, registered: () -> Set<String> = ::registeredNamespaces): List<SharedMod> {
        val missing = wanted.filter { it.mod.needed && it.replaces.isEmpty() }.map { it.mod }
        if (missing.isEmpty()) return missing
        val here = registered()
        return missing.filter { mod -> mod.ids.none(here::contains) }
    }

    fun fitsThisGame(list: SharedModList): Boolean =
        list.loader == InstalledMods.loader && list.minecraft == dev.hopline.compat.mcVersionName()

    private fun newerOrSame(mine: String, theirs: String): Boolean =
        Versions.parse(mine) != null && Versions.parse(theirs) != null && !Versions.isNewer(theirs, mine)
}

/**
 * Where another mod keeps files Modrinth does not have. Nothing reads from it: Hopline only downloads from Modrinth. It is
 * here for the mods that implement it.
 */
interface ModSource {
    fun has(mod: SharedMod): Boolean

    fun open(mod: SharedMod): java.io.InputStream
}

enum class ModOrigin {
    /** Modrinth has this very file. */
    MODRINTH,

    /** The host gives it through another mod (`dev.hopline.api.sync`): nobody else has checked it. */
    HOST,

    /** Nowhere to get it from: the player has to ask for it. */
    NONE,
}

data class PlannedMod(val change: ModChange, val origin: ModOrigin, internal val url: String? = null, internal val source: dev.hopline.api.sync.ModFileSource? = null)
