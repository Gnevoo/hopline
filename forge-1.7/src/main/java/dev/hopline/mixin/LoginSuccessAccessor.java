// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import com.mojang.authlib.GameProfile;
import net.minecraft.network.login.server.S02PacketLoginSuccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(S02PacketLoginSuccess.class)
public interface LoginSuccessAccessor {
    @Accessor("field_149602_a")
    GameProfile hopline$profile();
}
