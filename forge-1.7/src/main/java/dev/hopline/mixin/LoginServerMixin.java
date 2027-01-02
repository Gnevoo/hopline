// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import com.mojang.authlib.GameProfile;
import dev.hopline.players.HoplineIdentity;
import dev.hopline.util.LogSafe;
import dev.hopline.join.TunnelGuests;
import dev.hopline.mc.ReadTimeouts;
import io.netty.channel.EventLoop;
import java.net.SocketAddress;
import net.minecraft.network.NetworkManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.NetHandlerLoginServer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(NetHandlerLoginServer.class)
public abstract class LoginServerMixin {
    @Shadow @Final public NetworkManager field_147333_a;
    @Shadow @Final private MinecraftServer field_147327_f;
    @Shadow private GameProfile field_147337_i;

    @Inject(method = "func_147326_c", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/management/ServerConfigurationManager;allowUserToConnect(Ljava/net/SocketAddress;Lcom/mojang/authlib/GameProfile;)Ljava/lang/String;"))
    private void hopline$remapProfile(CallbackInfo ci) {
        if (field_147337_i != null) field_147337_i = HoplineIdentity.remap(field_147327_f, field_147337_i);
    }

    /** See KeepAliveGraceMixin in the shared sources: guests behind the tunnel get more time. Here the connection itself counts it. */
    @Inject(method = "func_147326_c", at = @At("HEAD"))
    private void hopline$graceBeforeTimeout(CallbackInfo ci) {
        ReadTimeouts.extend(field_147333_a, TunnelGuests.keepAliveMillis(field_147333_a.getSocketAddress(), 0L));
    }

    /**
     * Forge moves the connection on to the game while the network thread may still have to write "login accepted". On
     * a busy computer that packet then no longer fits the connection's state, and the guest is thrown out as they join
     * ("Can't serialize unregistered packet"). So let the network thread finish first: it takes no time when idle.
     */
    @Inject(method = "func_147326_c", at = @At(value = "INVOKE", remap = false,
        target = "Lcpw/mods/fml/common/network/internal/FMLNetworkHandler;fmlServerHandshake(Lnet/minecraft/server/management/ServerConfigurationManager;Lnet/minecraft/network/NetworkManager;Lnet/minecraft/entity/player/EntityPlayerMP;)V"))
    private void hopline$sendLoginFirst(CallbackInfo ci) {
        EventLoop network = field_147333_a.channel().eventLoop();
        if (!network.inEventLoop()) network.submit(() -> {}).awaitUninterruptibly(2000L);
    }

    @Inject(method = "func_147317_d", at = @At("RETURN"), cancellable = true)
    private void hopline$maskAddress(CallbackInfoReturnable<String> cir) {
        SocketAddress remote = field_147333_a.getSocketAddress();
        if (remote != null) cir.setReturnValue(cir.getReturnValue().replace(remote.toString(), LogSafe.addr(remote)));
    }
}
