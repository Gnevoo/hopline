// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.compat.legacy

import net.minecraft.util.ChatComponentText
import net.minecraft.util.ChatComponentTranslation
import net.minecraft.util.IChatComponent

object Texts {
    @JvmStatic
    fun literal(text: String): IChatComponent = ChatComponentText(text)

    @JvmStatic
    fun translatable(key: String, vararg args: Any): IChatComponent = ChatComponentTranslation(key, *args)

    @JvmStatic
    fun empty(): IChatComponent = literal("")
}
