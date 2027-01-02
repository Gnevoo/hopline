// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import dev.hopline.client.InviteFields;
import dev.hopline.mc.EditBox;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiScreenServerList;
import net.minecraft.client.gui.GuiTextField;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiScreenServerList.class)
public abstract class DirectConnectScreenMixin extends GuiScreen {
    @Shadow private GuiTextField field_146302_g;

    @Inject(method = "initGui", at = @At("TAIL"))
    private void hopline$setupInviteField(CallbackInfo ci) {
        buttonList.add(InviteFields.setupInviteField(new EditBox(field_146302_g), mc.gameSettings.lastServer));
        ((GuiButton) buttonList.get(0)).enabled |= InviteFields.isInvite(field_146302_g.getText());
    }

    @Inject(method = "keyTyped", at = @At("TAIL"))
    private void hopline$acceptInvite(char typed, int key, CallbackInfo ci) {
        InviteFields.stripBeforeInvite(new EditBox(field_146302_g));
    }
}
