// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.compat.legacy

import dev.hopline.client.ui.HoplineScreen
import dev.hopline.mc.Component
import dev.hopline.mc.WidgetIds
import net.minecraft.client.Minecraft
import net.minecraft.client.audio.SoundHandler
import net.minecraft.client.gui.GuiButton
import net.minecraftforge.client.event.GuiScreenEvent
import net.minecraftforge.common.MinecraftForge
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent

class Tooltip private constructor(internal val text: Component) {
    companion object {
        @JvmStatic
        fun create(text: Component): Tooltip = Tooltip(text)
    }
}

/** Draws the tooltips of Hopline's buttons in the screens of the game, over everything else. */
internal object VanillaTooltips {
    /** The one under the mouse in the frame being drawn. */
    var button: Button? = null

    init {
        MinecraftForge.EVENT_BUS.register(this)
    }

    @SubscribeEvent
    fun onScreenDrawn(event: GuiScreenEvent.DrawScreenEvent.Post) {
        val hovered = button ?: return
        button = null
        if (event.gui !is HoplineScreen) hovered.drawTooltip(event.mouseX, event.mouseY)
    }
}

/** A button that knows what it does, with 1.19.4's builder. Works in Hopline's screens and in vanilla ones. */
class Button private constructor(
    x: Int,
    y: Int,
    width: Int,
    height: Int,
    label: Component,
    private val hover: Tooltip?,
    private val press: Press,
) : GuiButton(WidgetIds.next(), x, y, width, height, label.formattedText) {
    fun interface Press {
        fun onPress(button: Button)
    }

    var message: Component = label
        set(value) {
            field = value
            displayString = value.formattedText
        }

    var active: Boolean
        get() = enabled
        set(value) {
            enabled = value
        }

    /** The one call a screen makes for a click that hit the button, whatever screen it is. */
    override fun playPressSound(soundHandler: SoundHandler) {
        super.playPressSound(soundHandler)
        press.onPress(this)
    }

    /** Part of drawing the button in every version. Vanilla screens do not draw its tooltip, so [VanillaTooltips] does. */
    override fun mouseDragged(mc: Minecraft, mouseX: Int, mouseY: Int) {
        if (hover != null && isOver(mouseX, mouseY)) VanillaTooltips.button = this
    }

    private fun isOver(mouseX: Int, mouseY: Int) =
        visible && !(mouseX < x || mouseX >= x + width || mouseY < y || mouseY >= y + height)

    fun drawTooltip(mouseX: Int, mouseY: Int) {
        val text = hover?.text ?: return
        if (!isOver(mouseX, mouseY)) return
        GuiGraphics().renderTooltip(Minecraft.getMinecraft().fontRenderer, text, mouseX, mouseY)
    }

    class Builder internal constructor(private val label: Component, private val press: Press) {
        private var x = 0
        private var y = 0
        private var width = 150
        private var height = 20
        private var hover: Tooltip? = null

        fun bounds(x: Int, y: Int, width: Int, height: Int): Builder {
            this.x = x
            this.y = y
            this.width = width
            this.height = height
            return this
        }

        fun tooltip(tooltip: Tooltip?): Builder {
            hover = tooltip
            return this
        }

        fun build(): Button = Button(x, y, width, height, label, hover, press)
    }

    companion object {
        @JvmStatic
        fun builder(label: Component, press: Press): Builder = Builder(label, press)
    }
}
