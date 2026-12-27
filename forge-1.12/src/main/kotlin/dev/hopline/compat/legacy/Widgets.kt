// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.compat.legacy

import dev.hopline.mc.Component
import dev.hopline.mc.WidgetIds
import net.minecraft.client.Minecraft
import net.minecraft.client.audio.SoundHandler
import net.minecraft.client.gui.GuiButton

class Tooltip private constructor(internal val text: Component) {
    companion object {
        @JvmStatic
        fun create(text: Component): Tooltip = Tooltip(text)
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

    /** Vanilla screens call this after drawing everything; Hopline's do too. */
    override fun drawButtonForegroundLayer(mouseX: Int, mouseY: Int) = drawTooltip(mouseX, mouseY)

    fun drawTooltip(mouseX: Int, mouseY: Int) {
        val text = hover?.text ?: return
        if (!visible || mouseX < x || mouseX >= x + width || mouseY < y || mouseY >= y + height) return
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
