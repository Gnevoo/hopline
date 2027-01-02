// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import dev.hopline.client.InviteFields;
import dev.hopline.mc.EditBox;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiScreenAddServer;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.resources.I18n;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiScreenAddServer.class)
public abstract class EditServerScreenMixin extends GuiScreen {
    @Shadow @Final private ServerData field_146311_h;
    @Shadow private GuiTextField field_146308_f;
    @Shadow private GuiTextField field_146309_g;

    @Inject(method = "initGui", at = @At("TAIL"))
    private void hopline$setupInviteField(CallbackInfo ci) {
        buttonList.add(InviteFields.setupInviteField(new EditBox(field_146308_f), field_146311_h.serverIP));
        hopline$allowInvite();
    }

    @Inject(method = "keyTyped", at = @At("TAIL"))
    private void hopline$acceptInvite(char typed, int key, CallbackInfo ci) {
        InviteFields.stripBeforeInvite(new EditBox(field_146308_f));
        hopline$allowInvite();
    }

    /** An invite brings its own name, so the name may be empty. */
    private void hopline$allowInvite() {
        if (InviteFields.isInvite(field_146308_f.getText())) ((GuiButton) buttonList.get(0)).enabled = true;
    }

    @Inject(method = "actionPerformed", at = @At("HEAD"))
    private void hopline$fillNameFromInvite(GuiButton button, CallbackInfo ci) {
        if (button.id != 0 || !InviteFields.isInvite(field_146308_f.getText())) return;
        String current = field_146309_g.getText();
        if (!current.trim().isEmpty() && !current.equals(I18n.format("selectServer.defaultName"))) return;
        String name = InviteFields.nameOf(field_146308_f.getText());
        field_146309_g.setText(name != null && !name.trim().isEmpty() ? name : "Hopline");
    }
}
