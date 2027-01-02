// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.forge;

import dev.hopline.client.HoplineClient;
import dev.hopline.client.InviteFields;
import dev.hopline.client.settings.HoplineSettings;
import dev.hopline.compat.legacy.Button;
import dev.hopline.compat.legacy.Texts;
import dev.hopline.compat.legacy.Tooltip;
import io.netty.buffer.Unpooled;
import io.netty.channel.EventLoop;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.client.CPacketCustomPayload;

/**
 * What the mixins do with lambdas. They cannot have any themselves: Forge before 1.12 comes with an ASM too old for the
 * way Mixin copies them, and the game closes as it starts.
 */
public final class MixinCalls {
    private MixinCalls() {}

    public static void joinNextTick(GuiScreen parent, ServerData data) {
        HoplineClient.openNextTick(() -> InviteFields.join(parent, data));
    }

    public static Button settingsButton(GuiScreen screen) {
        return Button.builder(Texts.literal("\u2699"), btn -> HoplineSettings.open(screen))
            .bounds(screen.width - 24, 4, 20, 20)
            .tooltip(Tooltip.create(Texts.translatable("hopline.settings.title")))
            .build();
    }

    public static Button inviteButton(Minecraft mc) {
        return Button.builder(Texts.translatable("hopline.invite.button"), btn -> HoplineClient.invite(mc))
            .bounds(5, 5, 110, 20)
            .tooltip(Tooltip.create(Texts.translatable("hopline.invite.button_tooltip")))
            .build();
    }

    /** Waits until the network thread has done what it had pending. */
    public static void finishWriting(EventLoop network) {
        if (!network.inEventLoop()) network.submit(() -> {}).awaitUninterruptibly(2000L);
    }

    /** Whether the packet was kept to handle it once the password is right. */
    public static boolean hold(NetHandlerPlayServer handler, EntityPlayerMP sender, CPacketCustomPayload packet) {
        PacketBuffer data = new PacketBuffer(Unpooled.copiedBuffer(packet.getBufferData()));
        CPacketCustomPayload copy = new CPacketCustomPayload(packet.getChannelName(), data);
        return HoplineForgeAuth.hold(sender, data.readableBytes(), () -> handler.processCustomPayload(copy));
    }
}
