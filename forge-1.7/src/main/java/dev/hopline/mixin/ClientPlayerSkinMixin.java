// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import dev.hopline.skins.SkinCache;
import dev.hopline.skins.SkinEntry;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayer.class)
public abstract class ClientPlayerSkinMixin {
    @Inject(method = "getLocationSkin()Lnet/minecraft/util/ResourceLocation;", at = @At("HEAD"), cancellable = true)
    private void hopline$skinTexture(CallbackInfoReturnable<ResourceLocation> cir) {
        SkinEntry skin = SkinCache.skinFor(((AbstractClientPlayer) (Object) this).getUniqueID());
        if (skin != null) cir.setReturnValue(skin.getTexture());
    }
}
