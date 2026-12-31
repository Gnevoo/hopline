// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mods

import dev.hopline.Hopline
import dev.hopline.client.ui.ModSyncScreen
import dev.hopline.compat.TOAST_PERIODIC
import dev.hopline.compat.currentScreen
import dev.hopline.compat.longToast
import dev.hopline.compat.openFolder
import dev.hopline.util.writeUtf8
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.TitleScreen
import net.minecraft.network.chat.Component

/**
 * Getting the mods somebody else plays with. Whoever calls this answers for the list: Hopline checks that every file is
 * the announced one, not who announced it.
 */
object ModSync {
    internal val changes: ModChanges by lazy { ModChanges(InstalledMods.gameDir().resolve("hopline/mods"), { InstalledMods.folder() }, { ownJar }) }

    /** Hopline's jar in the mods folder; null when another mod carries it inside. */
    private val ownJar: java.nio.file.Path? by lazy { InstalledMods.jars().firstOrNull { "hopline" in it.ids }?.file }

    private var started = false
    private var told = false
    private var news: Pair<ModChanges.Outcome, ModChangeSet>? = null

    /** What this game lacks to play with the mods of [list]; empty when they are for another Minecraft or loader. */
    @JvmStatic
    fun missing(list: SharedModList): List<ModChange> = ModDiff.forThisGame(list)

    /** Which of [mods] Modrinth has, by SHA-512. Asks Modrinth: throws when it does not answer. Off the render thread. */
    @JvmStatic
    fun onModrinth(mods: List<SharedMod>): Set<String> = ModrinthFiles().find(mods.map { it.sha512 }).keys

    /**
     * The screen that shows [wanted] and installs them if the player agrees. [from]: the world they are for. [source]:
     * where to get what Modrinth does not have; the player is warned and has to turn those on. [onSkip] adds a button to
     * go on without them.
     */
    @JvmStatic
    fun screen(from: String, wanted: List<ModChange>, source: ModSource?, onBack: () -> Unit, onSkip: (() -> Unit)?): Screen =
        ModSyncScreen(from, wanted, source, onBack, onSkip)

    /** Opens the mods folder and a text with the files to delete there: the player reads it once the game is closed. */
    internal fun openToDelete() {
        val files = changes.toDelete()
        if (files.isEmpty()) return
        val note = InstalledMods.gameDir().resolve("hopline/mods/delete-these-files.txt")
        try {
            val intro = Component.translatable("hopline.mods.delete.note", InstalledMods.folder().toAbsolutePath().normalize().toString()).string
            writeUtf8(note, (listOf(intro, "") + files.map { it.fileName.toString() }).joinToString(System.lineSeparator()))
            openFolder(note.toFile())
        } catch (e: Exception) {
            Hopline.LOG.warn("Could not write {}: {}", note, e.toString())
        }
        openFolder(InstalledMods.folder().toFile())
    }

    /**
     * Every client tick: starts with the game and, once in the title screen, says how the last change went and, in every
     * game until it is done, that there are files left to delete.
     */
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
        if (told || mc.currentScreen !is TitleScreen) return
        told = true
        val left = changes.toDelete().size
        if (left > 0) {
            mc.longToast(TOAST_PERIODIC, Component.translatable("hopline.mods.toast.delete.title"), Component.translatable("hopline.mods.toast.delete", left))
        }
        val (outcome, change) = news ?: return
        news = null
        if (left > 0 && outcome != ModChanges.Outcome.FAILED) return
        val key = "hopline.mods.toast." + outcome.name.lowercase(java.util.Locale.ROOT)
        val count = change.added.size.coerceAtLeast(change.removed.size)
        mc.longToast(TOAST_PERIODIC, Component.translatable("$key.title"), Component.translatable(key, count, change.from))
    }
}
