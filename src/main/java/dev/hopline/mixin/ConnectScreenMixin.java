// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import dev.hopline.client.InviteFields;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
//? if >=1.20.5
import net.minecraft.client.multiplayer.TransferState;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Safety net for menu mods that replace the Multiplayer screen (Dreams Menu, etc.) and connect to a
 * server entry directly: a invite entry's "address" is an invite, never a host, so route it through
 * the invite's join flow instead of resolving it (which would fail and log the invite).
 */
@Mixin(ConnectScreen.class)
public abstract class ConnectScreenMixin {
    //? if >=1.17 {
    @Inject(method = "startConnecting", at = @At("HEAD"), cancellable = true)
    private static void hopline$routeInvite(Screen parent, Minecraft mc, ServerAddress address, ServerData data,
                                             //? if >=1.20.5 {
                                             boolean quickPlay, TransferState transfer, CallbackInfo ci) {
                                             //?} else if >=1.20 {
                                             /*boolean quickPlay, CallbackInfo ci) {
                                             *///?} else
                                             /*CallbackInfo ci) {*/
        if (data != null && InviteFields.isInvite(data.ip)) {
            InviteFields.join(parent, data);
            ci.cancel();
        }
    }
    //?} else {
    /*@org.spongepowered.asm.mixin.Shadow
    @org.spongepowered.asm.mixin.Final
    private Screen parent;

    // The constructor connects: stop it there, and open the join screen once this one is up.
    @Inject(method = "connect(Ljava/lang/String;I)V", at = @At("HEAD"), cancellable = true)
    private void hopline$routeInvite(String host, int port, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        ServerData data = mc.getCurrentServer();
        if (data != null && InviteFields.isInvite(data.ip)) {
            dev.hopline.client.HoplineClient.openNextTick(() -> InviteFields.join(parent, data));
            ci.cancel();
        }
    }
    *///?}
}
