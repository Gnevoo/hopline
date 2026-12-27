// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import com.mojang.authlib.GameProfile;
import net.minecraft.server.network.ServerLoginPacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The connecting player's profile on the login listener; the field was renamed over versions. */
@Mixin(ServerLoginPacketListenerImpl.class)
public interface HoplineLoginProfileAccessor {
    //? if >=26.4 {
    /*@Accessor("resolvedUserProfile")
    *///?} else if >=1.20.2 {
    @Accessor("authenticatedProfile")
    //?} else {
    /*@Accessor("gameProfile")
    *///?}
    GameProfile hopline$getProfile();
}
