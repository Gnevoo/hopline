// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mc

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Gui
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.util.ResourceLocation
import net.minecraftforge.common.MinecraftForge
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent
import net.minecraftforge.fml.common.gameevent.TickEvent
import java.util.ArrayDeque

/** Toasts came with 1.12. These look like the achievement notices of the older versions, one after the other. */
object ToastSink {
    private const val WIDTH = 160
    private const val HEIGHT = 32
    private const val SHOWN_MILLIS = 6_000L
    private const val SLIDE_MILLIS = 400L
    private const val MOST_WAITING = 8
    private val BACKGROUND = ResourceLocation("textures/gui/achievement/achievement_background.png")

    private val waiting = ArrayDeque<SystemToast>()
    private var since = 0L

    init {
        MinecraftForge.EVENT_BUS.register(this)
    }

    @Synchronized
    fun add(toast: SystemToast) {
        if (waiting.size < MOST_WAITING) waiting.add(toast)
    }

    @Synchronized
    private fun current(): SystemToast? {
        val toast = waiting.peek() ?: return null
        val now = Minecraft.getSystemTime()
        if (since == 0L) since = now
        if (now - since < SHOWN_MILLIS) return toast
        waiting.remove()
        since = 0L
        return null
    }

    /** After everything else of the frame, also over the menus. */
    @SubscribeEvent
    fun onFrame(event: TickEvent.RenderTickEvent) {
        if (event.phase != TickEvent.Phase.END) return
        val toast = current() ?: return
        val mc = Minecraft.getMinecraft()
        mc.entityRenderer.setupOverlayRendering()
        val shown = Minecraft.getSystemTime() - since
        val part = (minOf(shown, SHOWN_MILLIS - shown).toFloat() / SLIDE_MILLIS).coerceIn(0f, 1f)
        val left = ScaledResolution(mc).scaledWidth - (WIDTH * part).toInt()

        GlStateManager.pushMatrix()
        GlStateManager.disableLighting()
        GlStateManager.disableDepth()
        GlStateManager.enableTexture2D()
        GlStateManager.color(1f, 1f, 1f, 1f)
        mc.textureManager.bindTexture(BACKGROUND)
        Gui.drawModalRectWithCustomSizedTexture(left, 0, 96f, 202f, WIDTH, HEIGHT, 256f, 256f)
        val font = mc.fontRenderer
        val top = if (toast.lines.size > 1) 3 else 7
        font.drawString(font.trimStringToWidth(toast.title.unformattedText, SystemToast.TEXT_WIDTH), left + 7, top, 0xFFFFFF00.toInt())
        for ((i, line) in toast.lines.withIndex()) {
            font.drawString(line.text, left + 7, top + (i + 1) * (if (toast.lines.size > 1) 9 else 11), 0xFFFFFFFF.toInt())
        }
        GlStateManager.color(1f, 1f, 1f, 1f)
        GlStateManager.enableDepth()
        GlStateManager.popMatrix()
    }
}

@Suppress("UnusedReceiverParameter")
val Minecraft.toasts: ToastSink get() = ToastSink

/** A title and up to two lines of text. */
class SystemToast private constructor(internal val title: Component, body: Component) {
    enum class SystemToastIds { TUTORIAL_HINT }

    internal val lines = Minecraft.getMinecraft().fontRenderer.split(body, TEXT_WIDTH).take(2)

    companion object {
        internal const val TEXT_WIDTH = 146

        @JvmStatic
        @Suppress("UNUSED_PARAMETER")
        fun add(toasts: ToastSink, id: SystemToastIds, title: Component, body: Component) = toasts.add(SystemToast(title, body))
    }
}
