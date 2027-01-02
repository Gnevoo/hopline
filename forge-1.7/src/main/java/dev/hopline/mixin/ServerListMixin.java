// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import dev.hopline.client.InviteFields;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerList.class)
public abstract class ServerListMixin {
    @Shadow
    public abstract ServerData getServerData(int index);

    @Inject(method = "addServerData", at = @At("HEAD"))
    private void hopline$nameInviteEntry(ServerData data, CallbackInfo ci) {
        InviteFields.nameInviteEntry(data);
    }

    @Inject(method = "removeServerData", at = @At("HEAD"))
    private void hopline$rememberRemoved(int index, CallbackInfo ci) {
        InviteFields.onEntryRemoved(getServerData(index));
    }
}
