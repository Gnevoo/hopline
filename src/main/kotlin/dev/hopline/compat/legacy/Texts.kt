package dev.hopline.compat.legacy

import net.minecraft.network.chat.MutableComponent

/** The text factories Component has from Minecraft 1.19 on. */
object Texts {
    @JvmStatic
    fun literal(text: String): MutableComponent =
        //? if >=1.19 {
        net.minecraft.network.chat.Component.literal(text)
        //?} else
        /*net.minecraft.network.chat.TextComponent(text)*/

    @JvmStatic
    fun translatable(key: String, vararg args: Any): MutableComponent =
        //? if >=1.19 {
        net.minecraft.network.chat.Component.translatable(key, *args)
        //?} else
        /*net.minecraft.network.chat.TranslatableComponent(key, *args)*/

    @JvmStatic
    fun empty(): MutableComponent = literal("")
}
