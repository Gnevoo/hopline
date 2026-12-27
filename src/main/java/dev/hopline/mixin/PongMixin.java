// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import dev.hopline.commands.LivePing;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//? if >=1.20.2 {
import net.minecraft.network.protocol.common.ServerboundPongPacket;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
//?} else {
/*import net.minecraft.server.network.ServerGamePacketListenerImpl;
*///?}
//? if >=1.17 && <1.20.2
/*import net.minecraft.network.protocol.game.ServerboundPongPacket;*/

/** Hands the pongs for /ping's own pings to LivePing. */
//? if >=1.20.2 {
@Mixin(ServerCommonPacketListenerImpl.class)
//?} else
/*@Mixin(ServerGamePacketListenerImpl.class)*/
public abstract class PongMixin {
    //? if >=1.17 {
    @Inject(method = "handlePong", at = @At("HEAD"), cancellable = true)
    private void hopline$livePing(ServerboundPongPacket packet, CallbackInfo ci) {
        if (LivePing.onPong(packet.getId())) ci.cancel();
    }
    //?} else {
    /*@Inject(method = "handleContainerAck", at = @At("HEAD"), cancellable = true)
    private void hopline$livePing(net.minecraft.network.protocol.game.ServerboundContainerAckPacket packet, CallbackInfo ci) {
        if (packet.getContainerId() == 0 && LivePing.onPong(packet.getUid() & 0xFFFF)) ci.cancel();
    }
    *///?}
}
