// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.client.ui

import net.minecraft.client.gui.GuiGraphics
import net.minecraft.network.chat.Component

/**
 * A vanilla yes/no question with the same darkened background as [HoplineScreen], for screens
 * built on Hopline that confirm an action. [callback] receives true for yes and false for no.
 */
class HoplineConfirmScreen(
    callback: it.unimi.dsi.fastutil.booleans.BooleanConsumer,
    title: Component,
    message: Component,
    yes: Component,
    no: Component,
)
//? if >=1.16 {
    : net.minecraft.client.gui.screens.ConfirmScreen(callback, title, message, yes, no)
//?} else if >=1.14 {
/*    : net.minecraft.client.gui.screens.ConfirmScreen(callback, title, message, yes.coloredString, no.coloredString)
*///?} else {
/*    : net.minecraft.client.gui.screens.ConfirmScreen(
        { confirmed, _ -> callback.accept(confirmed) },
        title.coloredString, message.coloredString, yes.coloredString, no.coloredString, 0,
    )
*///?}
{
    //? if >=1.20.2 {
    override fun renderBackground(guiGraphics: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
        super.renderBackground(guiGraphics, mouseX, mouseY, partialTick)
    //?} else if >=1.20 {
    /*override fun renderBackground(guiGraphics: GuiGraphics) {
        super.renderBackground(guiGraphics)
    *///?} else if <1.16 {
    /*// This is the one that draws; the one without a parameter calls it.
    override fun renderBackground(offset: Int) {
        super.renderBackground(offset)
        val guiGraphics = GuiGraphics()
    *///?} else {
    /*override fun renderBackground(poseStack: com.mojang.blaze3d.vertex.PoseStack) {
        super.renderBackground(poseStack)
        val guiGraphics = GuiGraphics(poseStack)
    *///?}
        guiGraphics.fill(0, 0, width, height, HoplineScreen.BACKGROUND_DIM_COLOR)
    }
    // No render() override before 1.20.2: ConfirmScreen.render already draws the background there.
}
