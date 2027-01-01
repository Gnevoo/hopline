// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.client.ui

import dev.hopline.HoplineHooks
import dev.hopline.api.settings.SettingsToggle
import dev.hopline.api.settings.SettingsToggles
import dev.hopline.client.HoplineClient
import dev.hopline.client.settings.SettingsPage
import dev.hopline.client.settings.SettingsPages
import dev.hopline.compat.show
import dev.hopline.host.HoplineHost
import dev.hopline.mods.ModSharing
import dev.hopline.players.HoplinePlayers
import dev.hopline.players.JoinPolicy
import dev.hopline.update.UpdateChecker
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

/**
 * Hopline's settings screen: the update check, the settings of the world Hopline hosts and one
 * button per page registered with [SettingsPages].
 */
internal class HoplineSettingsScreen(private val parent: Screen?) :
    HoplineScreen(Component.translatable("hopline.settings.title")) {
    private val headings = ArrayList<Heading>()

    /** A heading, or one button in the middle, or two side by side. */
    private class Row(val headingKey: String?, vararg val buttons: (Int, Int, Int) -> Button)

    private class Heading(val label: Component, val y: Int)

    override fun init() {
        val rows = ArrayList<Row>()
        rows.add(Row("hopline.settings.general"))
        rows.add(Row(null, { x, y, w -> updateToggle(x, y, w) }, { x, y, w ->
            Button.builder(Component.translatable("hopline.mods.tools")) { Minecraft.getInstance().show(ModToolsScreen(this)) }
                .bounds(x, y, w, BUTTON_HEIGHT)
                .tooltip(Tooltip.create(Component.translatable("hopline.mods.tools.tooltip"))).build()
        }))
        rows.add(Row(null, { x, y, w -> shareModsToggle(x, y, w) }))
        for (toggle in SettingsToggles.sorted()) rows.add(Row(null, { x, y, w -> addedToggle(x, y, w, toggle) }))
        val world = HoplinePlayers.current()
        val server = Minecraft.getInstance().singleplayerServer
        // A world another mod took over while it was open (now permanent, with PermaLAN) has its settings there.
        if (world != null && HoplineClient.ownsPlayers() && server != null && !HoplineHooks.inviteHandledElsewhere(server)) {
            val policy = world.policy
            rows.add(Row("hopline.settings.world"))
            rows.add(Row(null, { x, y, w ->
                policyToggle(
                    x, y, w,
                    onKey = "hopline.invite.offline.on",
                    offKey = "hopline.invite.offline.off",
                    tooltipKey = "hopline.invite.offline.tooltip",
                    initial = !policy.onlineMode,
                    read = { !it.onlineMode },
                    change = { it.copy(onlineMode = !it.onlineMode) },
                )
            }))
            rows.add(Row(null, { x, y, w ->
                policyToggle(
                    x, y, w,
                    onKey = "hopline.settings.passwords.on",
                    offKey = "hopline.settings.passwords.off",
                    tooltipKey = "hopline.settings.passwords.tooltip",
                    initial = policy.passwordsEnabled,
                    read = { it.passwordsEnabled },
                    change = { it.copy(passwordsEnabled = !it.passwordsEnabled) },
                )
            }, { x, y, w ->
                resetPasswordsButton(x, y, w)
            }))
            rows.add(Row(null, { x, y, w ->
                policyToggle(
                    x, y, w,
                    onKey = "hopline.settings.skins.on",
                    offKey = "hopline.settings.skins.off",
                    tooltipKey = "hopline.settings.skins.tooltip",
                    initial = policy.skins.skinsEnabled,
                    read = { it.skins.skinsEnabled },
                    change = { it.copy(skins = it.skins.copy(skinsEnabled = !it.skins.skinsEnabled)) },
                )
            }, { x, y, w ->
                policyToggle(
                    x, y, w,
                    onKey = "hopline.settings.auto_skins.on",
                    offKey = "hopline.settings.auto_skins.off",
                    tooltipKey = "hopline.settings.auto_skins.tooltip",
                    initial = policy.skins.autoSkins,
                    read = { it.skins.autoSkins },
                    change = { it.copy(skins = it.skins.copy(autoSkins = !it.skins.autoSkins)) },
                )
            }))
            rows.add(Row(null, { x, y, w ->
                policyToggle(
                    x, y, w,
                    onKey = "hopline.settings.skin_commands.on",
                    offKey = "hopline.settings.skin_commands.off",
                    tooltipKey = "hopline.settings.skin_commands.tooltip",
                    initial = policy.skins.customSkinCommands,
                    read = { it.skins.customSkinCommands },
                    change = { it.copy(skins = it.skins.copy(customSkinCommands = !it.skins.customSkinCommands)) },
                )
            }))
        }
        val pages = SettingsPages.sorted()
        if (pages.isNotEmpty()) {
            rows.add(Row("hopline.settings.pages"))
            for (page in pages) rows.add(Row(null, { x, y, w -> pageButton(x, y, w, page) }))
        }
        layout(rows)
        addRenderableWidget(
            Button.builder(Component.translatable("gui.done")) { onClose() }
                .bounds(width / 2 - DONE_WIDTH / 2, height - DONE_Y_OFFSET, DONE_WIDTH, BUTTON_HEIGHT).build(),
        )
    }

    /** Lays out the heading and button rows in a centred column, shrinking the gap when they do not fit. */
    private fun layout(rows: List<Row>) {
        val headingHeight = font.lineHeight + 2
        fun rowHeight(row: Row): Int = if (row.headingKey != null) headingHeight else BUTTON_HEIGHT
        fun total(gap: Int): Int = rows.sumOf { rowHeight(it) } + gap * (rows.size - 1).coerceAtLeast(0)
        val top = TITLE_Y + font.lineHeight + CONTENT_GAP
        val bottom = height - DONE_Y_OFFSET - DONE_GAP
        val available = (bottom - top).coerceAtLeast(0)
        val gap = if (total(BUTTON_GAP) <= available) BUTTON_GAP else SMALL_GAP
        var y = top + ((available - total(gap)).coerceAtLeast(0) / 2)
        headings.clear()
        for ((i, row) in rows.withIndex()) {
            if (i > 0) y += gap
            val key = row.headingKey
            if (key != null) {
                headings.add(Heading(Component.translatable(key), y))
            } else {
                val w = if (row.buttons.size == 1) BUTTON_WIDTH else HALF_WIDTH
                val left = width / 2 - ((w + COLUMN_GAP) * row.buttons.size - COLUMN_GAP) / 2
                row.buttons.forEachIndexed { i, button -> addRenderableWidget(button(left + i * (w + COLUMN_GAP), y, w)) }
            }
            y += rowHeight(row)
        }
    }

    private fun updateToggle(x: Int, y: Int, width: Int): Button {
        val forced = System.getProperty(UpdateChecker.ENABLED_PROPERTY) == "false"
        fun label(enabled: Boolean): Component =
            Component.translatable(if (enabled) "hopline.settings.update_check.on" else "hopline.settings.update_check.off")
        val button = Button.builder(label(UpdateChecker.isEnabled())) { pressed ->
            UpdateChecker.setEnabled(!UpdateChecker.isEnabled())
            pressed.message = label(UpdateChecker.isEnabled())
        }.bounds(x, y, width, BUTTON_HEIGHT)
            .tooltip(Tooltip.create(Component.translatable(
                if (forced) "hopline.settings.update_check.forced" else "hopline.settings.update_check.tooltip",
            )))
            .build()
        if (forced) button.active = false
        return button
    }

    private fun shareModsToggle(x: Int, y: Int, width: Int): Button {
        fun label(): Component = Component.translatable(if (ModSharing.current.enabled) "hopline.settings.share_mods.on" else "hopline.settings.share_mods.off")
        return Button.builder(label()) { pressed ->
            HoplineHost.shareMods(!ModSharing.current.enabled)
            pressed.message = label()
        }.bounds(x, y, width, BUTTON_HEIGHT)
            .tooltip(Tooltip.create(Component.translatable("hopline.settings.share_mods.tooltip")))
            .build()
    }

    private fun addedToggle(x: Int, y: Int, width: Int, toggle: SettingsToggle): Button {
        // A long title is cut, never the yes or no after it.
        fun label(): Component {
            val key = if (toggle.get.asBoolean) "hopline.settings.toggle.on" else "hopline.settings.toggle.off"
            val room = width - 10 - font.width(Component.translatable(key, "").string)
            return Component.translatable(key, font.ellipsize(Component.translatable(toggle.titleKey).string, room))
        }
        return Button.builder(label()) { pressed ->
            toggle.set.accept(!toggle.get.asBoolean)
            pressed.message = label()
        }.bounds(x, y, width, BUTTON_HEIGHT)
            .tooltip(Tooltip.create(Component.translatable(toggle.descriptionKey)))
            .build()
    }

    /** A toggle over the active world's policy: reads the cached policy and writes on the server thread. */
    private fun policyToggle(
        x: Int,
        y: Int,
        width: Int,
        onKey: String,
        offKey: String,
        tooltipKey: String,
        initial: Boolean,
        read: (JoinPolicy) -> Boolean,
        change: (JoinPolicy) -> JoinPolicy,
    ): Button {
        fun label(on: Boolean): Component = Component.translatable(if (on) onKey else offKey)
        return Button.builder(label(initial)) { pressed ->
            val world = HoplinePlayers.current()
            val server = Minecraft.getInstance().singleplayerServer
            if (world != null && server != null) {
                server.execute {
                    val next = change(world.policy)
                    HoplinePlayers.updatePolicy(server, next)
                    Minecraft.getInstance().execute { pressed.message = label(read(next)) }
                }
            }
        }.bounds(x, y, width, BUTTON_HEIGHT)
            .tooltip(Tooltip.create(Component.translatable(tooltipKey)))
            .build()
    }

    private fun resetPasswordsButton(x: Int, y: Int, width: Int): Button =
        Button.builder(Component.translatable("hopline.settings.passwords_reset")) {
            Minecraft.getInstance().show(PasswordsScreen(this))
        }.bounds(x, y, width, BUTTON_HEIGHT)
            .tooltip(Tooltip.create(Component.translatable("hopline.settings.passwords_reset.tooltip")))
            .build()

    private fun pageButton(x: Int, y: Int, width: Int, page: SettingsPage): Button {
        val builder = Button.builder(page.title()) {
            Minecraft.getInstance().show(page.open(this))
        }.bounds(x, y, width, BUTTON_HEIGHT)
        page.description()?.let { builder.tooltip(Tooltip.create(it)) }
        return builder.build()
    }

    override fun render(guiGraphics: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
        super.render(guiGraphics, mouseX, mouseY, partialTick)
        val cx = width / 2
        guiGraphics.drawCenteredString(font, title, cx, TITLE_Y, TEXT)
        for (heading in headings) {
            guiGraphics.drawString(font, heading.label, cx - BUTTON_WIDTH / 2, heading.y, HEADING_COLOR, false)
        }
    }

    override fun onClose() {
        Minecraft.getInstance().show(parent)
    }

    private companion object {
        const val TITLE_Y = 16
        const val CONTENT_GAP = 10
        const val DONE_Y_OFFSET = 28
        const val DONE_GAP = 8
        const val BUTTON_WIDTH = 200
        const val HALF_WIDTH = 154
        const val COLUMN_GAP = 4
        const val DONE_WIDTH = 200
        const val BUTTON_HEIGHT = HoplineUi.BUTTON_HEIGHT
        const val BUTTON_GAP = 4
        const val SMALL_GAP = 2
        const val HEADING_COLOR = 0xFFFFD966.toInt()
    }
}
