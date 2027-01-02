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
import net.minecraft.network.NetworkManager;
import net.minecraft.network.PacketBuffer;
import cpw.mods.fml.common.network.FMLNetworkEvent;
import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import cpw.mods.fml.relauncher.Side;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/** Hopline's messages between a host and its guests. Guests without Hopline are never sent any. */
public final class HoplineForgeNet {
    static final SimpleNetworkWrapper CHANNEL = NetworkRegistry.INSTANCE.newSimpleChannel(Hopline.MOD_ID);

    /** Connections whose other end said that it listens to Hopline's channel. */
    private static final Set<NetworkManager> WITH_HOPLINE = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));

    private HoplineForgeNet() {}

    /** Forge tells it before the guest enters the world. */
    static void onChannels(FMLNetworkEvent.CustomPacketRegistrationEvent<?> event) {
        if (event.side == Side.SERVER && event.operation.equals("REGISTER") && event.registrations.contains(Hopline.MOD_ID)) WITH_HOPLINE.add(event.manager);
    }

    static void register() {
        CHANNEL.registerMessage((message, context) -> {
            HoplineForgeAuth.onChallenge(message.payload);
            return null;
        }, Challenge.class, 0, Side.CLIENT);
        CHANNEL.registerMessage((message, context) -> {
            HoplineForgeAuth.onAnswer(message.payload, context.getServerHandler().playerEntity);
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
        if (player.playerNetServerHandler == null) return false;
        NetworkManager connection = player.playerNetServerHandler.netManager;
        return connection.isLocalChannel() || WITH_HOPLINE.contains(connection);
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
