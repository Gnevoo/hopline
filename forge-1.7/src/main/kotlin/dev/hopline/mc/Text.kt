// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mc

import net.minecraft.event.ClickEvent
import net.minecraft.event.HoverEvent
import net.minecraft.util.EnumChatFormatting
import net.minecraft.util.IChatComponent
import net.minecraft.util.StatCollector

// Modern names for 1.7.10's text classes (see names.txt).

typealias Component = IChatComponent
typealias ChatFormatting = EnumChatFormatting
typealias Style = net.minecraft.util.ChatStyle

val IChatComponent.string: String get() = unformattedText

fun IChatComponent.copy(): IChatComponent = createCopy()
fun IChatComponent.append(other: IChatComponent): IChatComponent = appendSibling(other)
fun IChatComponent.append(text: String): IChatComponent = appendText(text)
fun IChatComponent.withStyle(color: EnumChatFormatting): IChatComponent = withStyle { it.withColor(color) }
fun IChatComponent.withStyle(change: (Style) -> Style): IChatComponent = setChatStyle(change(chatStyle))

private fun Style.with(change: Style.() -> Unit): Style = createShallowCopy().apply(change)

fun Style.withColor(color: EnumChatFormatting): Style = with { setColor(color) }
fun Style.withColor(color: TextColor): Style = with { setColor(color.nearest) }
fun Style.withUnderlined(on: Boolean): Style = with { setUnderlined(on) }
fun Style.withClickEvent(event: ClickEvent): Style = with { setChatClickEvent(event) }
fun Style.withHoverEvent(event: HoverEvent): Style = with { setChatHoverEvent(event) }

/** 1.7.10 has the 16 chat colours only: any other one becomes the nearest of them. */
class TextColor private constructor(val nearest: EnumChatFormatting) {
    companion object {
        private val RGB = intArrayOf(
            0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
            0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF,
        )

        @JvmStatic
        fun fromRgb(rgb: Int): TextColor {
            val index = RGB.indices.minByOrNull { i -> (0..16 step 8).sumOf { s -> val d = (RGB[i] shr s and 0xFF) - (rgb shr s and 0xFF); d * d } }!!
            return TextColor(EnumChatFormatting.values()[index])
        }
    }
}

/** A line ready to draw; formatting codes included. */
class FormattedCharSequence(val text: String) {
    companion object {
        @JvmStatic
        fun forward(text: String, @Suppress("UNUSED_PARAMETER") style: Style?): FormattedCharSequence = FormattedCharSequence(text)
    }
}

object I18n {
    @JvmStatic
    fun get(key: String, vararg args: Any): String = net.minecraft.client.resources.I18n.format(key, *args)
}

object Language {
    fun getInstance(): Language = this
    fun has(key: String): Boolean = StatCollector.canTranslate(key)
}
