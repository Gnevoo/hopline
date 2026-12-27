// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import dev.hopline.skins.SkinCache;
import dev.hopline.skins.SkinEntry;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(NetworkPlayerInfo.class)
public abstract class PlayerInfoSkinMixin {
    @Inject(method = "getLocationSkin", at = @At("HEAD"), cancellable = true)
    private void hopline$skinTexture(CallbackInfoReturnable<ResourceLocation> cir) {
        SkinEntry skin = SkinCache.skinFor(((NetworkPlayerInfo) (Object) this).getGameProfile().getId());
        if (skin != null) cir.setReturnValue(skin.getTexture());
    }

    @Inject(method = "getSkinType", at = @At("HEAD"), cancellable = true)
    private void hopline$skinModel(CallbackInfoReturnable<String> cir) {
        SkinEntry skin = SkinCache.skinFor(((NetworkPlayerInfo) (Object) this).getGameProfile().getId());
        if (skin != null) cir.setReturnValue(skin.getSlim() ? "slim" : "default");
    }
}
