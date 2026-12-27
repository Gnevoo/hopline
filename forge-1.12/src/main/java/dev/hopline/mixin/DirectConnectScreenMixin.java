// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import dev.hopline.client.InviteFields;
import dev.hopline.mc.EditBox;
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
    @Shadow private GuiTextField ipEdit;

    @Inject(method = "initGui", at = @At("TAIL"))
    private void hopline$setupInviteField(CallbackInfo ci) {
        addButton(InviteFields.setupInviteField(new EditBox(ipEdit), mc.gameSettings.lastServer));
        buttonList.get(0).enabled |= InviteFields.isInvite(ipEdit.getText());
    }

    @Inject(method = "keyTyped", at = @At("TAIL"))
    private void hopline$acceptInvite(char typed, int key, CallbackInfo ci) {
        InviteFields.stripBeforeInvite(new EditBox(ipEdit));
    }
}
