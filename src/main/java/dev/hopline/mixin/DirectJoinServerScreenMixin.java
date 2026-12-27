// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import dev.hopline.client.InviteFields;
//? if >=1.14
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.DirectJoinServerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lets "Direct Connection" accept a pasted invite code (vanilla treats it as an invalid address). */
@Mixin(DirectJoinServerScreen.class)
//? if >=1.15 {
public abstract class DirectJoinServerScreenMixin extends net.minecraft.client.gui.screens.Screen {
    protected DirectJoinServerScreenMixin(net.minecraft.network.chat.Component title) { super(title); }
//?} else {
/*// Forge 1.14 loads whatever a mixin extends, too early for the mixins of Screen: this one does not extend it.
public abstract class DirectJoinServerScreenMixin {
*///?}

    @Inject(method = "init()V", at = @At("TAIL"))
    private void hopline$setupInviteField(CallbackInfo ci) {
        if (ipEdit != null) this.addRenderableWidget(InviteFields.setupInviteField(ipEdit, net.minecraft.client.Minecraft.getInstance().options.lastMpIp));
        // Before 1.19.4 vanilla focuses the box twice, which toggles it off: pasting did nothing until it was clicked.
        //? if <1.19.4
        /*if (ipEdit != null) ipEdit.setFocus(true);*/
    }

    //? if >=1.15
    @Shadow @org.spongepowered.asm.mixin.Final private net.minecraft.client.gui.screens.Screen lastScreen;

    /**
     * Join straight into the invite's join flow: on 1.20.1 vanilla's own path (callback, hidden server-list
     * entry, join) never reached it, and the button did nothing.
     */
    @Inject(method = "onSelect()V", at = @At("HEAD"), cancellable = true)
    private void hopline$joinInvite(CallbackInfo ci) {
        if (ipEdit == null || !InviteFields.isInvite(ipEdit.getValue())) return;
        String invite = ipEdit.getValue().trim();
        String name = InviteFields.nameOf(invite);
        //? if <1.15
        /*net.minecraft.client.gui.screens.Screen lastScreen = new net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen(new net.minecraft.client.gui.screens.TitleScreen());*/
        InviteFields.join(lastScreen, dev.hopline.compat.Compat.otherServerData(name != null ? name : "Hopline", invite));
        ci.cancel();
    }

    //? if >=1.14 {
    @Shadow private Button selectButton;
    //?} else
    /*@Shadow private net.minecraft.client.gui.components.AbstractWidget selectButton;*/
    @Shadow private EditBox ipEdit;

    @Inject(method = "updateSelectButtonStatus()V", at = @At("TAIL"))
    private void hopline$acceptInvite(CallbackInfo ci) {
        if (ipEdit != null) InviteFields.stripBeforeInvite(ipEdit);
        if (selectButton != null && ipEdit != null && InviteFields.isInvite(ipEdit.getValue())) {
            selectButton.active = true;
        }
    }
}
