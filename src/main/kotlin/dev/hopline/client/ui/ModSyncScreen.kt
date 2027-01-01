// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.client.ui

import dev.hopline.Hopline
import dev.hopline.compat.closeGame
import dev.hopline.compat.mcVersionName
import dev.hopline.compat.openLink
import dev.hopline.mods.CancelledDownload
import dev.hopline.mods.HandDownloads
import dev.hopline.mods.ModChange
import dev.hopline.mods.ModDownloads
import dev.hopline.mods.ModOrigin
import dev.hopline.mods.ModSync
import dev.hopline.mods.ModrinthFiles
import dev.hopline.mods.PlannedMod
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.network.chat.Component

/**
 * What would be installed to play in a world, before anything is downloaded: each mod, its size and whether Modrinth
 * has that very file. What it does not have, the player looks for on CurseForge with the browser, and it is recognised once
 * it is in the downloads folder. Where the old jars cannot be replaced while the game runs, it
 * ends with the files the player has to delete.
 */
internal class ModSyncScreen(
    private val from: String,
    private val wanted: List<ModChange>,
    private val onBack: () -> Unit,
    private val onSkip: (() -> Unit)?,
) : HoplineScreen(Component.translatable("hopline.mods.title")) {
    private enum class Step { LOOKING, UNREACHABLE, REVIEW, DOWNLOADING, FAILED, READY }

    private var step = Step.LOOKING
    private var plan: List<PlannedMod> = emptyList()
    private var page = 0
    private var pageRows = 1
    private var toDelete: List<String> = emptyList()
    private var listTop = 0
    private var started = false
    private val byHand = HandDownloads()

    /** The downloads folder is looked at only after the player has gone to look for a mod from here. */
    private var watching = false
    private var ticks = 0
    private var searching = false

    @Volatile
    private var cancelled = false

    @Volatile
    private var downloaded = 0L

    private val chosen: List<PlannedMod>
        get() = plan.filter { it.origin != ModOrigin.NONE }

    override fun init() {
        if (!started) {
            started = true
            look()
        }
        listTop = TOP + font.lineHeight + 4 + notes().sumOf { font.wrapLines(it.first, column()).size } * LINE + 4
        val buttonsY = height - 28
        val hasPages: Boolean
        if (step == Step.REVIEW) {
            val listBottom = buttonsY - 26
            pageRows = ((listBottom - listTop) / ROW).coerceAtLeast(1)
            page = page.coerceIn(0, lastPage())
            hasPages = lastPage() > 0
            if (hasPages) {
                val x = width / 2 + column() / 2
                addRenderableWidget(Button.builder(Component.literal("<")) { turn(-1) }.bounds(x - 44, listBottom + 2, 20, 20).build()).active = page > 0
                addRenderableWidget(Button.builder(Component.literal(">")) { turn(1) }.bounds(x - 20, listBottom + 2, 20, 20).build()).active = page < lastPage()
            }
        }
        if (step == Step.REVIEW) {
            for ((row, planned) in shown().withIndex()) {
                if (planned.origin != ModOrigin.NONE) continue
                addRenderableWidget(
                    Button.builder(Component.literal("CurseForge")) { lookFor(planned) }
                        .bounds(width / 2 + column() / 2 - SEARCH_WIDTH - 1, listTop + row * ROW + 1, SEARCH_WIDTH, 20)
                        .tooltip(Tooltip.create(Component.translatable("hopline.mods.search.tooltip", planned.change.mod.file))).build(),
                )
            }
        }
        val buttons = ArrayList<Pair<Component, () -> Unit>>()
        when (step) {
            Step.REVIEW -> if (chosen.isNotEmpty()) buttons.add(Component.translatable("hopline.mods.install", chosen.size) to ::download)
            Step.UNREACHABLE -> buttons.add(Component.translatable("hopline.mods.retry") to ::look)
            Step.FAILED -> buttons.add(Component.translatable("hopline.mods.retry") to ::download)
            Step.READY -> {
                if (toDelete.isNotEmpty()) buttons.add(Component.translatable("hopline.mods.delete.open") to ModSync::openToDelete)
                buttons.add(Component.translatable("hopline.mods.close_game") to { closeGame(Minecraft.getInstance()) })
            }
            Step.LOOKING, Step.DOWNLOADING -> Unit
        }
        if (onSkip != null && step != Step.DOWNLOADING && step != Step.READY) buttons.add(Component.translatable("hopline.mods.skip") to onSkip)
        val back = when (step) {
            Step.READY -> "hopline.mods.later"
            Step.DOWNLOADING -> "gui.cancel"
            else -> "gui.back"
        }
        buttons.add(Component.translatable(back) to ::onClose)
        val each = ((column() - GAP * (buttons.size - 1)) / buttons.size).coerceAtMost(150)
        var x = (width - each * buttons.size - GAP * (buttons.size - 1)) / 2
        for ((label, press) in buttons) {
            addRenderableWidget(Button.builder(label) { press() }.bounds(x, buttonsY, each, HoplineUi.BUTTON_HEIGHT).build())
            x += each + GAP
        }
    }

    private fun column(): Int = COLUMN.coerceAtMost(width - 30)

    private fun lastPage(): Int = (plan.size - 1).coerceAtLeast(0) / pageRows

    private fun shown(): List<PlannedMod> = plan.drop(page * pageRows).take(pageRows)

    private fun lookFor(planned: PlannedMod) {
        watching = true
        openLink(HandDownloads.searchPage(planned.change.mod, mcVersionName()))
    }

    override fun tick() {
        super.tick()
        if (!watching || searching || step != Step.REVIEW || ++ticks % TICKS_PER_LOOK != 0) return
        val missing = plan.filter { it.origin == ModOrigin.NONE }.map { it.change.mod }
        if (missing.isEmpty()) return
        searching = true
        later({ byHand.find(missing) }) { result ->
            searching = false
            val files = result.getOrNull().orEmpty()
            if (files.isEmpty() || step != Step.REVIEW) return@later
            plan = plan.map { mod ->
                val file = files[mod.change.mod.sha512]
                if (mod.origin == ModOrigin.NONE && file != null) mod.copy(origin = ModOrigin.PLAYER, file = file) else mod
            }
            rebuildWidgets()
        }
    }

    private fun turn(by: Int) {
        page = (page + by).coerceIn(0, lastPage())
        rebuildWidgets()
    }

    private fun go(next: Step) {
        step = next
        rebuildWidgets()
    }

    /** Runs [work] off the render thread and then [done] on it, unless the screen was left. */
    private fun <T> later(work: () -> T, done: (Result<T>) -> Unit) {
        Thread({
            val result = runCatching(work)
            Minecraft.getInstance().execute { if (!cancelled) done(result) }
        }, "Hopline-Mod-Sync").apply { isDaemon = true }.start()
    }

    private fun downloads() = ModDownloads(ModrinthFiles(), ModSync.changes)

    private fun look() {
        step = Step.LOOKING
        if (started && width > 0) rebuildWidgets()
        later({ downloads().plan(wanted) }) { result ->
            result.onSuccess {
                plan = it.sortedWith(compareBy({ it.origin }, { it.change.mod.name.lowercase() }))
                go(Step.REVIEW)
            }.onFailure {
                Hopline.LOG.warn("Could not look for the mods: {}", it.toString())
                go(Step.UNREACHABLE)
            }
        }
    }

    private fun download() {
        val mods = chosen
        downloaded = 0
        go(Step.DOWNLOADING)
        later({ downloads().fetch(mods, from, { cancelled }) { downloaded = it } }) { result ->
            result.onSuccess {
                toDelete = ModSync.changes.toDelete().map { it.fileName.toString() }
                go(Step.READY)
            }.onFailure {
                if (it !is CancelledDownload) Hopline.LOG.warn("Could not download the mods: {}", it.toString())
                go(Step.FAILED)
            }
        }
    }

    /** The lines under the title, with their colours. */
    private fun notes(): List<Pair<Component, Int>> = when (step) {
        Step.LOOKING -> listOf(Component.translatable("hopline.mods.looking") to MUTED)
        Step.UNREACHABLE -> listOf(Component.translatable("hopline.mods.unreachable") to ERROR)
        Step.REVIEW -> {
            val none = plan.count { it.origin == ModOrigin.NONE }
            listOfNotNull(
                Component.translatable("hopline.mods.review", from, chosen.size, size(chosen.sumOf { it.change.mod.size })) to MUTED,
                if (none > 0) Component.translatable("hopline.mods.unavailable", none) to AMBER else null,
            )
        }
        Step.DOWNLOADING -> listOf(Component.translatable("hopline.mods.downloading") to MUTED)
        Step.FAILED -> listOf(Component.translatable("hopline.mods.failed") to ERROR)
        Step.READY ->
            if (toDelete.isEmpty()) listOf(Component.translatable("hopline.mods.ready") to GOOD)
            else listOf(Component.translatable("hopline.mods.ready.delete", toDelete.size) to HoplineUi.ORANGE) + deleteLines()
    }

    /** One line per file to delete, as many as fit; the text file has them all. */
    private fun deleteLines(): List<Pair<Component, Int>> {
        val room = ((height - 28 - TOP - 70) / LINE).coerceAtLeast(1)
        val shown = if (toDelete.size <= room) toDelete else toDelete.take(room - 1)
        val rest = toDelete.size - shown.size
        return shown.map { Component.literal(font.ellipsize(it, column())) to TEXT } +
            (if (rest > 0) listOf(Component.translatable("hopline.mods.delete.more", rest) to MUTED) else emptyList())
    }

    override fun render(guiGraphics: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
        super.render(guiGraphics, mouseX, mouseY, partialTick)
        guiGraphics.drawCenteredString(font, title, width / 2, TOP, TEXT)
        var y = TOP + font.lineHeight + 4
        for ((text, color) in notes()) {
            for (line in font.wrapLines(text, column())) {
                guiGraphics.drawString(font, line, width / 2 - font.width(line) / 2, y, color, false)
                y += LINE
            }
        }
        when (step) {
            Step.REVIEW -> drawMods(guiGraphics)
            Step.DOWNLOADING -> drawProgress(guiGraphics)
            else -> Unit
        }
    }

    private fun drawMods(guiGraphics: GuiGraphics) {
        val left = width / 2 - column() / 2
        val right = left + column()
        for ((row, planned) in shown().withIndex()) {
            val y = listTop + row * ROW
            val mod = planned.change.mod
            val size = size(mod.size)
            guiGraphics.fill(left, y, right, y + ROW - 2, ROW_COLOR)
            if (planned.origin == ModOrigin.NONE) {
                val room = column() - SEARCH_WIDTH - 10
                guiGraphics.drawString(font, font.ellipsize("${mod.name} ${mod.version}", room), left + 4, y + 3, TEXT, false)
                guiGraphics.drawString(font, font.ellipsize(mod.file, room), left + 4, y + 13, AMBER, false)
                continue
            }
            guiGraphics.drawString(font, size, right - 4 - font.width(size), y + 3, MUTED, false)
            guiGraphics.drawString(font, font.ellipsize(mod.name, column() - font.width(size) - 14), left + 4, y + 3, TEXT, false)
            val (key, color) = when (planned.origin) {
                ModOrigin.MODRINTH -> "hopline.mods.origin.modrinth" to GOOD
                else -> "hopline.mods.origin.player" to GOOD
            }
            val origin = Component.translatable(key).string
            guiGraphics.drawString(font, origin, right - 4 - font.width(origin), y + 13, color, false)
            val old = planned.change.replaces.firstOrNull()?.version
            val version = if (old == null) mod.version else Component.translatable("hopline.mods.version_change", old, mod.version).string
            guiGraphics.drawString(font, font.ellipsize(version, column() - font.width(origin) - 14), left + 4, y + 13, MUTED, false)
        }
        if (lastPage() > 0) {
            val text = "${page + 1}/${lastPage() + 1}"
            guiGraphics.drawString(font, text, right - 50 - font.width(text), listTop + pageRows * ROW + 8, MUTED, false)
        }
    }

    private fun drawProgress(guiGraphics: GuiGraphics) {
        val total = chosen.sumOf { it.change.mod.size }.coerceAtLeast(1)
        val left = width / 2 - column() / 2
        val y = height / 2
        guiGraphics.fill(left, y, left + column(), y + 8, HoplineUi.PANEL_BORDER)
        guiGraphics.fill(left, y, left + (column() * downloaded.coerceAtMost(total) / total).toInt(), y + 8, GOOD)
        guiGraphics.drawCenteredString(font, "${size(downloaded)} / ${size(total)}", width / 2, y + 14, MUTED)
    }

    override fun onClose() {
        cancelled = true
        onBack()
    }

    companion object {
        private const val COLUMN = 340
        private const val TOP = 12
        private const val LINE = 10
        private const val ROW = 24
        private const val GAP = 6
        private const val SEARCH_WIDTH = 80
        private const val TICKS_PER_LOOK = 40
        private const val ROW_COLOR = 0x60000000

        fun size(bytes: Long): String =
            if (bytes < 1024 * 1024) "${(bytes + 1023) / 1024} KB" else String.format(java.util.Locale.ROOT, "%.1f MB", bytes / 1048576.0)
    }
}
