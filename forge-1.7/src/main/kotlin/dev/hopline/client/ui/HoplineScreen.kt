// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.client.ui

import dev.hopline.compat.legacy.Button
import dev.hopline.compat.legacy.GuiGraphics
import dev.hopline.mc.Component
import dev.hopline.mc.EditBox
import net.minecraft.client.gui.FontRenderer
import net.minecraft.client.gui.GuiButton
import net.minecraft.client.gui.GuiScreen
import org.lwjgl.input.Keyboard
import org.lwjgl.input.Mouse

/** Base of Hopline's screens: gives them the methods of a modern Screen on top of 1.7.10's. */
abstract class HoplineScreen(val title: Component) : GuiScreen() {
    protected val font: FontRenderer get() = fontRendererObj
    private val boxes: List<EditBox> get() = widgets().filterIsInstance<EditBox>()

    /** A copy, since a press may change the list. */
    private fun widgets(): List<GuiButton> = buttonList.filterIsInstance<GuiButton>()

    protected open fun init() {}
    open fun tick() {}
    protected open fun removed() {}
    protected open fun onClose() = mc.displayGuiScreen(null)
    protected open fun keyPressed(keyCode: Int, scanCode: Int, modifiers: Int): Boolean = false
    protected open fun mouseScrolled(mouseX: Double, mouseY: Double, scrollY: Double): Boolean = false

    protected fun <T : GuiButton> addRenderableWidget(widget: T): T {
        @Suppress("UNCHECKED_CAST")
        (buttonList as MutableList<GuiButton>).add(widget)
        return widget
    }

    protected fun clearWidgets() = buttonList.clear()

    protected fun rebuildWidgets() {
        clearWidgets()
        init()
    }

    protected fun setInitialFocus(box: EditBox) = focus(box)

    private fun focus(box: EditBox?) = boxes.forEach { it.input.isFocused = it === box }

    open fun renderBackground(guiGraphics: GuiGraphics) {
        drawDefaultBackground()
        guiGraphics.fill(0, 0, width, height, BACKGROUND_DIM_COLOR)
    }

    open fun render(guiGraphics: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
        renderBackground(guiGraphics)
        for (widget in widgets()) widget.drawButton(mc, mouseX, mouseY)
    }

    /** False when nothing was there. A press may rebuild the widgets, so only the first one hit gets it. */
    protected open fun mouseClicked(mouseX: Double, mouseY: Double, button: Int): Boolean {
        val x = mouseX.toInt()
        val y = mouseY.toInt()
        for (box in boxes) box.input.mouseClicked(x, y, button)
        if (button != 0) return false
        val hit = widgets().firstOrNull { it.mousePressed(mc, x, y) } ?: return false
        hit.func_146113_a(mc.soundHandler)
        return true
    }

    final override fun initGui() {
        Keyboard.enableRepeatEvents(true)
        init()
    }

    final override fun updateScreen() {
        boxes.forEach { it.input.updateCursorCounter() }
        tick()
    }

    final override fun onGuiClosed() {
        Keyboard.enableRepeatEvents(false)
        removed()
    }

    final override fun drawScreen(mouseX: Int, mouseY: Int, partialTicks: Float) {
        val graphics = GuiGraphics()
        render(graphics, mouseX, mouseY, partialTicks)
        for (widget in widgets()) if (widget is Button) widget.drawTooltip(mouseX, mouseY)
    }

    final override fun mouseClicked(mouseX: Int, mouseY: Int, mouseButton: Int) {
        mouseClicked(mouseX.toDouble(), mouseY.toDouble(), mouseButton)
    }

    final override fun handleMouseInput() {
        super.handleMouseInput()
        val wheel = Mouse.getEventDWheel()
        if (wheel == 0) return
        val x = Mouse.getEventX() * width / mc.displayWidth
        val y = height - Mouse.getEventY() * height / mc.displayHeight - 1
        mouseScrolled(x.toDouble(), y.toDouble(), if (wheel > 0) 1.0 else -1.0)
    }

    final override fun keyTyped(typedChar: Char, keyCode: Int) {
        if (keyCode == Keyboard.KEY_ESCAPE) return onClose()
        if (keyPressed(modernKey(keyCode), keyCode, 0)) return
        val all = boxes
        if (keyCode == Keyboard.KEY_TAB && all.isNotEmpty()) {
            val step = if (isShiftKeyDown()) all.size - 1 else 1
            return focus(all[(all.indexOfFirst { it.input.isFocused }.coerceAtLeast(0) + step) % all.size])
        }
        all.firstOrNull { it.input.isFocused }?.typed(typedChar, keyCode)
    }

    companion object {
        const val BACKGROUND_DIM_COLOR: Int = 0x88000000.toInt()
        const val TEXT = 0xFFFFFFFF.toInt()
        const val MUTED = 0xFFA0A0A0.toInt()
        const val GOOD = 0xFF55DD55.toInt()
        const val AMBER = 0xFFFFCC44.toInt()
        const val ERROR = 0xFFFF5555.toInt()

        /** The key codes modern versions use (GLFW), for the keys Hopline's screens look at; -1 for the others. */
        private fun modernKey(key: Int): Int = when (key) {
            Keyboard.KEY_RETURN -> 257
            Keyboard.KEY_NUMPADENTER -> 335
            else -> -1
        }
    }
}
