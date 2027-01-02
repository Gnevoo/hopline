// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import dev.hopline.client.HoplineClient;
import dev.hopline.compat.Compat;
import dev.hopline.compat.legacy.Texts;
import dev.hopline.mc.OwnId;
import dev.hopline.join.ActiveTunnel;
import net.minecraft.client.network.NetHandlerLoginClient;
import net.minecraft.network.login.server.S02PacketLoginSuccess;
import net.minecraft.util.IChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(NetHandlerLoginClient.class)
public abstract class LoginClientMixin {
    /** Hosts may give a player another id than their account's; the player's own game never learns it otherwise. */
    @Inject(method = "handleLoginSuccess", at = @At("HEAD"))
    private void hopline$rememberOwnId(S02PacketLoginSuccess packet, CallbackInfo ci) {
        OwnId.set(((LoginSuccessAccessor) packet).hopline$profile().getId());
    }

    @ModifyArg(method = "handleEncryptionRequest", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/network/NetworkManager;closeChannel(Lnet/minecraft/util/IChatComponent;)V"))
    private IChatComponent hopline$explainPremiumOnly(IChatComponent reason) {
        if (ActiveTunnel.current() == null && !HoplineClient.getLastJoinWasInvite()) return reason;
        return hopline$mentionsInvalidSession(reason) ? Texts.translatable("hopline.join.premium_only") : reason;
    }

    private static boolean hopline$mentionsInvalidSession(IChatComponent component) {
        if ("disconnect.loginFailedInfo.invalidSession".equals(Compat.translationKey(component))) return true;
        for (Object arg : Compat.translationArgs(component)) {
            if (arg instanceof IChatComponent && hopline$mentionsInvalidSession((IChatComponent) arg)) return true;
        }
        return false;
    }
}
