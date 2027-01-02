// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mc

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.FontRenderer
import net.minecraft.client.gui.GuiButton
import net.minecraft.client.gui.GuiScreen
import net.minecraft.client.gui.GuiTextField
import net.minecraft.util.ResourceLocation
import org.lwjgl.opengl.GL11
import java.util.ArrayDeque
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
    listFormattedStringToWidth(text.formattedText, width).map { FormattedCharSequence(it as String) }

// Kotlin finds the fields of a class first, so these are only for the names 1.7.10 lacks.
var GuiButton.x: Int
    get() = xPosition
    set(value) {
        xPosition = value
    }
var GuiButton.y: Int
    get() = yPosition
    set(value) {
        yPosition = value
    }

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
    GuiButton(WidgetIds.next(), input.xPosition, input.yPosition, input.width, input.height, "") {

    constructor(font: FontRenderer, x: Int, y: Int, width: Int, height: Int, @Suppress("UNUSED_PARAMETER") label: Component) :
        this(GuiTextField(font, x, y, width, height))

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

    override fun drawButton(mc: Minecraft, mouseX: Int, mouseY: Int) {
        if (!visible) return
        input.drawTextBox()
        val text = hint ?: return
        if (input.text.isEmpty()) mc.fontRenderer.drawStringWithShadow(text, xPosition + 4, yPosition + (height - 8) / 2, 0x808080)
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
            font.drawStringWithShadow(line.text, left, y + i * lineHeight, 0xFFFFFF)
        }
    }

    companion object {
        fun create(font: FontRenderer, text: Component, width: Int, maxLines: Int): MultiLineLabel =
            MultiLineLabel(font, font.split(text, width).take(maxLines))
    }
}

/** A notice with a title and up to two lines of text, in the place and with the looks of an achievement. */
class SystemToast private constructor(private val title: Component, body: Component) {
    enum class SystemToastIds { TUTORIAL_HINT }

    private val lines = Minecraft.getMinecraft().fontRenderer.split(body, TEXT_WIDTH).take(2)
    private var since = 0L

    /** False once its time is over. */
    private fun draw(mc: Minecraft, screenWidth: Int, y: Int, now: Long): Boolean {
        if (since == 0L) since = now
        val shown = now - since
        if (shown >= SHOWN_MILLIS) return false
        // In from the right and out again
        val out = maxOf(0L, SLIDE_MILLIS - shown, shown - (SHOWN_MILLIS - SLIDE_MILLIS)).toInt() * WIDTH / SLIDE_MILLIS.toInt()
        val x = screenWidth - WIDTH + out
        GL11.glColor4f(1f, 1f, 1f, 1f)
        GL11.glEnable(GL11.GL_TEXTURE_2D)
        mc.textureManager.bindTexture(BACKGROUND)
        mc.ingameGUI.drawTexturedModalRect(x, y, 96, 202, WIDTH, HEIGHT)
        val font = mc.fontRenderer
        val top = y + if (lines.size > 1) 3 else 7
        font.drawString(font.trimStringToWidth(title.unformattedText, TEXT_WIDTH), x + 7, top, 0xFFFF55)
        for ((i, line) in lines.withIndex()) font.drawString(line.text, x + 7, top + (i + 1) * (if (lines.size > 1) 9 else 11), 0xFFFFFF)
        return true
    }

    companion object {
        private const val SHOWN_MILLIS = 6_000L
        private const val SLIDE_MILLIS = 400L
        private const val WIDTH = 160
        private const val HEIGHT = 32
        private const val TEXT_WIDTH = 146
        private const val MAX_SHOWN = 5
        private val BACKGROUND = ResourceLocation("textures/gui/achievement/achievement_background.png")
        private val toasts = ArrayDeque<SystemToast>()

        @JvmStatic
        @Suppress("UNUSED_PARAMETER")
        fun add(sink: ToastSink, id: SystemToastIds, title: Component, body: Component) = Minecraft.getMinecraft().execute {
            toasts.add(SystemToast(title, body))
        }

        /** Draws the ones on show over everything else; called after each frame. */
        @JvmStatic
        fun drawAll(mc: Minecraft) {
            if (toasts.isEmpty() || mc.gameSettings.hideGUI && mc.theWorld != null && mc.currentScreen == null) return
            val width = net.minecraft.client.gui.ScaledResolution(mc, mc.displayWidth, mc.displayHeight).scaledWidth
            val now = Minecraft.getSystemTime()
            GL11.glPushAttrib(GL11.GL_ENABLE_BIT or GL11.GL_COLOR_BUFFER_BIT or GL11.GL_DEPTH_BUFFER_BIT or GL11.GL_CURRENT_BIT)
            mc.entityRenderer.setupOverlayRendering()
            GL11.glDisable(GL11.GL_DEPTH_TEST)
            GL11.glDisable(GL11.GL_LIGHTING)
            GL11.glEnable(GL11.GL_ALPHA_TEST)
            var y = 0
            val each = toasts.iterator()
            var left = MAX_SHOWN
            while (left-- > 0 && each.hasNext()) {
                if (each.next().draw(mc, width, y, now)) y += HEIGHT else each.remove()
            }
            GL11.glPopAttrib()
        }
    }
}

/** What a toast is added to: 1.7.10 has no such thing, so Hopline draws its own. */
object ToastSink
