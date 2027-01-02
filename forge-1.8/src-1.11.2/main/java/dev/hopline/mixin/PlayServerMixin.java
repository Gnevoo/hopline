// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import dev.hopline.commands.LivePing;
import dev.hopline.forge.HoplineForgeAuth;
import io.netty.buffer.Unpooled;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.client.CPacketConfirmTransaction;
import net.minecraft.network.play.client.CPacketCustomPayload;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(NetHandlerPlayServer.class)
public abstract class PlayServerMixin {
    @Shadow public EntityPlayerMP player;

    @Inject(method = "processConfirmTransaction", at = @At("HEAD"), cancellable = true)
    private void hopline$livePing(CPacketConfirmTransaction packet, CallbackInfo ci) {
        if (packet.getWindowId() == 0 && LivePing.onPong(packet.getUid() & 0xFFFF)) ci.cancel();
    }

    /** Nothing a player does counts until the password is right. */
    @Inject(method = {
        "processPlayer", "processVehicleMove", "processPlayerDigging", "processTryUseItemOnBlock", "processTryUseItem",
        "processUseEntity", "processChatMessage", "processEntityAction", "processClickWindow",
        "processEnchantItem", "processCreativeInventoryAction", "processUpdateSign", "processClientStatus",
        "processPlayerAbilities", "handleSpectate", "processSteerBoat",
    }, at = @At("HEAD"), cancellable = true)
    private void hopline$freezeUntilPassword(CallbackInfo ci) {
        if (HoplineForgeAuth.isPending(player)) ci.cancel();
    }

    /** What other mods send waits until then (see HeldPackets). Hopline's own answer comes through Forge's channels, not here. */
    @Inject(method = "processCustomPayload", at = @At("HEAD"), cancellable = true)
    private void hopline$holdUntilPassword(CPacketCustomPayload packet, CallbackInfo ci) {
        if (!HoplineForgeAuth.isPending(player)) return;
        NetHandlerPlayServer self = (NetHandlerPlayServer) (Object) this;
        PacketBuffer data = new PacketBuffer(Unpooled.copiedBuffer(packet.getBufferData()));
        CPacketCustomPayload copy = new CPacketCustomPayload(packet.getChannelName(), data);
        if (HoplineForgeAuth.hold(player, data.readableBytes(), () -> self.processCustomPayload(copy))) ci.cancel();
    }
}
