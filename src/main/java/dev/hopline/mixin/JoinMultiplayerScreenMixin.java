// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import dev.hopline.Hopline;
import dev.hopline.client.InviteFields;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(JoinMultiplayerScreen.class)
//? if >=1.15 {
public abstract class JoinMultiplayerScreenMixin extends Screen {
    protected JoinMultiplayerScreenMixin(Component title) { super(title); }
//?} else {
/*// Forge 1.14 loads whatever a mixin extends, too early for the mixins of Screen: this one does not extend it.
public abstract class JoinMultiplayerScreenMixin {
*///?}

    @Shadow
    protected net.minecraft.client.gui.screens.multiplayer.ServerSelectionList serverSelectionList;

    @Shadow
    private net.minecraft.client.multiplayer.ServerList servers;

    @Unique
    private static long hopline$listChangedAt;

    //? if >=1.14 {
    @Inject(method = "addServerCallback(Z)V", at = @At("HEAD"), require = 0)
    private void hopline$onAddServerCallback(boolean result, CallbackInfo ci) {
        hopline$listChangedAt = System.currentTimeMillis();
    }

    @Inject(method = "editServerCallback(Z)V", at = @At("HEAD"), require = 0)
    private void hopline$onEditServerCallback(boolean result, CallbackInfo ci) {
        hopline$listChangedAt = System.currentTimeMillis();
    }
    //?} else {
    /*// One callback for every screen opened from here.
    @Inject(method = "confirmResult(ZI)V", at = @At("HEAD"))
    private void hopline$onServerCallback(boolean result, int id, CallbackInfo ci) {
        hopline$listChangedAt = System.currentTimeMillis();
    }
    *///?}

    @Inject(method = "init()V", at = @At("TAIL"))
    private void hopline$onInit(CallbackInfo ci) {
        // Show entries added by invite schemes while this screen was in the background.
        if (serverSelectionList != null && servers != null) {
            InviteFields.onServerListOpened(servers);
            serverSelectionList.updateOnlineServers(servers);
        }
        dev.hopline.join.ActiveTunnel.closeIfDisconnected(net.minecraft.client.Minecraft.getInstance().level != null);
        this.addRenderableWidget(dev.hopline.client.ui.MenuButtons.settings((Screen) (Object) this));
    }

    @Inject(method = "join(Lnet/minecraft/client/multiplayer/ServerData;)V", at = @At("HEAD"), cancellable = true)
    private void hopline$join(ServerData data, CallbackInfo ci) {
        if (InviteFields.isInvite(data.ip)) {
            if (System.currentTimeMillis() - hopline$listChangedAt < 750) {
                Hopline.LOG.info("Hopline: ignored a join that arrived right after Add/Edit Server");
                ci.cancel();
                return;
            }
            String caller = "?";
            for (StackTraceElement f : new Throwable().getStackTrace()) {
                String c = f.getClassName();
                // Our handler is merged into the screen's own class, so it is skipped by name.
                if (c.startsWith("dev.hopline") || c.startsWith("java.") || c.startsWith("org.spongepowered") || f.getMethodName().contains("hopline$")) continue;
                caller = c + "." + f.getMethodName() + ":" + f.getLineNumber();
                break;
            }
            Hopline.LOG.info("Hopline: join requested for an invite entry from {}", caller);
            InviteFields.join((JoinMultiplayerScreen) (Object) this, data);
            ci.cancel();
        }
    }
}
