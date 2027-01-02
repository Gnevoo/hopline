// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import dev.hopline.forge.IClientCommand;
import net.minecraft.command.CommandHandler;
import net.minecraft.command.ICommand;
import net.minecraft.command.ICommandSender;
import net.minecraftforge.client.ClientCommandHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Forge takes "hopline is fun" for /hopline here: what has no slash is a message for the chat. */
@Mixin(ClientCommandHandler.class)
public abstract class ClientCommandsMixin extends CommandHandler {
    @Inject(method = "executeCommand", at = @At("HEAD"), cancellable = true)
    private void hopline$leaveMessages(ICommandSender sender, String message, CallbackInfoReturnable<Integer> cir) {
        String text = message.trim();
        if (text.startsWith("/")) return;
        ICommand command = getCommands().get(text.split(" ", 2)[0]);
        if (command instanceof IClientCommand && !((IClientCommand) command).allowUsageWithoutPrefix(sender, text)) cir.setReturnValue(0);
    }
}
