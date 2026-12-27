// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.compat.legacy

import dev.hopline.mixin.WidgetHeightAccessor
import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiComponent
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.renderer.texture.DynamicTexture
import net.minecraft.client.renderer.texture.TextureManager
import net.minecraft.locale.Language
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.network.chat.ClickEvent
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.HoverEvent
import net.minecraft.network.chat.Style
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.MinecraftServer
import net.minecraft.world.Difficulty
import net.minecraft.world.level.dimension.DimensionType
import org.lwjgl.opengl.GL11
import java.nio.file.Path

// Only compiled before Minecraft 1.16 (see build.fabric.gradle.kts). There every text is mutable, screens draw
// without a PoseStack, the font and the widgets take plain strings, and text has 16 colours. The build adds
// `import dev.hopline.compat.legacy.*` to the files that need the extension functions below.

typealias MutableComponent = Component

/** Text ready to draw: here a string with formatting codes. */
typealias FormattedCharSequence = String

@Suppress("UNUSED_PARAMETER")
fun String.Companion.forward(text: String, style: Style): FormattedCharSequence = text

// ---------------------------------------------------------------- texts

/** Like `copy()` from 1.16 on. The method of that name here leaves the style and the appended texts out. */
fun Component.copyAll(): MutableComponent = deepCopy()

/** The closest of the 16 colours a text can have. */
class TextColor private constructor(internal val format: ChatFormatting) {
    companion object {
        @JvmStatic
        fun fromRgb(rgb: Int): TextColor = TextColor(
            ChatFormatting.values().filter { it.color != null }.minByOrNull { distance(it.color!!, rgb) }!!,
        )

        private fun distance(a: Int, b: Int): Int = intArrayOf(16, 8, 0).sumOf { shift ->
            val diff = (a shr shift and 0xFF) - (b shr shift and 0xFF)
            diff * diff
        }
    }
}

fun Style.withColor(color: TextColor): Style = setColor(color.format)

fun Style.withColor(color: ChatFormatting): Style = setColor(color)

fun Style.withUnderlined(underlined: Boolean): Style = setUnderlined(underlined)

fun Style.withClickEvent(event: ClickEvent): Style = setClickEvent(event)

fun Style.withHoverEvent(event: HoverEvent): Style = setHoverEvent(event)

/** The style after a formatting code: a colour clears bold, italic..., and "reset" clears everything. */
fun Style.applyLegacyFormat(format: ChatFormatting): Style = when (format) {
    ChatFormatting.BOLD -> copy().setBold(true)
    ChatFormatting.ITALIC -> copy().setItalic(true)
    ChatFormatting.UNDERLINE -> copy().setUnderlined(true)
    ChatFormatting.STRIKETHROUGH -> copy().setStrikethrough(true)
    ChatFormatting.OBFUSCATED -> copy().setObfuscated(true)
    ChatFormatting.RESET -> Style()
    else -> Style().setColor(format)
}

fun Component.withStyle(style: Style): MutableComponent = setStyle(style)

fun Language.has(key: String): Boolean = exists(key)

// ---------------------------------------------------------------- drawing

/** The part of 1.16's PoseStack the screens use, on OpenGL's own matrix. */
class PoseStack {
    fun pushPose() = GL11.glPushMatrix()

    fun popPose() = GL11.glPopMatrix()

    fun translate(x: Double, y: Double, z: Double) = GL11.glTranslated(x, y, z)
}

/** Minecraft 1.20's drawing helper. */
class GuiGraphics {
    private val pose = PoseStack()

    fun pose(): PoseStack = pose

    fun fill(x1: Int, y1: Int, x2: Int, y2: Int, color: Int) = GuiComponent.fill(x1, y1, x2, y2, color)

    fun drawString(font: Font, text: String, x: Int, y: Int, color: Int, shadow: Boolean) {
        if (shadow) font.drawShadow(text, x.toFloat(), y.toFloat(), color)
        else font.draw(text, x.toFloat(), y.toFloat(), color)
    }

    fun drawString(font: Font, text: Component, x: Int, y: Int, color: Int, shadow: Boolean) =
        drawString(font, text.coloredString, x, y, color, shadow)

    fun drawCenteredString(font: Font, text: String, x: Int, y: Int, color: Int) =
        drawString(font, text, x - font.width(text) / 2, y, color, true)

    fun drawCenteredString(font: Font, text: Component, x: Int, y: Int, color: Int) =
        drawCenteredString(font, text.coloredString, x, y, color)

    /** Clips everything drawn until [disableScissor] to this rectangle (GUI coordinates). */
    fun enableScissor(x1: Int, y1: Int, x2: Int, y2: Int) {
        val window = Minecraft.getInstance().window
        val scale = window.guiScale
        GL11.glEnable(GL11.GL_SCISSOR_TEST)
        GL11.glScissor(
            (x1 * scale).toInt(),
            (window.height - y2 * scale).toInt(),
            ((x2 - x1) * scale).toInt().coerceAtLeast(0),
            ((y2 - y1) * scale).toInt().coerceAtLeast(0),
        )
    }

    fun disableScissor() = GL11.glDisable(GL11.GL_SCISSOR_TEST)

    fun renderTooltip(@Suppress("UNUSED_PARAMETER") font: Font, text: Component, x: Int, y: Int) {
        Tooltips.add(listOf(text.coloredString), x, y)
    }
}

/** Draws the hover text of a screen last: a button drawn after it would cover it. */
internal object Tooltips {
    private var waiting: (() -> Unit)? = null
    private var holding = false

    fun drawLast(screen: () -> Unit) {
        waiting = null
        holding = true
        try {
            screen()
        } finally {
            holding = false
        }
        waiting?.invoke()
        waiting = null
    }

    fun add(lines: List<String>, x: Int, y: Int) {
        if (holding) waiting = { draw(lines, x, y) } else draw(lines, x, y)
    }

    private fun draw(lines: List<String>, x: Int, y: Int) {
        Minecraft.getInstance().screen?.renderTooltip(lines, x, y)
        // Vanilla leaves the light of the inventory's items on: whatever is drawn later would come out dark
        //? if <1.15
        /*com.mojang.blaze3d.platform.GlStateManager.disableLighting()*/
    }
}

fun Font.width(text: Component): Int = width(text.coloredString)

fun Font.split(text: Component, maxWidth: Int): List<FormattedCharSequence> = split(text.coloredString, maxWidth)

fun Font.plainSubstrByWidth(text: String, maxWidth: Int): String = substrByWidth(text, maxWidth)

/** 1.16's wrapped text. */
class MultiLineLabel private constructor(private val font: Font, private val lines: List<String>) {
    val lineCount: Int get() = lines.size

    fun renderCentered(@Suppress("UNUSED_PARAMETER") pose: PoseStack, x: Int, y: Int, lineHeight: Int, color: Int): Int =
        draw(y, lineHeight, color) { x - font.width(it) / 2 }

    fun renderLeftAligned(@Suppress("UNUSED_PARAMETER") pose: PoseStack, x: Int, y: Int, lineHeight: Int, color: Int): Int =
        draw(y, lineHeight, color) { x }

    private fun draw(top: Int, lineHeight: Int, color: Int, left: (String) -> Int): Int {
        var y = top
        for (line in lines) {
            font.drawShadow(line, left(line).toFloat(), y.toFloat(), color)
            y += lineHeight
        }
        return y
    }

    companion object {
        @JvmStatic
        @JvmOverloads
        fun create(font: Font, text: Component, width: Int, maxLines: Int = Int.MAX_VALUE): MultiLineLabel =
            MultiLineLabel(font, font.split(text, width).take(maxLines))

        @JvmField
        val EMPTY: MultiLineLabel = MultiLineLabel(Minecraft.getInstance().font, emptyList())
    }
}

// ---------------------------------------------------------------- widgets

typealias EditBox = net.minecraft.client.gui.components.EditBox

/** Vanilla's text box, named with a text as from 1.16 on. */
fun EditBox(font: Font, x: Int, y: Int, width: Int, height: Int, label: Component): EditBox =
    //? if >=1.14 {
    EditBox(font, x, y, width, height, label.coloredString)
    //?} else
    /*net.minecraft.client.gui.components.EditBox(0, font, x, y, width, height)*/

//? if <1.14 {
/*/^* `setResponder` with only the text; the build renames the calls. ^/
fun EditBox.onText(action: (String) -> Unit) = setResponder { _, text -> action(text) }

fun FriendlyByteBuf.readUtf(): String = readUtf(Short.MAX_VALUE.toInt())
*///?}

/** Adds buttons to a screen from a mixin that does not extend it (see DECISIONS.md, Forge 1.14.4). */
object ScreenButtons {
    //? if <1.15 {
    /*@JvmStatic
    fun <T : AbstractWidget> add(screen: Any, button: T): T {
        (screen as dev.hopline.mixin.ScreenAccessor).`hopline$addButton`(button)
        return button
    }
    *///?}
}

//? if >=1.14 {
/** Every widget has a height, but only its own class may read it here. */
val AbstractWidget.height: Int get() = (this as WidgetHeightAccessor).`hopline$height`()

@JvmName("heightOf")
fun AbstractWidget.getHeight(): Int = height
//?}

/** Vanilla's button with the builder and wrapped tooltip it has from Minecraft 1.19.3 on. */
class Button private constructor(
    x: Int,
    y: Int,
    width: Int,
    height: Int,
    label: Component,
    private val hover: Tooltip?,
    press: Press,
)
//? if >=1.14 {
    : net.minecraft.client.gui.components.Button(x, y, width, height, label.coloredString, OnPress { press.onPress(it as Button) })
//?} else
/*    : AbstractWidget(0, x, y, width, height, label.coloredString)*/
{
    fun interface Press {
        fun onPress(button: Button)
    }

    var message: Component = label
        @JvmName("label") get
        @JvmName("label")
        set(value) {
            field = value
            //? if >=1.14 {
            super.setMessage(value.coloredString)
            //?} else
            /*(this as AbstractWidget).message = value.coloredString*/
        }

    //? if <1.14 {
    /*private val press = press

    override fun onClick(mouseX: Double, mouseY: Double) = press.onPress(this)

    override fun render(mouseX: Int, mouseY: Int, delta: Float) {
        super.render(mouseX, mouseY, delta)
        if (visible && isHovered) renderToolTip(mouseX, mouseY)
    }

    private fun renderToolTip(mouseX: Int, mouseY: Int) {
    *///?} else
    override fun renderToolTip(mouseX: Int, mouseY: Int) {
        val text = hover?.text ?: return
        val mc = Minecraft.getInstance()
        // Focused with the keyboard: next to the button, as the mouse may be anywhere.
        val overButton = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height
        Tooltips.add(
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

/** Minecraft 1.19.3's hover text of a widget. */
class Tooltip private constructor(internal val text: Component) {
    companion object {
        @JvmStatic
        fun create(text: Component): Tooltip = Tooltip(text)
    }
}

// ---------------------------------------------------------------- worlds

/** Where a world keeps its files. */
class LevelResource private constructor(internal val name: String) {
    companion object {
        @JvmField val ROOT = LevelResource("")
        @JvmField val PLAYER_DATA_DIR = LevelResource("playerdata")
        @JvmField val LEVEL_DATA_FILE = LevelResource("level.dat")
    }
}

fun MinecraftServer.getWorldPath(resource: LevelResource): Path =
    storageSource.baseDir.resolve(levelIdName).resolve(resource.name).normalize()

//? if <1.14 {
/*/^* The folder with the worlds. ^/
val net.minecraft.world.level.storage.LevelStorageSource.baseDir: Path get() = getLevelPath("")

/^* A widget with a text box inside: Tab reaches it, as it does the game's own. ^/
interface TextInput {
    val reachable: Boolean
}

/^* The text box that [keyCode] moves to, or null when it is not Tab: 1.13 leaves that to each screen. ^/
fun nextTextBox(
    widgets: List<net.minecraft.client.gui.components.events.GuiEventListener>,
    current: net.minecraft.client.gui.components.events.GuiEventListener?,
    keyCode: Int,
): net.minecraft.client.gui.components.events.GuiEventListener? {
    if (keyCode != org.lwjgl.glfw.GLFW.GLFW_KEY_TAB) return null
    val boxes = widgets.filter {
        (it as? net.minecraft.client.gui.components.EditBox)?.isVisible ?: (it as? TextInput)?.reachable ?: false
    }
    if (boxes.isEmpty()) return null
    val step = if (net.minecraft.client.gui.screens.Screen.hasShiftDown()) -1 else 1
    val at = boxes.indexOf(current)
    return boxes[if (at < 0) 0 else Math.floorMod(at + step, boxes.size)]
}

/^* Runs [action] on the server's thread. ^/
fun MinecraftServer.submit(action: Runnable): java.util.concurrent.CompletableFuture<Void> =
    java.util.concurrent.CompletableFuture.runAsync(action, java.util.concurrent.Executor { execute(it) })
*///?}

class WorldData internal constructor(private val server: MinecraftServer) {
    val difficulty: Difficulty get() = server.getLevel(DimensionType.OVERWORLD).levelData.difficulty
    val levelName: String get() = server.levelName
}

val MinecraftServer.worldData: WorldData get() = WorldData(this)

/** Forgets the texture and deletes it. */
fun TextureManager.closeTexture(location: ResourceLocation) {
    val texture = getTexture(location) as? DynamicTexture ?: return
    texture.close()
    texture.releaseId()
}
