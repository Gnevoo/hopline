// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.compat.legacy

import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.blaze3d.vertex.PoseStack
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiComponent
import net.minecraft.network.chat.Component
import net.minecraft.util.FormattedCharSequence

// This package is only compiled before Minecraft 1.20 (see the build scripts): it stands in for
// classes newer versions have, with the same names and signatures, so the screens stay the same.

/** Minecraft 1.20's drawing helper, for versions whose screens still draw on a bare [PoseStack]. */
class GuiGraphics(private val poseStack: PoseStack) {
    fun pose(): PoseStack = poseStack

    fun fill(x1: Int, y1: Int, x2: Int, y2: Int, color: Int) = GuiComponent.fill(poseStack, x1, y1, x2, y2, color)

    fun drawString(font: Font, text: String, x: Int, y: Int, color: Int, shadow: Boolean) {
        if (shadow) font.drawShadow(poseStack, text, x.toFloat(), y.toFloat(), color)
        else font.draw(poseStack, text, x.toFloat(), y.toFloat(), color)
    }

    fun drawString(font: Font, text: Component, x: Int, y: Int, color: Int, shadow: Boolean) {
        if (shadow) font.drawShadow(poseStack, text, x.toFloat(), y.toFloat(), color)
        else font.draw(poseStack, text, x.toFloat(), y.toFloat(), color)
    }

    fun drawString(font: Font, text: FormattedCharSequence, x: Int, y: Int, color: Int, shadow: Boolean) {
        if (shadow) font.drawShadow(poseStack, text, x.toFloat(), y.toFloat(), color)
        else font.draw(poseStack, text, x.toFloat(), y.toFloat(), color)
    }

    fun drawCenteredString(font: Font, text: String, x: Int, y: Int, color: Int) =
        drawString(font, text, x - font.width(text) / 2, y, color, true)

    fun drawCenteredString(font: Font, text: Component, x: Int, y: Int, color: Int) =
        drawString(font, text, x - font.width(text) / 2, y, color, true)

    /** Clips everything drawn until [disableScissor] to this rectangle (GUI coordinates). */
    fun enableScissor(x1: Int, y1: Int, x2: Int, y2: Int) {
        val window = Minecraft.getInstance().window
        val scale = window.guiScale
        RenderSystem.enableScissor(
            (x1 * scale).toInt(),
            (window.height - y2 * scale).toInt(),
            ((x2 - x1) * scale).toInt().coerceAtLeast(0),
            ((y2 - y1) * scale).toInt().coerceAtLeast(0),
        )
    }

    fun disableScissor() = RenderSystem.disableScissor()

    fun renderTooltip(@Suppress("UNUSED_PARAMETER") font: Font, text: Component, x: Int, y: Int) {
        Minecraft.getInstance().screen?.renderTooltip(poseStack, text, x, y)
    }
}
