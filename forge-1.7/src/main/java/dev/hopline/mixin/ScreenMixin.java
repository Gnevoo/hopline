// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import dev.hopline.compat.legacy.Button;
import net.minecraft.client.gui.GuiScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** Tooltips of Hopline's buttons in the game's own screens: 1.7.10 gives buttons no moment to draw them. */
@Mixin(GuiScreen.class)
public abstract class ScreenMixin {
    @Shadow protected List buttonList;

    @Inject(method = "drawScreen", at = @At("TAIL"))
    private void hopline$drawTooltips(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        for (Object button : buttonList) if (button instanceof Button) ((Button) button).drawTooltip(mouseX, mouseY);
    }
}
