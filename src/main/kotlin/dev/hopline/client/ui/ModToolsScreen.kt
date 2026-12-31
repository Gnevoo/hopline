// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.client.ui

import dev.hopline.Hopline
import dev.hopline.compat.openFolder
import dev.hopline.compat.show
import dev.hopline.mods.InstalledMods
import dev.hopline.mods.ModSync
import dev.hopline.mods.ModpackExport
import dev.hopline.mods.ModrinthFiles
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

/** This game's mods: pack them for a friend, and undo or cancel what a world's mods changed. */
internal class ModToolsScreen(private val parent: Screen?) : HoplineScreen(Component.translatable("hopline.mods.tools")) {
    private var status: Pair<Component, Int>? = null
    private var exporting = false

    override fun init() {
        val x = width / 2 - WIDTH / 2
        var y = height / 2 - 10
        fun button(key: String, active: Boolean, press: () -> Unit) {
            addRenderableWidget(
                Button.builder(Component.translatable(key)) { press() }.bounds(x, y, WIDTH, HoplineUi.BUTTON_HEIGHT)
                    .tooltip(Tooltip.create(Component.translatable("$key.tooltip"))).build(),
            ).active = active
            y += HoplineUi.BUTTON_HEIGHT + 4
        }
        button("hopline.mods.export", !exporting, ::export)
        if (ModSync.changes.pending() != null) {
            button("hopline.mods.cancel_pending", true) {
                ModSync.changes.cancelPending()
                say("hopline.mods.cancelled", GOOD)
            }
        } else {
            button("hopline.mods.undo", ModSync.changes.undoable() != null) {
                if (ModSync.changes.queueUndo()) say("hopline.mods.undo_ready", GOOD) else say("hopline.mods.undo_nothing", AMBER)
            }
        }
        if (ModSync.changes.toDelete().isNotEmpty()) button("hopline.mods.delete.open", true) { ModSync.openToDelete() }
        addRenderableWidget(
            Button.builder(Component.translatable("gui.done")) { onClose() }.bounds(width / 2 - 75, height - 28, 150, HoplineUi.BUTTON_HEIGHT).build(),
        )
    }

    private fun say(key: String, color: Int, vararg args: Any) {
        status = Component.translatable(key, *args) to color
        rebuildWidgets()
    }

    private fun export() {
        exporting = true
        say("hopline.mods.exporting", MUTED)
        Thread({
            val folder = InstalledMods.gameDir().resolve("hopline/modpacks")
            val result = runCatching {
                val jars = InstalledMods.jars().associateBy { it.file.fileName.toString() }
                val list = InstalledMods.list(jars.values.toList())
                val name = "Minecraft ${list.minecraft} (${list.loader})"
                ModpackExport.write(folder.resolve("mods-${list.minecraft}-${list.loader}.mrpack"), name, list, { jars.getValue(it.file).file }, ModrinthFiles())
            }
            Minecraft.getInstance().execute {
                exporting = false
                result.onSuccess {
                    say(if (it.inside == 0) "hopline.mods.exported" else "hopline.mods.exported_inside", GOOD, it.linked + it.inside, it.inside)
                    openFolder(folder.toFile())
                }.onFailure {
                    Hopline.LOG.warn("Could not export the mods: {}", it.toString())
                    say("hopline.mods.export_failed", ERROR)
                }
            }
        }, "Hopline-Modpack").apply { isDaemon = true }.start()
    }

    override fun render(guiGraphics: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
        super.render(guiGraphics, mouseX, mouseY, partialTick)
        guiGraphics.drawCenteredString(font, title, width / 2, 12, TEXT)
        val change = ModSync.changes.pending() ?: ModSync.changes.undoable()
        val waiting = ModSync.changes.pending() != null
        var y = 30
        val lines = listOfNotNull(
            change?.let {
                val key = if (waiting) "hopline.mods.waiting" else "hopline.mods.last_change"
                Component.translatable(key, it.from, it.added.size, it.removed.size) to MUTED
            },
            status,
            ModSync.changes.toDelete().takeIf { it.isNotEmpty() }?.let { files ->
                val names = files.take(SHOWN_FILES).joinToString(", ") { it.fileName.toString() } + if (files.size > SHOWN_FILES) "…" else ""
                Component.translatable("hopline.mods.delete.left", files.size, names) to HoplineUi.ORANGE
            },
        )
        for ((text, color) in lines) {
            for (line in font.wrapLines(text, (width - 40).coerceAtMost(340))) {
                guiGraphics.drawString(font, line, width / 2 - font.width(line) / 2, y, color, false)
                y += 10
            }
            y += 4
        }
    }

    override fun onClose() {
        Minecraft.getInstance().show(parent)
    }

    private companion object {
        const val WIDTH = 220
        const val SHOWN_FILES = 3
    }
}
