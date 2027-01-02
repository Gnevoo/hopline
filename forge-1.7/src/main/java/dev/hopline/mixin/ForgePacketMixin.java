// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import cpw.mods.fml.common.network.internal.FMLProxyPacket;
import dev.hopline.Hopline;
import dev.hopline.forge.HoplineForgeAuth;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.INetHandler;
import net.minecraft.network.NetHandlerPlayServer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** What other mods send through Forge's channels also waits until the password is right (see HeldPackets). */
@Mixin(FMLProxyPacket.class)
public abstract class ForgePacketMixin {
    @Shadow(remap = false) @Final private ByteBuf payload;
    @Shadow(remap = false) @Final private String channel;

    @Inject(method = "processPacket", at = @At("HEAD"), cancellable = true)
    private void hopline$holdUntilPassword(INetHandler handler, CallbackInfo ci) {
        if (!(handler instanceof NetHandlerPlayServer)) return;
        EntityPlayerMP player = ((NetHandlerPlayServer) handler).playerEntity;
        // Hopline's own answer, and what Forge needs for the connection itself
        if (!HoplineForgeAuth.isPending(player) || channel.equals(Hopline.MOD_ID) || channel.startsWith("FML") || channel.equals("FORGE")) return;
        FMLProxyPacket self = (FMLProxyPacket) (Object) this;
        if (HoplineForgeAuth.hold(player, payload.readableBytes(), () -> self.processPacket(handler))) ci.cancel();
    }
}
