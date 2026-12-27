// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
//? if <1.15 {
/*import net.minecraft.client.gui.components.AbstractWidget;
import org.spongepowered.asm.mixin.gen.Invoker;
*///?}

/** Adds a button to a screen from outside, for the mixins that cannot extend Screen on Minecraft 1.14. */
@Mixin(Screen.class)
public interface ScreenAccessor {
    //? if <1.15 {
    /*@Invoker("addButton")
    AbstractWidget hopline$addButton(AbstractWidget widget);
    *///?}
}
