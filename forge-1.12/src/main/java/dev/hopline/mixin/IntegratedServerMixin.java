// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.hopline.client.HoplineClient;
import dev.hopline.compat.LanPort;
import dev.hopline.mc.LanServer;
import net.minecraft.server.integrated.IntegratedServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(IntegratedServer.class)
public abstract class IntegratedServerMixin implements LanServer {
    @Unique
    private int hopline$port = -1;

    @Override
    public int hopline$lanPort() {
        return hopline$port;
    }

    /** 1.12.2 always picks the LAN port itself, and forgets it. */
    @WrapOperation(method = "shareToLAN", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/HttpUtil;getSuitableLanPort()I"))
    private int hopline$chooseLanPort(Operation<Integer> original) {
        hopline$port = LanPort.wanted > 0 ? LanPort.wanted : original.call();
        return hopline$port;
    }

    @Inject(method = "init", at = @At("HEAD"))
    private void hopline$beforeInit(CallbackInfoReturnable<Boolean> cir) {
        HoplineClient.onIntegratedServerCreated((IntegratedServer) (Object) this);
    }

    @Inject(method = "init", at = @At("RETURN"))
    private void hopline$afterInit(CallbackInfoReturnable<Boolean> cir) {
        if (Boolean.TRUE.equals(cir.getReturnValue())) HoplineClient.onIntegratedServerStarted((IntegratedServer) (Object) this);
    }

    @Inject(method = "stopServer", at = @At("RETURN"))
    private void hopline$afterStopServer(CallbackInfo ci) {
        HoplineClient.onIntegratedServerStopped((IntegratedServer) (Object) this);
    }
}
