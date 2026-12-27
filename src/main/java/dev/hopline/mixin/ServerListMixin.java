// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import dev.hopline.client.InviteFields;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * An invite entry added with a generic name (menu mods name it after the "address") gets the
 * world's name; a invite entry the player removes is remembered so it is not added back.
 */
@Mixin(ServerList.class)
public abstract class ServerListMixin {
    //? if >=1.19 {
    @Inject(method = "add(Lnet/minecraft/client/multiplayer/ServerData;Z)V", at = @At("HEAD"))
    private void hopline$nameInviteEntry(ServerData data, boolean hidden, CallbackInfo ci) {
    //?} else {
    /*@Inject(method = "add(Lnet/minecraft/client/multiplayer/ServerData;)V", at = @At("HEAD"))
    private void hopline$nameInviteEntry(ServerData data, CallbackInfo ci) {
    *///?}
        InviteFields.nameInviteEntry(data);
    }

    /** A invite entry the player deletes stays deleted (it is otherwise re-added on every screen open). */
    //? if >=1.14 {
    @Inject(method = "remove(Lnet/minecraft/client/multiplayer/ServerData;)V", at = @At("HEAD"))
    private void hopline$rememberRemoved(ServerData data, CallbackInfo ci) {
    //?} else {
    /*@Inject(method = "remove(I)V", at = @At("HEAD"))
    private void hopline$rememberRemoved(int index, CallbackInfo ci) {
        ServerData data = ((net.minecraft.client.multiplayer.ServerList) (Object) this).get(index);
    *///?}
        InviteFields.onEntryRemoved(data);
    }
}
