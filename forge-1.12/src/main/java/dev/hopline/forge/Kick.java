// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.forge;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.text.ITextComponent;

/** Throws a player out with a text their own game translates. Before 1.12 the game only does it with plain text. */
final class Kick {
    private Kick() {}

    static void with(EntityPlayerMP player, ITextComponent reason) {
        player.connection.disconnect(reason);
    }
}
