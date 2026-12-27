// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mc

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.FontRenderer
import net.minecraft.client.gui.GuiButton
import net.minecraft.client.gui.GuiScreen
import net.minecraft.client.gui.GuiTextField
import net.minecraft.client.gui.toasts.GuiToast
import net.minecraft.client.gui.toasts.IToast
import net.minecraft.client.renderer.GlStateManager
import java.util.concurrent.atomic.AtomicInteger

typealias Screen = GuiScreen
typealias TitleScreen = net.minecraft.client.gui.GuiMainMenu
typealias Font = FontRenderer
typealias AbstractWidget = GuiButton

val FontRenderer.lineHeight: Int get() = FONT_HEIGHT
fun FontRenderer.width(text: String): Int = getStringWidth(text)
fun FontRenderer.width(text: Component): Int = getStringWidth(text.formattedText)
fun FontRenderer.width(text: FormattedCharSequence): Int = getStringWidth(text.text)
fun FontRenderer.plainSubstrByWidth(text: String, width: Int): String = trimStringToWidth(text, width)
fun FontRenderer.split(text: Component, width: Int): List<FormattedCharSequence> =
    listFormattedStringToWidth(text.formattedText, width).map(::FormattedCharSequence)

/** Lets a parent screen that is not Hopline's go on working behind one of ours. */
fun GuiScreen.tick() = updateScreen()

/** Hopline's widgets press themselves, so vanilla screens never look at their id; other mods might. */
internal object WidgetIds {
    private val next = AtomicInteger(0x484F0000)
    fun next(): Int = next.incrementAndGet()
}

/** What the text field mixin adds to [GuiTextField]. */
interface FormattedTextField {
    fun `hopline$setFormatter`(formatter: ((String, Int) -> FormattedCharSequence)?)
}

/** A text box with the modern API: a widget of a Hopline screen, or a view of one in a vanilla screen. */
class EditBox(val input: GuiTextField) :
    GuiButton(WidgetIds.next(), input.x, input.y, input.width, input.height, "") {

    constructor(font: FontRenderer, x: Int, y: Int, width: Int, height: Int, @Suppress("UNUSED_PARAMETER") label: Component) :
        this(GuiTextField(WidgetIds.next(), font, x, y, width, height))

    private var responder: ((String) -> Unit)? = null
    private var hint: String? = null

    var value: String
        get() = input.text
        set(text) {
            input.text = text
            responder?.invoke(input.text)
        }

    fun setMaxLength(length: Int) = input.setMaxStringLength(length)
    fun setResponder(listener: (String) -> Unit) {
        responder = listener
    }

    fun setFormatter(format: (String, Int) -> FormattedCharSequence) = (input as FormattedTextField).`hopline$setFormatter`(format)
    fun setSuggestion(text: String?) {
        hint = text
    }

    fun moveCursorToEnd() = input.setCursorPositionEnd()
    fun setHighlightPos(position: Int) = input.setSelectionPos(position)

    fun typed(char: Char, key: Int): Boolean {
        val before = input.text
        val used = input.textboxKeyTyped(char, key)
        if (input.text != before) responder?.invoke(input.text)
        return used
    }

    override fun drawButton(mc: Minecraft, mouseX: Int, mouseY: Int, partialTicks: Float) {
        if (!visible) return
        input.drawTextBox()
        val text = hint ?: return
        if (input.text.isEmpty()) mc.fontRenderer.drawStringWithShadow(text, x + 4f, y + (height - 8) / 2f, 0x808080)
    }

    /** The screen passes clicks to [input] itself: a click elsewhere also has to take the focus away. */
    override fun mousePressed(mc: Minecraft, mouseX: Int, mouseY: Int): Boolean = false
}

/** Text wrapped to a width. */
class MultiLineLabel private constructor(private val font: FontRenderer, private val lines: List<FormattedCharSequence>) {
    fun lineCount(): Int = lines.size

    internal fun draw(x: Int, y: Int, lineHeight: Int, centered: Boolean) {
        for ((i, line) in lines.withIndex()) {
            val left = if (centered) x - font.width(line) / 2 else x
            font.drawStringWithShadow(line.text, left.toFloat(), (y + i * lineHeight).toFloat(), 0xFFFFFF)
        }
    }

    companion object {
        fun create(font: FontRenderer, text: Component, width: Int, maxLines: Int): MultiLineLabel =
            MultiLineLabel(font, font.split(text, width).take(maxLines))
    }
}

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
