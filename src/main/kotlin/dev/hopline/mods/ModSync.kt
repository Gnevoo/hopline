// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mods

import dev.hopline.Hopline
import dev.hopline.client.ui.ModSyncScreen
import dev.hopline.compat.TOAST_PERIODIC
import dev.hopline.compat.currentScreen
import dev.hopline.compat.longToast
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.TitleScreen
import net.minecraft.network.chat.Component

/**
 * Getting the mods somebody else plays with. Whoever calls this answers for the list: Hopline checks that every file is
 * the announced one, not who announced it.
 */
object ModSync {
    internal val changes: ModChanges by lazy { ModChanges(InstalledMods.gameDir().resolve("hopline/mods"), { InstalledMods.folder() }) }

    private var started = false
    private var news: Pair<ModChanges.Outcome, ModChangeSet>? = null

    /** What this game lacks to play with the mods of [list]; empty when they are for another Minecraft or loader. */
    @JvmStatic
    fun missing(list: SharedModList): List<ModChange> = ModDiff.forThisGame(list)

    /** Which of [mods] Modrinth has, by SHA-512. Asks Modrinth: throws when it does not answer. Off the render thread. */
    @JvmStatic
    fun onModrinth(mods: List<SharedMod>): Set<String> = ModrinthFiles().find(mods.map { it.sha512 }).keys

    /**
     * The screen that shows [wanted] and installs them if the player agrees. [from]: the world they are for. [source]:
     * where to get what Modrinth does not have. [onSkip] adds a button to go on without them.
     */
    @JvmStatic
    fun screen(from: String, wanted: List<ModChange>, source: ModSource?, onBack: () -> Unit, onSkip: (() -> Unit)?): Screen =
        ModSyncScreen(from, wanted, source, onBack, onSkip)

    /** Every client tick: starts with the game and, once in the title screen, says how the last change went. */
    internal fun tick(mc: Minecraft) {
        if (!started) {
            started = true
            try {
                news = changes.settle()
                changes.watchGame()
            } catch (e: Exception) {
                Hopline.LOG.warn("Mod changes are not available: {}", e.toString())
            }
        }
        val (outcome, change) = news ?: return
        if (mc.currentScreen !is TitleScreen) return
        news = null
        val key = "hopline.mods.toast." + outcome.name.lowercase(java.util.Locale.ROOT)
        val count = change.added.size.coerceAtLeast(change.removed.size)
        mc.longToast(TOAST_PERIODIC, Component.translatable("$key.title"), Component.translatable(key, count, change.from))
    }
}
