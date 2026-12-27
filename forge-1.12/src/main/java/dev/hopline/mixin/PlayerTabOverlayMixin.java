// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import dev.hopline.client.TabHeads;
import net.minecraft.client.gui.GuiPlayerTabOverlay;
import net.minecraft.network.NetworkManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Player heads in the Tab list also without encryption: Hopline syncs everyone's skin. */
@Mixin(GuiPlayerTabOverlay.class)
public abstract class PlayerTabOverlayMixin {
    @Redirect(method = "renderPlayerlist", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/NetworkManager;isEncrypted()Z"))
    private boolean hopline$showHeads(NetworkManager connection) {
        return TabHeads.shown(connection.isEncrypted());
    }
}
