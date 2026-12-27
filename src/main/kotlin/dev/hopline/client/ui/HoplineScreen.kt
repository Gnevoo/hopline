// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.client.ui

import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

/**
 * Public base for screens built on Hopline: darkens whatever is behind so the text stays readable
 * on any world. Mods built on Hopline extend it for their own screens; the shared text colours
 * live in the companion object.
 */
//? if >=1.14 {
abstract class HoplineScreen(title: Component) : Screen(title) {
//?} else
/*abstract class HoplineScreen(val title: Component) : Screen() {*/
    //? if >=1.20.2 {
    override fun renderBackground(guiGraphics: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
        super.renderBackground(guiGraphics, mouseX, mouseY, partialTick)
    //?} else if >=1.20 {
    /*override fun renderBackground(guiGraphics: GuiGraphics) {
        super.renderBackground(guiGraphics)
    *///?} else if <1.16 {
    /*open fun renderBackground(@Suppress("UNUSED_PARAMETER") guiGraphics: GuiGraphics) {
        super.renderBackground()
    *///?} else {
    /*open fun renderBackground(guiGraphics: GuiGraphics) {
        super.renderBackground(guiGraphics.pose())
    *///?}
        guiGraphics.fill(0, 0, width, height, BACKGROUND_DIM_COLOR)
    }

    //? if >=1.20 && <1.20.2 {
    /*// Before 1.20.2 Screen.render draws no background: draw it under the widgets.
    override fun render(guiGraphics: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
        renderBackground(guiGraphics)
        super.render(guiGraphics, mouseX, mouseY, partialTick)
    }
    *///?}

    //? if <1.17 {
    /*protected fun <T : net.minecraft.client.gui.components.AbstractWidget> addRenderableWidget(widget: T): T = addButton(widget)

    private val lists = ArrayList<net.minecraft.client.gui.components.AbstractSelectionList<*>>()

    /^* Lists are no widgets here: the screen draws them itself, under the buttons. ^/
    protected fun <T : net.minecraft.client.gui.components.AbstractSelectionList<*>> addRenderableWidget(list: T): T {
        lists.add(list)
        return addWidget(list)
    }

    //? if <1.16 {
    /^// Reached by the mouse and the keyboard, but drawn by the screen itself.
    protected fun <T : net.minecraft.client.gui.components.events.GuiEventListener> addWidget(widget: T): T {
        children.add(widget)
        return widget
    }
    ^///?}

    //? if <1.14 {
    /^private val boxes = ArrayList<net.minecraft.client.gui.components.EditBox>()
    private var mouseX = 0
    private var mouseY = 0

    /^¹* Text boxes are no widgets either in 1.13. ¹^/
    protected fun addRenderableWidget(box: net.minecraft.client.gui.components.EditBox): net.minecraft.client.gui.components.EditBox {
        boxes.add(box)
        return addWidget(box)
    }

    protected fun setInitialFocus(widget: net.minecraft.client.gui.components.events.GuiEventListener) {
        focused = widget
    }

    /^¹* Only the focused box shows the cursor. ¹^/
    override fun setFocused(widget: net.minecraft.client.gui.components.events.GuiEventListener?) {
        super.setFocused(widget)
        for (child in children) child.focusChanged(child === widget)
    }

    override fun keyPressed(keyCode: Int, scanCode: Int, modifiers: Int): Boolean {
        val next = nextTextBox(children, focused, keyCode) ?: return super.keyPressed(keyCode, scanCode, modifiers)
        focused = next
        return true
    }

    /^¹* 1.13 gives the wheel to the screen alone and does not say where the mouse is. ¹^/
    final override fun mouseScrolled(amount: Double): Boolean = mouseScrolled(mouseX.toDouble(), mouseY.toDouble(), amount)

    open fun mouseScrolled(mouseX: Double, mouseY: Double, scrollY: Double): Boolean =
        lists.any { mouseY >= it.y0 && mouseY <= it.y1 && it.mouseScrolled(scrollY) } || buttons.any {
            it.visible && mouseX >= it.x && mouseX < it.x + it.width && mouseY >= it.y && mouseY < it.y + it.height &&
                it.mouseScrolled(scrollY)
        }
    ^///?}

    protected fun removeWidget(widget: net.minecraft.client.gui.components.events.GuiEventListener) {
        if (focused === widget) focused = null
        buttons.remove(widget)
        children.remove(widget)
        lists.remove(widget)
        //? if <1.14
        /^boxes.remove(widget)^/
    }

    protected fun clearWidgets() {
        buttons.clear()
        children.clear()
        lists.clear()
        //? if <1.14
        /^boxes.clear()^/
    }

    override fun init(mc: net.minecraft.client.Minecraft, width: Int, height: Int) {
        lists.clear()
        //? if <1.14
        /^boxes.clear()^/
        super.init(mc, width, height)
    }
    *///?}

    //? if <1.19 {
    /*/^* Builds the widgets again, as after a resize (vanilla has it from 1.19 on). ^/
    protected fun rebuildWidgets() {
        clearWidgets()
        focused = null
        init()
    }
    *///?}

    //? if <1.16 {
    /*// Before 1.16 there is not even a PoseStack.
    final override fun render(mouseX: Int, mouseY: Int, delta: Float) {
        //? if <1.14 {
        /^this.mouseX = mouseX
        this.mouseY = mouseY
        ^///?}
        dev.hopline.compat.legacy.Tooltips.drawLast { render(GuiGraphics(), mouseX, mouseY, delta) }
    }

    open fun render(guiGraphics: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
        renderBackground(guiGraphics)
        for (list in lists.toTypedArray()) list.render(mouseX, mouseY, partialTick)
        //? if <1.14
        /^for (box in boxes.toTypedArray()) box.render(mouseX, mouseY, partialTick)^/
        super.render(mouseX, mouseY, partialTick)
    }
    *///?} else if <1.20 {
    /*// Before 1.20 vanilla draws on a bare PoseStack: hand it to the 1.20-style methods screens override.
    final override fun render(poseStack: com.mojang.blaze3d.vertex.PoseStack, mouseX: Int, mouseY: Int, delta: Float) {
        render(GuiGraphics(poseStack), mouseX, mouseY, delta)
    }

    open fun render(guiGraphics: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
        renderBackground(guiGraphics)
        //? if <1.17
        /^for (list in lists.toTypedArray()) list.render(guiGraphics.pose(), mouseX, mouseY, partialTick)^/
        super.render(guiGraphics.pose(), mouseX, mouseY, partialTick)
    }
    *///?}

    companion object {
        /** Overlay drawn over the world behind every [HoplineScreen]. */
        const val BACKGROUND_DIM_COLOR: Int = 0x88000000.toInt()

        /** Normal text: titles, values, status. */
        const val TEXT = 0xFFFFFFFF.toInt()

        /** Secondary text: labels, subtitles, second lines. */
        const val MUTED = 0xFFA0A0A0.toInt()

        /** Healthy or completed state. */
        const val GOOD = 0xFF55DD55.toInt()

        /** In-progress or degraded state. */
        const val AMBER = 0xFFFFCC44.toInt()

        /** Errors and failed states. */
        const val ERROR = 0xFFFF5555.toInt()
    }
}
