// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.forge;

import dev.hopline.Hopline;
import dev.hopline.auth.AuthAnswerPayload;
import dev.hopline.auth.AuthChallengePayload;
import dev.hopline.compat.PayloadRoutes;
import dev.hopline.skins.SkinCache;
import dev.hopline.skins.SkinPayload;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.PacketBuffer;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.handshake.NetworkDispatcher;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;

/** Hopline's messages between a host and its guests. Guests without Hopline are never sent any. */
public final class HoplineForgeNet {
    static final SimpleNetworkWrapper CHANNEL = NetworkRegistry.INSTANCE.newSimpleChannel(Hopline.MOD_ID);

    private HoplineForgeNet() {}

    static void register() {
        CHANNEL.registerMessage((message, context) -> {
            HoplineForgeAuth.onChallenge(message.payload);
            return null;
        }, Challenge.class, 0, Side.CLIENT);
        CHANNEL.registerMessage((message, context) -> {
            HoplineForgeAuth.onAnswer(message.payload, context.getServerHandler().player);
            return null;
        }, Answer.class, 1, Side.SERVER);
        CHANNEL.registerMessage((message, context) -> {
            SkinCache.apply(message.payload);
            return null;
        }, Skin.class, 2, Side.CLIENT);
        PayloadRoutes.register(SkinPayload.ID, (player, payload, write) -> {
            if (isPresent(player)) CHANNEL.sendTo(new Skin((SkinPayload) payload), player);
        });
    }

    /** Whether this player's game has Hopline. The host's own has. */
    static boolean isPresent(EntityPlayerMP player) {
        if (player.connection == null) return false;
        if (player.connection.netManager.isLocalChannel()) return true;
        NetworkDispatcher dispatcher = NetworkDispatcher.get(player.connection.netManager);
        return dispatcher != null && dispatcher.getModList() != null && dispatcher.getModList().containsKey(Hopline.MOD_ID);
    }

    // Forge creates these with the empty constructor and then reads them.

    public static final class Challenge implements IMessage {
        AuthChallengePayload payload;

        public Challenge() {}

        Challenge(AuthChallengePayload payload) {
            this.payload = payload;
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            payload = AuthChallengePayload.read(new PacketBuffer(buf));
        }

        @Override
        public void toBytes(ByteBuf buf) {
            AuthChallengePayload.write(new PacketBuffer(buf), payload);
        }
    }

    public static final class Answer implements IMessage {
        AuthAnswerPayload payload;

        public Answer() {}

        Answer(AuthAnswerPayload payload) {
            this.payload = payload;
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            payload = AuthAnswerPayload.read(new PacketBuffer(buf));
        }

        @Override
        public void toBytes(ByteBuf buf) {
            AuthAnswerPayload.write(new PacketBuffer(buf), payload);
        }
    }

    public static final class Skin implements IMessage {
        SkinPayload payload;

        public Skin() {}

        Skin(SkinPayload payload) {
            this.payload = payload;
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            payload = SkinPayload.read(new PacketBuffer(buf));
        }

        @Override
        public void toBytes(ByteBuf buf) {
            payload.write(new PacketBuffer(buf));
        }
    }
}
