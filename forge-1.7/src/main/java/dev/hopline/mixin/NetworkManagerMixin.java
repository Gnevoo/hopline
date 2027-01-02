// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import dev.hopline.commands.LivePing;
import io.netty.channel.ChannelHandlerContext;
import io.netty.util.concurrent.GenericFutureListener;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C0FPacketConfirmTransaction;
import net.minecraft.network.play.server.S32PacketConfirmTransaction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(NetworkManager.class)
public abstract class NetworkManagerMixin {
    @Shadow
    public abstract void scheduleOutboundPacket(Packet packet, GenericFutureListener... listeners);

    /** The answers of /ping are timed as they arrive: here packets wait for the next tick, up to 50 ms. */
    @Inject(method = "channelRead0(Lio/netty/channel/ChannelHandlerContext;Lnet/minecraft/network/Packet;)V", at = @At("HEAD"), cancellable = true)
    private void hopline$livePing(ChannelHandlerContext context, Packet packet, CallbackInfo ci) {
        if (packet instanceof S32PacketConfirmTransaction) {
            // The guest's side: a question of Hopline's own (see LivePing) is answered as the game would, without the wait
            S32PacketConfirmTransaction question = (S32PacketConfirmTransaction) packet;
            short id = question.func_148890_d();
            if (question.func_148889_c() != 0 || question.func_148888_e() || (id & 0xF000) != LivePing.ACK_TAG) return;
            scheduleOutboundPacket(new C0FPacketConfirmTransaction(0, id, true));
            ci.cancel();
        }
        if (!(packet instanceof C0FPacketConfirmTransaction)) return;
        C0FPacketConfirmTransaction answer = (C0FPacketConfirmTransaction) packet;
        if (answer.func_149532_c() == 0 && LivePing.onPong(answer.func_149533_d() & 0xFFFF)) ci.cancel();
    }
}
