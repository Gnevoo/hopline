// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.forge;

import com.mojang.authlib.GameProfile;
import dev.hopline.auth.AuthAnswerPayload;
import dev.hopline.auth.AuthChallengePayload;
import dev.hopline.auth.AuthClient;
import dev.hopline.auth.AuthHost;
import dev.hopline.auth.HeldPackets;
import dev.hopline.compat.Compat;
import dev.hopline.compat.legacy.Texts;
import kotlin.Unit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.client.gui.GuiDownloadTerrain;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.text.ITextComponent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Player passwords. As on the other Forge versions before 1.20.2, the challenge goes out once the player is in the
 * world; until the answer is right the player is frozen (PlayServerMixin) and cannot be hurt.
 */
public final class HoplineForgeAuth {
    private static final long TIMEOUT_MILLIS = 60_000;
    private static final Map<UUID, ScheduledFuture<?>> PENDING = new ConcurrentHashMap<>();
    /** Packets of other mods, kept until the password is right. */
    private static final Map<UUID, HeldPackets> HELD = new ConcurrentHashMap<>();
    private static final ScheduledExecutorService TIMEOUTS = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "Hopline-Auth-Timeout");
        thread.setDaemon(true);
        return thread;
    });
    private static final AtomicReference<AuthChallengePayload> RECEIVED = new AtomicReference<>();

    private HoplineForgeAuth() {}

    static void register() {
        HoplineForgeNet.register();
        MinecraftForge.EVENT_BUS.register(new HoplineForgeAuth());
    }

    public static boolean isPending(EntityPlayerMP player) {
        return player != null && PENDING.containsKey(player.getUniqueID());
    }

    /** The question waits until the guest is in the world: the loading screens would close it. */
    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || RECEIVED.get() == null) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.currentScreen instanceof GuiConnecting || mc.currentScreen instanceof GuiDownloadTerrain) return;
        if (mc.getConnection() == null) {
            RECEIVED.set(null); // disconnected before it could be shown
            return;
        }
        if (mc.player == null) return;
        AuthChallengePayload challenge = RECEIVED.getAndSet(null);
        if (challenge == null) return;
        AuthClient.INSTANCE.onChallenge(challenge, answer -> {
            mc.addScheduledTask(() -> HoplineForgeNet.CHANNEL.sendToServer(new HoplineForgeNet.Answer(answer)));
            return Unit.INSTANCE;
        });
    }

    @SubscribeEvent
    public void onLivingAttack(LivingAttackEvent event) {
        if (event.getEntity() instanceof EntityPlayerMP && isPending((EntityPlayerMP) event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.player instanceof EntityPlayerMP)) return;
        EntityPlayerMP player = (EntityPlayerMP) event.player;
        MinecraftServer server = player.getServer();
        if (server == null) return;
        GameProfile profile = player.getGameProfile();
        AuthChallengePayload challenge = AuthHost.INSTANCE.challengeFor(server, profile, player.connection.netManager.isLocalChannel());
        if (challenge == null) return;
        if (!HoplineForgeNet.isPresent(player)) {
            player.connection.disconnect(Compat.authRequired("Forge"));
            return;
        }
        UUID uuid = player.getUniqueID();
        ScheduledFuture<?>[] self = new ScheduledFuture<?>[1];
        self[0] = TIMEOUTS.schedule(() -> {
            if (!PENDING.remove(uuid, self[0])) return;
            server.addScheduledTask(() -> {
                EntityPlayerMP pending = server.getPlayerList().getPlayerByUUID(uuid);
                if (pending != null) pending.connection.disconnect(Texts.translatable("hopline.auth.timeout"));
            });
        }, TIMEOUT_MILLIS, TimeUnit.MILLISECONDS);
        clear(uuid);
        HELD.put(uuid, new HeldPackets());
        PENDING.put(uuid, self[0]);
        HoplineForgeNet.CHANNEL.sendTo(new HoplineForgeNet.Challenge(challenge), player);
    }

    @SubscribeEvent
    public void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        clear(event.player.getUniqueID());
    }

    private static HeldPackets clear(UUID uuid) {
        ScheduledFuture<?> timeout = PENDING.remove(uuid);
        if (timeout != null) timeout.cancel(false);
        return HELD.remove(uuid);
    }

    /** False when the guest is not frozen any more and the packet must be handled as usual. */
    public static boolean hold(EntityPlayerMP player, int size, Runnable deliver) {
        HeldPackets held = HELD.get(player.getUniqueID());
        return held != null && held.hold(size, deliver);
    }

    static void onChallenge(AuthChallengePayload challenge) {
        RECEIVED.set(challenge); // shown by onClientTick
    }

    /** Called on a network thread. */
    static void onAnswer(AuthAnswerPayload answer, EntityPlayerMP sender) {
        MinecraftServer server = sender.getServer();
        if (server == null) return;
        server.addScheduledTask(() -> {
            HeldPackets held = clear(sender.getUniqueID());
            ITextComponent reason = AuthHost.INSTANCE.onAnswer(server, sender.getGameProfile(), answer);
            if (reason != null) sender.connection.disconnect(reason);
            else if (held != null) held.deliver();
        });
    }
}
