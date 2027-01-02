// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import dev.hopline.Hopline;
import dev.hopline.auth.AuthClient;
import dev.hopline.client.HoplineClient;
import dev.hopline.mc.DisconnectReasons;
import dev.hopline.skins.SkinCache;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiDisconnected;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.multiplayer.WorldClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Inject(method = "runTick", at = @At("TAIL"))
    private void hopline$onClientTick(CallbackInfo ci) {
        HoplineClient.tick((Minecraft) (Object) this);
    }

    @Inject(method = "loadWorld(Lnet/minecraft/client/multiplayer/WorldClient;Ljava/lang/String;)V", at = @At("HEAD"))
    private void hopline$onWorldLeft(WorldClient world, String message, CallbackInfo ci) {
        if (world == null) SkinCache.INSTANCE.clear();
    }

    @Inject(method = "displayGuiScreen", at = @At("HEAD"))
    private void hopline$onDisconnectedScreen(GuiScreen screen, CallbackInfo ci) {
        if (!(screen instanceof GuiDisconnected)) return;
        SkinCache.INSTANCE.clear();
        HoplineClient.setLastJoinWasInvite(false);
        String reasonKey = DisconnectReasons.key(((HoplineDisconnectedScreenAccessor) screen).hopline$reason());
        HoplineClient.setLastDisconnectReasonKey(reasonKey);
        Hopline.LOG.info("Disconnected from the server, reason: {}", reasonKey);
        if ("hopline.auth.failed".equals(reasonKey)) {
            AuthClient.INSTANCE.onDisconnectReason("hopline.auth.failed", AuthClient.worldKey());
        }
    }
}
