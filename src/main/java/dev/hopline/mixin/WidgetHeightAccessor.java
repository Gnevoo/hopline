// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import net.minecraft.client.gui.components.AbstractWidget;
import org.spongepowered.asm.mixin.Mixin;
//? if <1.16
/*import org.spongepowered.asm.mixin.gen.Accessor;*/

/** A widget's height; from Minecraft 1.16 on it has a getter of its own. */
@Mixin(AbstractWidget.class)
public interface WidgetHeightAccessor {
    //? if <1.16 {
    /*@Accessor("height")
    int hopline$height();
    *///?}
}
