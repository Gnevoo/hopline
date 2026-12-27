// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.compat.legacy

import com.mojang.blaze3d.vertex.PoseStack
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component

/** Minecraft 1.19.3's hover text of a widget. */
class Tooltip private constructor(internal val text: Component) {
    companion object {
        @JvmStatic
        fun create(text: Component): Tooltip = Tooltip(text)
    }
}

/** Vanilla's button with the builder and wrapped tooltip it has from Minecraft 1.19.3 on. */
class Button private constructor(
    x: Int,
    y: Int,
    width: Int,
    height: Int,
    label: Component,
    private val hover: Tooltip?,
    press: Press,
) : net.minecraft.client.gui.components.Button(x, y, width, height, label, OnPress { press.onPress(it as Button) }) {
    fun interface Press {
        fun onPress(button: Button)
    }

    override fun renderToolTip(poseStack: PoseStack, mouseX: Int, mouseY: Int) {
        val text = hover?.text ?: return
        val mc = Minecraft.getInstance()
        // Focused with the keyboard: next to the button, as the mouse may be anywhere.
        val overButton = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height
        mc.screen?.renderTooltip(
            poseStack,
            mc.font.split(text, TOOLTIP_WIDTH),
            if (overButton) mouseX else x,
            if (overButton) mouseY else y + height,
        )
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
        private const val TOOLTIP_WIDTH = 170

        @JvmStatic
        fun builder(label: Component, press: Press): Builder = Builder(label, press)
    }
}
