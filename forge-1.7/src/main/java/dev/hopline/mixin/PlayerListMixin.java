// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.hopline.players.PlayerHooks;
import dev.hopline.skins.SkinService;
import dev.hopline.util.LogSafe;
import java.net.SocketAddress;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.server.management.ServerConfigurationManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerConfigurationManager.class)
public abstract class PlayerListMixin {
    @Inject(method = "initializeConnectionToPlayer(Lnet/minecraft/network/NetworkManager;Lnet/minecraft/entity/player/EntityPlayerMP;Lnet/minecraft/network/NetHandlerPlayServer;)V", at = @At("TAIL"), remap = false)
    private void hopline$onPlayerJoin(NetworkManager network, EntityPlayerMP player, NetHandlerPlayServer handler, CallbackInfo ci) {
        SkinService.onJoinStatic(player);
        PlayerHooks.firePlayerJoined(player);
    }

    /** The "logged in" line has the player's address (B14). */
    @WrapOperation(method = "initializeConnectionToPlayer(Lnet/minecraft/network/NetworkManager;Lnet/minecraft/entity/player/EntityPlayerMP;Lnet/minecraft/network/NetHandlerPlayServer;)V",
        at = @At(value = "INVOKE", target = "Ljava/lang/Object;toString()Ljava/lang/String;", remap = false), remap = false)
    private String hopline$maskJoinAddress(Object address, Operation<String> original) {
        return address instanceof SocketAddress ? LogSafe.addr((SocketAddress) address) : original.call(address);
    }
}
