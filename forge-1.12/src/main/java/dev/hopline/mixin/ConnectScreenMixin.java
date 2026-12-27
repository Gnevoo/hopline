// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import dev.hopline.client.HoplineClient;
import dev.hopline.client.InviteFields;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.client.multiplayer.ServerData;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Any way into a server with an invite as its address ends up here, other mods' menus included. */
@Mixin(GuiConnecting.class)
public abstract class ConnectScreenMixin {
    @Shadow
    @Final
    private GuiScreen previousGuiScreen;

    @Inject(method = "connect", at = @At("HEAD"), cancellable = true)
    private void hopline$routeInvite(String host, int port, CallbackInfo ci) {
        ServerData data = Minecraft.getMinecraft().getCurrentServerData();
        if (data != null && InviteFields.isInvite(data.serverIP)) {
            HoplineClient.openNextTick(() -> InviteFields.join(previousGuiScreen, data));
            ci.cancel();
        }
    }
}
