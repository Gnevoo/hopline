// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import dev.hopline.client.HoplineClient;
import dev.hopline.compat.Compat;
import dev.hopline.compat.legacy.Texts;
import dev.hopline.join.ActiveTunnel;
import net.minecraft.client.network.NetHandlerLoginClient;
import net.minecraft.util.text.ITextComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(NetHandlerLoginClient.class)
public abstract class LoginClientMixin {
    @ModifyArg(method = "handleEncryptionRequest", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/network/NetworkManager;closeChannel(Lnet/minecraft/util/text/ITextComponent;)V"))
    private ITextComponent hopline$explainPremiumOnly(ITextComponent reason) {
        if (ActiveTunnel.current() == null && !HoplineClient.getLastJoinWasInvite()) return reason;
        return hopline$mentionsInvalidSession(reason) ? Texts.translatable("hopline.join.premium_only") : reason;
    }

    private static boolean hopline$mentionsInvalidSession(ITextComponent component) {
        if ("disconnect.loginFailedInfo.invalidSession".equals(Compat.translationKey(component))) return true;
        for (Object arg : Compat.translationArgs(component)) {
            if (arg instanceof ITextComponent && hopline$mentionsInvalidSession((ITextComponent) arg)) return true;
        }
        return false;
    }
}
