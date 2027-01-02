// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.NetworkSystem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A fault of 1.7.10, fixed in 1.8: a server tick between the moment a guest's connection is listed and the moment it
 * opens takes it for a closed one and forgets it. The guest then stays at "Logging in..." until the time runs out.
 */
@Mixin(NetworkSystem.class)
public abstract class NetworkSystemMixin {
    @WrapOperation(method = "networkTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/NetworkManager;isChannelOpen()Z"))
    private boolean hopline$keepOpening(NetworkManager connection, Operation<Boolean> original) {
        return connection.channel() == null || original.call(connection);
    }

    @WrapWithCondition(method = "networkTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/NetworkManager;processReceivedPackets()V"))
    private boolean hopline$onlyOnceOpen(NetworkManager connection) {
        return connection.channel() != null;
    }
}
