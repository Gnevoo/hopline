// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import dev.hopline.client.InviteFields;
import dev.hopline.compat.Compat;
import net.minecraft.client.multiplayer.ServerAddress;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerAddress.class)
public abstract class ServerAddressMixin {
    /** An invite must never reach a DNS lookup. */
    @Inject(method = "func_78860_a", at = @At("HEAD"), cancellable = true)
    private static void hopline$noInviteParse(String text, CallbackInfoReturnable<ServerAddress> cir) {
        if (InviteFields.isInvite(text)) cir.setReturnValue(Compat.serverAddress("hopline.invalid", 1));
    }
}
