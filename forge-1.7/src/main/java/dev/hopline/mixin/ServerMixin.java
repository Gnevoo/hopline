// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import dev.hopline.Hopline;
import dev.hopline.mc.ServerTasks;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

/** Work for the server thread, as the game itself has from 1.8 on. */
@Mixin(MinecraftServer.class)
public abstract class ServerMixin implements ServerTasks {
    @Shadow private boolean serverStopped;

    @Unique
    private final Queue<Runnable> hopline$tasks = new ConcurrentLinkedQueue<>();
    @Unique
    private volatile Thread hopline$thread;

    @Inject(method = "run", at = @At("HEAD"))
    private void hopline$rememberThread(CallbackInfo ci) {
        hopline$thread = Thread.currentThread();
    }

    @Override
    public void hopline$execute(Runnable task) {
        if (Thread.currentThread() == hopline$thread || serverStopped) task.run();
        else hopline$tasks.add(task);
    }

    @Override
    public void hopline$runTasks() {
        for (Runnable task = hopline$tasks.poll(); task != null; task = hopline$tasks.poll()) {
            try {
                task.run();
            } catch (Exception e) {
                Hopline.LOG.error("A task on the server thread failed", e);
            }
        }
    }
}
