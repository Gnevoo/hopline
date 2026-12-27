// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import dev.hopline.client.HoplineClient;
import dev.hopline.compat.Compat;
import dev.hopline.join.ActiveTunnel;
import net.minecraft.client.multiplayer.ClientHandshakePacketListenerImpl;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A guest without a valid Mojang session joining through a Hopline invite sees vanilla's
 * "Invalid session (Try restarting your game and the launcher)" when the host has non-premium
 * friends off. The failure is decided on the guest in authenticateServer(String), which returns
 * that component; for Hopline joins rewrite it to explain that the world is premium-only.
 */
@Mixin(ClientHandshakePacketListenerImpl.class)
public abstract class HoplineHandshakeMixin {

    @Inject(method = "authenticateServer", at = @At("RETURN"), cancellable = true)
    private void hopline$explainPremiumOnly(String serverId, CallbackInfoReturnable<Component> cir) {
        Component reason = cir.getReturnValue();
        if (reason == null) {
            return;
        }
        if (ActiveTunnel.current() == null && !HoplineClient.getLastJoinWasInvite()) {
            return;
        }
        if (!mentionsInvalidSession(reason)) {
            return;
        }
        cir.setReturnValue(Component.translatable("hopline.join.premium_only"));
    }

    private static boolean mentionsInvalidSession(Component component) {
        if (component == null) {
            return false;
        }
        if ("disconnect.loginFailedInfo.invalidSession".equals(Compat.translationKey(component))) {
            return true;
        }
        for (Object arg : Compat.translationArgs(component)) {
            if (arg instanceof Component && mentionsInvalidSession((Component) arg)) {
                return true;
            }
        }
        for (Component sibling : component.getSiblings()) {
            if (mentionsInvalidSession(sibling)) {
                return true;
            }
        }
        return false;
    }
}
