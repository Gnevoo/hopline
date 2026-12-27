// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import dev.hopline.auth.AuthClient;
import dev.hopline.client.HoplineClient;
import dev.hopline.skins.SkinCache;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.Screen;
//? if >=1.21
import net.minecraft.network.DisconnectionDetails;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class ClientDisconnectMixin {

    //? if >=1.20.5 {
    @Inject(method = "disconnect(Lnet/minecraft/client/gui/screens/Screen;Z)V", at = @At("HEAD"))
    private void hopline$onClientDisconnect(Screen nextScreen, boolean keepResourcePacks, CallbackInfo ci) {
        SkinCache.INSTANCE.clear();
        if (nextScreen instanceof DisconnectedScreen) {
            HoplineClient.setLastJoinWasInvite(false);
            //? if >=1.21 {
            DisconnectionDetails details = ((HoplineDisconnectedScreenAccessor) nextScreen).hopline$details();
            String reasonKey = dev.hopline.compat.Compat.translationKey(details.reason());
            //?} else
            /*String reasonKey = dev.hopline.compat.Compat.translationKey(((HoplineDisconnectedScreenAccessor) nextScreen).hopline$reason());*/
            HoplineClient.setLastDisconnectReasonKey(reasonKey);
            dev.hopline.Hopline.LOG.info("Disconnected from the server, reason: {}", reasonKey);
            if ("hopline.auth.failed".equals(reasonKey)) {
                AuthClient.INSTANCE.onDisconnectReason("hopline.auth.failed", AuthClient.worldKey());
            }
        }
    }
    //?} else {
    /*// Before 1.20.5 leaving the server shows the disconnect screen through setScreen.
    // Leaving a world (Save & Quit, Disconnect) drops the skins of its players. Not on every
    // setScreen: that ran when opening chat or the inventory and wiped every skin (B42 on 1.20.1).
    //? if >=1.20.2 {
    /^@Inject(method = "disconnect(Lnet/minecraft/client/gui/screens/Screen;)V", at = @At("HEAD"))
    ^///?} else if >=1.14 {
    @Inject(method = "clearLevel(Lnet/minecraft/client/gui/screens/Screen;)V", at = @At("HEAD"))
    //?}
    //? if >=1.14 {
    private void hopline$onClearLevel(Screen nextScreen, CallbackInfo ci) {
    //?} else {
    /^@Inject(method = "setLevel(Lnet/minecraft/client/multiplayer/MultiPlayerLevel;Lnet/minecraft/client/gui/screens/Screen;)V", at = @At("HEAD"))
    private void hopline$onClearLevel(net.minecraft.client.multiplayer.MultiPlayerLevel level, Screen nextScreen, CallbackInfo ci) {
        if (level != null) return;
    ^///?}
        SkinCache.INSTANCE.clear();
    }

    @Inject(method = "setScreen", at = @At("HEAD"))
    private void hopline$onDisconnectedScreen(Screen screen, CallbackInfo ci) {
        if (screen instanceof DisconnectedScreen) {
            SkinCache.INSTANCE.clear();
            HoplineClient.setLastJoinWasInvite(false);
            net.minecraft.network.chat.Component reason = ((HoplineDisconnectedScreenAccessor) screen).hopline$reason();
            String reasonKey = dev.hopline.compat.Compat.translationKey(reason);
            HoplineClient.setLastDisconnectReasonKey(reasonKey);
            dev.hopline.Hopline.LOG.info("Disconnected from the server, reason: {}", reasonKey);
            if ("hopline.auth.failed".equals(reasonKey)) {
                AuthClient.INSTANCE.onDisconnectReason("hopline.auth.failed", AuthClient.worldKey());
            }
        }
    }
    *///?}
}
