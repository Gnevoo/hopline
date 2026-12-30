// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
//? if <1.16 {
/*import dev.hopline.client.TypedCommands;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
*///?} else if (forge && >=1.19) || (neoforge && <1.21.2) {
/*import dev.hopline.client.TypedCommands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Style;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
*///?}

/**
 * Stands in for client commands before 1.16, for "copy to clipboard" clicks before 1.15, and for clicked
 * client commands where the loader only runs the typed ones.
 */
@Mixin(Screen.class)
public abstract class ScreenChatMixin {
    //? if <1.16 {
    /*// Everything typed in the chat, and the commands run by clicking on a message.
    @Inject(method = "sendMessage(Ljava/lang/String;Z)V", at = @At("HEAD"), cancellable = true)
    private void hopline$clientCommand(String message, boolean addToHistory, CallbackInfo ci) {
        if (!TypedCommands.run(message)) return;
        if (addToHistory) Minecraft.getInstance().gui.getChat().addRecentChat(message);
        ci.cancel();
    }

    //? if <1.15 {
    /^@Inject(method = "handleComponentClicked", at = @At("HEAD"), cancellable = true)
    private void hopline$copy(Component text, CallbackInfoReturnable<Boolean> cir) {
        String copied = text == null ? null : dev.hopline.compat.Compat.copiedText(text.getStyle().getClickEvent());
        if (copied == null) return;
        Minecraft.getInstance().keyboardHandler.setClipboard(copied);
        cir.setReturnValue(true);
    }
    ^///?}
    *///?} else if (forge && >=1.19) || (neoforge && <1.21.2) {
    /*// These loaders run the client commands that are typed, but send the clicked ones to the server.
    @Inject(method = "handleComponentClicked", at = @At("HEAD"), cancellable = true)
    private void hopline$clickedCommand(Style style, CallbackInfoReturnable<Boolean> cir) {
        ClickEvent click = style == null || Screen.hasShiftDown() ? null : style.getClickEvent();
        if (click == null || click.getAction() != ClickEvent.Action.RUN_COMMAND) return;
        if (TypedCommands.run(click.getValue())) cir.setReturnValue(true);
    }
    *///?}
}
