// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import net.minecraft.client.gui.GuiDisconnected;
import net.minecraft.util.text.ITextComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(GuiDisconnected.class)
public interface HoplineDisconnectedScreenAccessor {
    @Accessor("message")
    ITextComponent hopline$reason();
}
