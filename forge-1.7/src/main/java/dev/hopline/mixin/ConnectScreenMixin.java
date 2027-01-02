// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.hopline.client.ConnectLogMask;
import dev.hopline.client.HoplineClient;
import dev.hopline.client.InviteFields;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.client.multiplayer.ServerData;
import org.apache.logging.log4j.Logger;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Any way into a server with an invite as its address ends up here, other mods' menus included. */
@Mixin(GuiConnecting.class)
public abstract class ConnectScreenMixin {
    @Shadow
    @Final
    private GuiScreen field_146374_i;

    @Inject(method = "func_146367_a", at = @At("HEAD"), cancellable = true)
    private void hopline$routeInvite(String host, int port, CallbackInfo ci) {
        ServerData data = Minecraft.getMinecraft().func_147104_D();
        if (data != null && InviteFields.isInvite(data.serverIP)) {
            HoplineClient.openNextTick(() -> InviteFields.join(field_146374_i, data));
            ci.cancel();
        }
    }

    /** The line with the address, which over a direct route is a friend's: see ConnectLogMask, which looks for vanilla's newer one. */
    @WrapWithCondition(method = "func_146367_a", at = @At(value = "INVOKE", target = "Lorg/apache/logging/log4j/Logger;info(Ljava/lang/String;)V", remap = false))
    private boolean hopline$maskAddress(Logger logger, String line) {
        return !ConnectLogMask.isJoinLine(line);
    }
}
