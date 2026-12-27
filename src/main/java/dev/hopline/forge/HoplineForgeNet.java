// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.forge;

import dev.hopline.Hopline;
import dev.hopline.auth.AuthAnswerPayload;
import dev.hopline.auth.AuthChallengePayload;
import dev.hopline.compat.PayloadRoutes;
import dev.hopline.skins.SkinCache;
import dev.hopline.skins.SkinPayload;
//? if >=1.15
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/**
 * Forge 1.20.1 has no CustomPacketPayload/StreamCodec and does not route raw custom payload
 * packets to mods, so Hopline's payloads travel over a SimpleChannel instead. Both sides run the
 * same mod, so the protocol version is fixed and the channel is registered on client and server.
 */
public final class HoplineForgeNet {
    private static final String VERSION = "1";

    static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
        dev.hopline.compat.Compat.resourceId(Hopline.MOD_ID, "main"),
        () -> VERSION,
        //? if >=1.20 {
        VERSION::equals,
        VERSION::equals);
        //?} else {
        /*// A guest or host on another loader does not have this channel, and Forge would refuse them.
        acceptMissing(),
        acceptMissing());
        *///?}

    private HoplineForgeNet() {}

    static void register() {
        message(0, AuthChallengePayload.class,
            (p, buf) -> AuthChallengePayload.write(buf, p),
            AuthChallengePayload::read,
            HoplineForgeAuth::onChallenge,
            NetworkDirection.PLAY_TO_CLIENT);
        message(1, AuthAnswerPayload.class,
            (p, buf) -> AuthAnswerPayload.write(buf, p),
            AuthAnswerPayload::read,
            HoplineForgeAuth::onAnswer,
            NetworkDirection.PLAY_TO_SERVER);
        message(2, SkinPayload.class,
            SkinPayload::write,
            SkinPayload::read,
            (p, ctx) -> {
                ctx.get().enqueueWork(() -> SkinCache.INSTANCE.apply(p));
                ctx.get().setPacketHandled(true);
            },
            NetworkDirection.PLAY_TO_CLIENT);

        // Compat.sendCustomPayload routes through here on Forge: raw custom payload packets are
        // not routed to mods. PayloadRoutes keeps this null-safe — no sender means nothing to route.
        PayloadRoutes.register(SkinPayload.ID, (player, payload, write) -> {
            //? if <1.20 {
            /*// Hopline on Fabric reads the plain packet; a client without Hopline ignores it.
            if (!isPresent(player)) {
                net.minecraft.network.FriendlyByteBuf buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
                write.invoke(buf);
                player.connection.send(new net.minecraft.network.protocol.game.ClientboundCustomPayloadPacket(SkinPayload.ID, buf));
                return;
            }
            *///?}
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), payload);
        });
        //? if <1.20
        /*receivePlainSkins();*/
    }

    /** Registers a message that is only accepted in one direction. */
    private static <M> void message(
        int id, Class<M> type, BiConsumer<M, FriendlyByteBuf> write, Function<FriendlyByteBuf, M> read,
        BiConsumer<M, Supplier<NetworkEvent.Context>> handle, NetworkDirection direction
    ) {
        //? if >=1.15 {
        CHANNEL.registerMessage(id, type, write, read, handle, Optional.of(direction));
        //?} else {
        /*// Forge does not check it yet
        CHANNEL.registerMessage(id, type, write, read, (message, context) -> {
            if (context.get().getDirection() == direction) handle.accept(message, context);
            else context.get().setPacketHandled(true);
        });
        *///?}
    }

    //? if <1.20 {
    /*/^* A host on Fabric sends the skins as a plain packet, not through {@link #CHANNEL}. ^/
    private static void receivePlainSkins() {
        net.minecraftforge.network.event.EventNetworkChannel plain = NetworkRegistry.newEventChannel(
            SkinPayload.ID, () -> VERSION, acceptMissing(), acceptMissing());
        plain.addListener((net.minecraftforge.network.NetworkEvent.ServerCustomPayloadEvent event) -> {
            if (event.getPayload() == null) return;
            SkinPayload payload = SkinPayload.read(event.getPayload());
            event.getSource().get().enqueueWork(() -> SkinCache.INSTANCE.apply(payload));
            event.getSource().get().setPacketHandled(true);
        });
    }

    /^* True when the player's client has Hopline for Forge. ^/
    static boolean isPresent(ServerPlayer player) {
        //? if >=1.16 {
        return CHANNEL.isRemotePresent(player.connection.connection);
        //?} else
        /^return player.connection.connection.channel().attr(PRESENT).get() != null;^/
    }

    private static java.util.function.Predicate<String> acceptMissing() {
        //? if >=1.16 {
        return NetworkRegistry.acceptMissingOr(VERSION);
        //?} else
        /^return version -> VERSION.equals(version) || NetworkRegistry.ABSENT.equals(version) || NetworkRegistry.ACCEPTVANILLA.equals(version);^/
    }
    *///?}

    //? if <1.16 {
    /*private static final io.netty.util.AttributeKey<Boolean> PRESENT = io.netty.util.AttributeKey.valueOf("hopline:present");

    /^* Called by HandshakeChannelsMixin while a guest logs in, with the channels their client has. ^/
    public static void rememberChannels(net.minecraft.network.Connection connection, java.util.Set<net.minecraft.resources.ResourceLocation> channels) {
        if (channels.contains(dev.hopline.compat.Compat.resourceId(Hopline.MOD_ID, "main"))) connection.channel().attr(PRESENT).set(true);
    }
    *///?}
}