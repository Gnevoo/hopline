// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import dev.hopline.util.LogSafe;
//? if fabric || neoforge {
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
//?}
import net.minecraft.network.Connection;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.net.SocketAddress;

/**
 * Before 1.20.2 Connection has no getLoggableAddress(): PlayerList.placeNewPlayer builds the
 * address part of its "logged in" line from connection.getRemoteAddress().toString() itself,
 * which prints the guest's full IP (bug B14). Wrap that toString so the address is masked with
 * LogSafe, as ConnectionLogMixin does from 1.20.2 on. On 1.20.2+ this mixin has no injections.
 */
@Mixin(PlayerList.class)
public abstract class PlayerListLogMixin {

    //? if >=1.19.4 && <1.20.2 && forge {
    /*// Forge 1.19.4-1.20.1 does not bundle MixinExtras, and Forge's patched placeNewPlayer builds the
    // address string via DualStackUtils.getAddressString (vanilla's getRemoteAddress().toString()
    // call is gone there). Replace the stored result: a @Redirect of that call would stop the game
    // when another mod redirects it too.
    @ModifyVariable(method = "placeNewPlayer", at = @At(value = "INVOKE_ASSIGN",
        target = "Lnet/minecraftforge/network/DualStackUtils;getAddressString(Ljava/net/SocketAddress;)Ljava/lang/String;"),
        ordinal = 1)
    private String hopline$maskJoinAddress(String address, Connection connection, ServerPlayer player) {
        return LogSafe.addr(connection.getRemoteAddress());
    }
    *///?}

    //? if <1.19.4 && forge {
    /*@org.spongepowered.asm.mixin.injection.Redirect(method = "placeNewPlayer", at = @At(value = "INVOKE", target = "Ljava/lang/Object;toString()Ljava/lang/String;"))
    private String hopline$maskJoinAddress(Object address) {
        return address instanceof SocketAddress ? LogSafe.addr((SocketAddress) address) : address.toString();
    }
    *///?}

    //? if <1.20.2 && (fabric || neoforge) {
    /*@WrapOperation(method = "placeNewPlayer", at = @At(value = "INVOKE", target = "Ljava/lang/Object;toString()Ljava/lang/String;"))
    private String hopline$maskJoinAddress(Object address, Operation<String> original) {
        if (address instanceof SocketAddress) {
            return LogSafe.addr((SocketAddress) address);
        }
        return original.call(address);
    }
    *///?}
}