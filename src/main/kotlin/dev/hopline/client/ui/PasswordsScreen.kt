// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.client.ui

import dev.hopline.compat.show
import dev.hopline.players.HoplineIdentity
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

/**
 * The players with a password in the world open on this PC, each with a button to delete it. In pages rather
 * than a scrolling list, which Hopline does not have on Minecraft 1.12.2.
 */
internal class PasswordsScreen(private val parent: Screen?) :
    HoplineScreen(Component.translatable("hopline.passwords.title")) {
    private var page = 0
    private var names: List<String> = emptyList()
    private var shown: List<String> = emptyList()
    private var status: Component? = null

    override fun init() {
        names = HoplineIdentity.activeRegistry()?.snapshot()?.players?.values.orEmpty()
            .filter { it.pub != null }.map { it.name }.distinct().sortedBy { it.lowercase() }
        val rows = ((height - LIST_TOP - BOTTOM_SPACE) / ROW_HEIGHT).coerceAtLeast(1)
        val pages = PageMath.count(names.size, rows)
        page = page.coerceIn(0, pages - 1)
        shown = names.drop(page * rows).take(rows)
        val left = left()
        shown.forEachIndexed { i, name ->
            addRenderableWidget(
                Button.builder(Component.translatable("hopline.passwords.reset")) { confirmReset(name) }
                    .bounds(left + columnWidth() - RESET_WIDTH, LIST_TOP + i * ROW_HEIGHT, RESET_WIDTH, HoplineUi.BUTTON_HEIGHT)
                    .build(),
            )
        }
        val y = height - 26
        if (pages > 1) {
            addRenderableWidget(pageButton("<", width / 2 - DONE_WIDTH / 2 - ARROW_WIDTH - 4, y, page > 0, -1))
            addRenderableWidget(pageButton(">", width / 2 + DONE_WIDTH / 2 + 4, y, page < pages - 1, 1))
        }
        addRenderableWidget(
            Button.builder(Component.translatable("gui.done")) { onClose() }
                .bounds(width / 2 - DONE_WIDTH / 2, y, DONE_WIDTH, HoplineUi.BUTTON_HEIGHT).build(),
        )
    }

    private fun pageButton(label: String, x: Int, y: Int, enabled: Boolean, step: Int): Button {
        val button = Button.builder(Component.literal(label)) {
            page += step
            rebuildWidgets()
        }.bounds(x, y, ARROW_WIDTH, HoplineUi.BUTTON_HEIGHT).build()
        button.active = enabled
        return button
    }

    private fun columnWidth(): Int = minOf(COLUMN_WIDTH, width - 20)

    private fun left(): Int = (width - columnWidth()) / 2

    private fun confirmReset(name: String) {
        val mc = Minecraft.getInstance()
        mc.show(
            HoplineConfirmScreen(
                { confirmed: Boolean ->
                    if (confirmed) {
                        HoplineIdentity.activeRegistry()?.setPublicKey(name, null)
                        status = Component.translatable("hopline.passwords.done", name)
                    }
                    mc.show(this)
                },
                title,
                Component.translatable("hopline.passwords.confirm", name),
                Component.translatable("gui.yes"),
                Component.translatable("gui.no"),
            ),
        )
    }

    override fun render(guiGraphics: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
        super.render(guiGraphics, mouseX, mouseY, partialTick)
        guiGraphics.drawCenteredString(font, title, width / 2, 12, TEXT)
        shown.forEachIndexed { i, name ->
            val y = LIST_TOP + i * ROW_HEIGHT + (HoplineUi.BUTTON_HEIGHT - font.lineHeight) / 2
            guiGraphics.drawString(font, font.ellipsize(name, columnWidth() - RESET_WIDTH - 8), left(), y, TEXT, false)
        }
        if (names.isEmpty()) {
            val key = if (HoplineIdentity.activeRegistry() == null) "hopline.passwords.not_hosting" else "hopline.passwords.empty"
            guiGraphics.drawCenteredString(font, Component.translatable(key), width / 2, height / 2 - 10, MUTED)
        }
        status?.let { guiGraphics.drawCenteredString(font, it, width / 2, height - 26 - font.lineHeight - 4, GOOD) }
    }

    override fun onClose() {
        Minecraft.getInstance().show(parent)
    }

    private companion object {
        const val LIST_TOP = 32
        const val ROW_HEIGHT = 22
        const val BOTTOM_SPACE = 44
        const val COLUMN_WIDTH = 300
        const val RESET_WIDTH = 100
        const val DONE_WIDTH = 150
        const val ARROW_WIDTH = 20
    }
}

/** Pages of a list; at least one, so an empty list has a page too. */
internal object PageMath {
    fun count(items: Int, perPage: Int): Int = if (items <= 0) 1 else (items + perPage - 1) / perPage
}
