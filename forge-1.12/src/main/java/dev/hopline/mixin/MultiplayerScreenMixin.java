// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import dev.hopline.forge.MixinCalls;
import dev.hopline.Hopline;
import dev.hopline.client.InviteFields;
import dev.hopline.join.ActiveTunnel;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiScreenServerList;
import net.minecraft.client.gui.ServerSelectionList;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiMultiplayer.class)
public abstract class MultiplayerScreenMixin extends GuiScreen {
    @Shadow private ServerSelectionList serverListSelector;
    @Shadow private ServerList savedServerList;
    @Shadow private boolean directConnect;

    @Inject(method = "initGui", at = @At("TAIL"))
    private void hopline$onInit(CallbackInfo ci) {
        InviteFields.onServerListOpened(savedServerList);
        serverListSelector.updateOnlineServers(savedServerList);
        ActiveTunnel.closeIfDisconnected(mc.world != null);
        addButton(MixinCalls.settingsButton(this));
    }

    @Inject(method = "connectToServer", at = @At("HEAD"), cancellable = true)
    private void hopline$join(ServerData data, CallbackInfo ci) {
        if (!InviteFields.isInvite(data.serverIP)) return;
        Hopline.LOG.info("Hopline: join requested for an invite entry");
        InviteFields.join(this, data);
        // Still on Direct Connect (the invite was not valid): its button has to keep working.
        if (mc.currentScreen instanceof GuiScreenServerList) directConnect = true;
        ci.cancel();
    }
}
