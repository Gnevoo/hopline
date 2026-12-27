// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import dev.hopline.client.HoplineClient;
import dev.hopline.client.ui.MenuButtons;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adds "Invite friends" to the pause menu of a singleplayer world (top-left corner). */
@Mixin(PauseScreen.class)
//? if >=1.15 {
public abstract class PauseScreenMixin extends Screen {
    protected PauseScreenMixin(Component title) {
        super(title);
    }
//?} else {
/*// Forge 1.14 loads whatever a mixin extends, too early for the mixins of Screen: this one does not extend it.
public abstract class PauseScreenMixin {
*///?}

    //? if >=1.14 {
    @Shadow
    @Final
    private boolean showPauseMenu;
    //?}

    @Inject(method = "init()V", at = @At("TAIL"))
    private void hopline$addInviteButton(CallbackInfo ci) {
        //? if >=1.14
        if (!showPauseMenu) return;
        Minecraft mc = Minecraft.getInstance();
        if (!HoplineClient.canInvite(mc)) return;
        this.addRenderableWidget(MenuButtons.invite(mc));
    }
}
