// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import dev.hopline.forge.MixinCalls;
import dev.hopline.client.HoplineClient;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiIngameMenu.class)
public abstract class PauseScreenMixin extends GuiScreen {
    @Inject(method = "initGui", at = @At("TAIL"))
    private void hopline$addInviteButton(CallbackInfo ci) {
        if (!HoplineClient.canInvite(mc)) return;
        addButton(MixinCalls.inviteButton(mc));
    }
}
