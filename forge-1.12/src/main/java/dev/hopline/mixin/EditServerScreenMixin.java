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
    @Shadow @Final private ServerData serverData;
    @Shadow private GuiTextField serverIPField;
    @Shadow private GuiTextField serverNameField;

    @Inject(method = "initGui", at = @At("TAIL"))
    private void hopline$setupInviteField(CallbackInfo ci) {
        addButton(InviteFields.setupInviteField(new EditBox(serverIPField), serverData.serverIP));
        hopline$allowInvite();
    }

    @Inject(method = "keyTyped", at = @At("TAIL"))
    private void hopline$acceptInvite(char typed, int key, CallbackInfo ci) {
        InviteFields.stripBeforeInvite(new EditBox(serverIPField));
        hopline$allowInvite();
    }

    /** An invite brings its own name, so the name may be empty. */
    private void hopline$allowInvite() {
        if (InviteFields.isInvite(serverIPField.getText())) buttonList.get(0).enabled = true;
    }

    @Inject(method = "actionPerformed", at = @At("HEAD"))
    private void hopline$fillNameFromInvite(GuiButton button, CallbackInfo ci) {
        if (button.id != 0 || !InviteFields.isInvite(serverIPField.getText())) return;
        String current = serverNameField.getText();
        if (!current.trim().isEmpty() && !current.equals(I18n.format("selectServer.defaultName"))) return;
        String name = InviteFields.nameOf(serverIPField.getText());
        serverNameField.setText(name != null && !name.trim().isEmpty() ? name : "Hopline");
    }
}
