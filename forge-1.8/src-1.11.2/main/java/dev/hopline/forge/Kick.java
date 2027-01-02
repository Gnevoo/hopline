// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.forge;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketDisconnect;
import net.minecraft.util.text.ITextComponent;

/** Throws a player out with a text their own game translates: the game's own method only takes plain text here. */
final class Kick {
    private Kick() {}

    static void with(EntityPlayerMP player, ITextComponent reason) {
        NetworkManager network = player.connection.netManager;
        network.sendPacket(new SPacketDisconnect(reason), future -> network.closeChannel(reason));
        network.disableAutoRead();
        // As the game does: once closed, the player leaves the world before the next tick of their connection
        player.getServer().addScheduledTask(network::checkDisconnected);
    }
}
