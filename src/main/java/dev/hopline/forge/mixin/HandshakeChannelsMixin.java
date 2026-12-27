// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.forge.mixin;

import org.spongepowered.asm.mixin.Mixin;
//? if >=1.16 {
import net.minecraft.client.Minecraft;

/** Only before 1.16: Forge keeps the guest's channels itself from then on. */
@Mixin(Minecraft.class)
public abstract class HandshakeChannelsMixin {}
//?} else {
/*import dev.hopline.forge.HoplineForgeNet;
import java.util.function.Supplier;
import net.minecraftforge.network.FMLHandshakeHandler;
import net.minecraftforge.network.FMLHandshakeMessages;
import net.minecraftforge.network.NetworkEvent;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/^* A guest's client tells its channels at login and Forge forgets them: Hopline needs to know if its own is there. ^/
@Mixin(value = FMLHandshakeHandler.class, remap = false)
public abstract class HandshakeChannelsMixin {
    @Inject(method = "handleClientModListOnServer", at = @At("HEAD"), remap = false)
    private void hopline$keepChannels(
        FMLHandshakeMessages.C2SModListReply reply, Supplier<NetworkEvent.Context> context, CallbackInfo ci
    ) {
        HoplineForgeNet.rememberChannels(context.get().getNetworkManager(), reply.getChannels().keySet());
    }
}
*///?}
