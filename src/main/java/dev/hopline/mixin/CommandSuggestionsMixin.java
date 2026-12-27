// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
//? if <1.16 || (<1.18 && forge) {
/*import com.mojang.brigadier.CommandDispatcher;
import dev.hopline.client.TypedCommands;
import net.minecraft.commands.SharedSuggestionProvider;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
*///?}

/** Completes `/hopline` in the chat box where TypedCommands runs it. */
@Mixin(ClientPacketListener.class)
public abstract class CommandSuggestionsMixin {
    //? if <1.16 || (<1.18 && forge) {
    /*@Shadow private CommandDispatcher<SharedSuggestionProvider> commands;

    @Inject(method = "handleCommands", at = @At("TAIL"))
    private void hopline$addCommand(CallbackInfo ci) {
        commands.register(TypedCommands.tree());
    }
    *///?}
}
