// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import dev.hopline.commands.LivePing;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C0FPacketConfirmTransaction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(NetworkManager.class)
public abstract class NetworkManagerMixin {
    /** The answers of /ping are timed as they arrive: here packets wait for the next tick, up to 50 ms. */
    @Inject(method = "channelRead0(Lio/netty/channel/ChannelHandlerContext;Lnet/minecraft/network/Packet;)V", at = @At("HEAD"), cancellable = true)
    private void hopline$livePing(ChannelHandlerContext context, Packet packet, CallbackInfo ci) {
        if (!(packet instanceof C0FPacketConfirmTransaction)) return;
        C0FPacketConfirmTransaction answer = (C0FPacketConfirmTransaction) packet;
        if (answer.func_149532_c() == 0 && LivePing.onPong(answer.func_149533_d() & 0xFFFF)) ci.cancel();
    }
}
