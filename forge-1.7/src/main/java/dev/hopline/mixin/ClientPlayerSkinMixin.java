// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import dev.hopline.mc.OwnId;
import dev.hopline.skins.SkinCache;
import dev.hopline.skins.SkinEntry;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.UUID;

@Mixin(AbstractClientPlayer.class)
public abstract class ClientPlayerSkinMixin {
    @Inject(method = "getLocationSkin()Lnet/minecraft/util/ResourceLocation;", at = @At("HEAD"), cancellable = true)
    private void hopline$skinTexture(CallbackInfoReturnable<ResourceLocation> cir) {
        AbstractClientPlayer self = (AbstractClientPlayer) (Object) this;
        UUID id = self instanceof EntityPlayerSP ? OwnId.orElse(self.getUniqueID()) : self.getUniqueID();
        SkinEntry skin = SkinCache.skinFor(id);
        if (skin != null) cir.setReturnValue(skin.getTexture());
    }
}
