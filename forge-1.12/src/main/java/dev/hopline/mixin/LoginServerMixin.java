package dev.hopline.mixin;

import com.mojang.authlib.GameProfile;
import dev.hopline.players.HoplineIdentity;
import dev.hopline.util.LogSafe;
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
    @Shadow @Final public NetworkManager networkManager;
    @Shadow @Final private MinecraftServer server;
    @Shadow private GameProfile loginGameProfile;

    @Inject(method = "tryAcceptPlayer", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/management/PlayerList;allowUserToConnect(Ljava/net/SocketAddress;Lcom/mojang/authlib/GameProfile;)Ljava/lang/String;"))
    private void hopline$remapProfile(CallbackInfo ci) {
        if (loginGameProfile != null) loginGameProfile = HoplineIdentity.remap(server, loginGameProfile);
    }

    @Inject(method = "getConnectionInfo", at = @At("RETURN"), cancellable = true)
    private void hopline$maskAddress(CallbackInfoReturnable<String> cir) {
        SocketAddress remote = networkManager.getRemoteAddress();
        if (remote != null) cir.setReturnValue(cir.getReturnValue().replace(remote.toString(), LogSafe.addr(remote)));
    }
}
