// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import dev.hopline.client.HoplineClient;
import dev.hopline.compat.legacy.Button;
import dev.hopline.compat.legacy.Texts;
import dev.hopline.compat.legacy.Tooltip;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiIngameMenu.class)
public abstract class PauseScreenMixin extends GuiScreen {
    @Inject(method = "initGui", at = @At("TAIL"))
    private void hopline$addInviteButton(CallbackInfo ci) {
        if (!HoplineClient.canInvite(mc)) return;
        buttonList.add(
            Button.builder(Texts.translatable("hopline.invite.button"), btn -> HoplineClient.invite(mc))
                .bounds(5, 5, 110, 20)
                .tooltip(Tooltip.create(Texts.translatable("hopline.invite.button_tooltip")))
                .build()
        );
    }
}
