// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.compat.legacy

import net.minecraft.util.text.ITextComponent
import net.minecraft.util.text.TextComponentString
import net.minecraft.util.text.TextComponentTranslation

object Texts {
    @JvmStatic
    fun literal(text: String): ITextComponent = TextComponentString(text)

    @JvmStatic
    fun translatable(key: String, vararg args: Any): ITextComponent = TextComponentTranslation(key, *args)

    @JvmStatic
    fun empty(): ITextComponent = literal("")
}
