// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import dev.hopline.client.InviteFields;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.network.OldServerPinger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(OldServerPinger.class)
public abstract class ServerPingerMixin {
    @Inject(method = "func_147224_a", at = @At("HEAD"), cancellable = true)
    private void hopline$pingServer(ServerData data, CallbackInfo ci) {
        if (InviteFields.isInvite(data.serverIP)) {
            InviteFields.ping(data);
            ci.cancel();
        }
    }
}
