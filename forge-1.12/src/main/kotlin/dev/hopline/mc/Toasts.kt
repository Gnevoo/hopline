// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mc

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.toasts.GuiToast
import net.minecraft.client.gui.toasts.IToast
import net.minecraft.client.renderer.GlStateManager

typealias ToastSink = GuiToast

val Minecraft.toasts: ToastSink get() = toastGui

/** A toast with a title and up to two lines of text (toasts are always 160x32 on 1.12.2). */
class SystemToast private constructor(private val title: Component, body: Component) : IToast {
    enum class SystemToastIds { TUTORIAL_HINT }

    private val lines = Minecraft.getMinecraft().fontRenderer.split(body, 146).take(2)

    override fun draw(toastGui: GuiToast, delta: Long): IToast.Visibility {
        val font = toastGui.minecraft.fontRenderer
        toastGui.minecraft.textureManager.bindTexture(IToast.TEXTURE_TOASTS)
        GlStateManager.color(1f, 1f, 1f)
        toastGui.drawTexturedModalRect(0, 0, 0, 96, 160, 32)
        val top = if (lines.size > 1) 3 else 7
        font.drawString(font.trimStringToWidth(title.unformattedText, 146), 7, top, 0xFF500050.toInt())
        for ((i, line) in lines.withIndex()) font.drawString(line.text, 7, top + (i + 1) * (if (lines.size > 1) 9 else 11), 0xFF000000.toInt())
        return if (delta < SHOWN_MILLIS) IToast.Visibility.SHOW else IToast.Visibility.HIDE
    }

    companion object {
        private const val SHOWN_MILLIS = 6_000L

        @JvmStatic
        @Suppress("UNUSED_PARAMETER")
        fun add(toasts: GuiToast, id: SystemToastIds, title: Component, body: Component) = toasts.add(SystemToast(title, body))
    }
}
