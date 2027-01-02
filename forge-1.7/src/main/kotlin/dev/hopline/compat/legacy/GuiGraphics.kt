// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.compat.legacy

import dev.hopline.mc.Component
import dev.hopline.mc.Font
import dev.hopline.mc.FormattedCharSequence
import dev.hopline.mc.width
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Gui
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.gui.GuiScreen
import net.minecraft.client.renderer.RenderHelper
import org.lwjgl.opengl.GL11

/** The drawing calls of 1.20's GuiGraphics, on 1.7.10. */
class GuiGraphics {
    fun fill(x1: Int, y1: Int, x2: Int, y2: Int, color: Int) = Gui.drawRect(x1, y1, x2, y2, color)

    fun drawString(font: Font, text: String, x: Int, y: Int, color: Int, shadow: Boolean) {
        GL11.glEnable(GL11.GL_BLEND)
        font.drawString(text, x, y, color, shadow)
        GL11.glColor4f(1f, 1f, 1f, 1f)
    }

    fun drawString(font: Font, text: Component, x: Int, y: Int, color: Int, shadow: Boolean) =
        drawString(font, text.formattedText, x, y, color, shadow)

    fun drawString(font: Font, text: FormattedCharSequence, x: Int, y: Int, color: Int, shadow: Boolean) =
        drawString(font, text.text, x, y, color, shadow)

    fun drawCenteredString(font: Font, text: String, x: Int, y: Int, color: Int) =
        drawString(font, text, x - font.width(text) / 2, y, color, true)

    fun drawCenteredString(font: Font, text: Component, x: Int, y: Int, color: Int) =
        drawString(font, text, x - font.width(text) / 2, y, color, true)

    fun enableScissor(x1: Int, y1: Int, x2: Int, y2: Int) {
        val mc = Minecraft.getMinecraft()
        val scale = ScaledResolution(mc, mc.displayWidth, mc.displayHeight).scaleFactor
        GL11.glEnable(GL11.GL_SCISSOR_TEST)
        GL11.glScissor(x1 * scale, mc.displayHeight - y2 * scale, ((x2 - x1) * scale).coerceAtLeast(0), ((y2 - y1) * scale).coerceAtLeast(0))
    }

    fun disableScissor() = GL11.glDisable(GL11.GL_SCISSOR_TEST)

    fun renderTooltip(font: Font, text: Component, x: Int, y: Int) {
        val screen = Minecraft.getMinecraft().currentScreen ?: return
        TooltipPainter.paint(screen, font, font.listFormattedStringToWidth(text.formattedText, TOOLTIP_WIDTH), x, y)
    }

    /** Only a screen can draw a tooltip, and only its own. */
    private object TooltipPainter : GuiScreen() {
        fun paint(screen: GuiScreen, font: Font, lines: List<*>, x: Int, y: Int) {
            mc = Minecraft.getMinecraft()
            width = screen.width
            height = screen.height
            drawHoveringText(lines, x, y, font)
            // It leaves the lighting of items on
            RenderHelper.disableStandardItemLighting()
            GL11.glDisable(GL11.GL_LIGHTING)
            GL11.glDisable(GL11.GL_DEPTH_TEST)
        }
    }

    companion object {
        const val TOOLTIP_WIDTH: Int = 170
    }
}
