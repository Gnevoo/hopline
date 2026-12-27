// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

//? if fabric || neoforge {
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
//?}
import dev.hopline.client.TabHeads;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Minecraft only draws player heads in the Tab list on encrypted (online-mode) connections. Worlds open to
 * non-premium players are not, but Hopline sends everyone's skin there: show the heads too. See TabHeads.
 */
@Mixin(PlayerTabOverlay.class)
public abstract class PlayerTabOverlayMixin {
    //? if forge {
    /*// Forge 1.20.1 does not bundle MixinExtras: redirect the call with core Mixin.
    @Redirect(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/Connection;isEncrypted()Z"))
    private boolean hopline$showHeads(net.minecraft.network.Connection connection) {
        return TabHeads.shown(connection.isEncrypted());
    }
    *///?} else {
    @ModifyExpressionValue(
        //? if >=26.4 {
        /*method = "extractContents", // 26.4 moved the list drawing out of extractRenderState
        *///?} else if >=26.1 {
        /*method = "extractRenderState",
        *///?} else
        method = "render",
        //? if >=26.2 {
        /*at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;onlineMode()Z")
        *///?} else
        at = @At(value = "INVOKE", target = "Lnet/minecraft/network/Connection;isEncrypted()Z")
    )
    private boolean hopline$showHeads(boolean encrypted) {
        return TabHeads.shown(encrypted);
    }
    //?}
}
