// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import dev.hopline.forge.HoplineForgeAuth;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.play.client.C17PacketCustomPayload;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(NetHandlerPlayServer.class)
public abstract class PlayServerMixin {
    @Shadow public EntityPlayerMP playerEntity;

    /** Nothing a player does counts until the password is right. */
    @Inject(method = {
        "processInput", "processPlayer", "processPlayerDigging", "processPlayerBlockPlacement", "processUseEntity",
        "processChatMessage", "processEntityAction", "processClickWindow", "processEnchantItem",
        "processCreativeInventoryAction", "processUpdateSign", "processClientStatus", "processPlayerAbilities",
    }, at = @At("HEAD"), cancellable = true)
    private void hopline$freezeUntilPassword(CallbackInfo ci) {
        if (HoplineForgeAuth.isPending(playerEntity)) ci.cancel();
    }

    @Inject(method = "processClientSettings", at = @At("TAIL"))
    private void hopline$clientReady(CallbackInfo ci) {
        HoplineForgeAuth.onClientReady(playerEntity);
    }

    /** What other mods send waits until then (see HeldPackets). Forge's own channels do not pass here: see ForgePacketMixin. */
    @Inject(method = "processVanilla250Packet", at = @At("HEAD"), cancellable = true)
    private void hopline$holdUntilPassword(C17PacketCustomPayload packet, CallbackInfo ci) {
        if (!HoplineForgeAuth.isPending(playerEntity)) return;
        NetHandlerPlayServer self = (NetHandlerPlayServer) (Object) this;
        if (HoplineForgeAuth.hold(playerEntity, packet.func_149558_e().length, () -> self.processVanilla250Packet(packet))) ci.cancel();
    }
}
