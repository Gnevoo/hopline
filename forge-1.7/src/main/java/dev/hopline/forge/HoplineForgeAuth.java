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
import dev.hopline.join.ActiveTunnel;
import dev.hopline.mc.GameKt;
import dev.hopline.mc.ReadTimeouts;
import dev.hopline.mc.SystemToast;
import kotlin.Unit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.client.gui.GuiDownloadTerrain;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetworkManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.IChatComponent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.network.FMLNetworkEvent;

import java.util.Map;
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
    /**
     * By connection, not by player: when somebody joins twice, the end of the old connection must not free the new one.
     * A guest stays here until the password is right or the connection is gone, so that nothing they sent in between counts.
     */
    private static final Map<NetworkManager, Pending> PENDING = new ConcurrentHashMap<>();

    private static final class Pending {
        /** Packets of other mods, kept until the password is right. */
        final HeldPackets held = new HeldPackets();
        volatile ScheduledFuture<?> timeout;
        /** One answer per question. Only the server thread touches it. */
        boolean answered;
        /** They cannot play here and are told so as soon as their game is ready: see onClientReady. */
        IChatComponent refusal;
    }

    private static final ScheduledExecutorService TIMEOUTS = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "Hopline-Auth-Timeout");
        thread.setDaemon(true);
        return thread;
    });
    private static final AtomicReference<AuthChallengePayload> RECEIVED = new AtomicReference<>();

    private HoplineForgeAuth() {}

    static void register() {
        HoplineForgeNet.register();
        HoplineForgeAuth events = new HoplineForgeAuth();
        MinecraftForge.EVENT_BUS.register(events);
        FMLCommonHandler.instance().bus().register(events); // 1.7.10 has a bus of its own for these
    }

    public static boolean isPending(EntityPlayerMP player) {
        return pending(player) != null;
    }

    private static Pending pending(EntityPlayerMP player) {
        return player == null || player.playerNetServerHandler == null ? null : PENDING.get(player.playerNetServerHandler.netManager);
    }

    /** The question waits until the guest is in the world: the loading screens would close it. */
    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || RECEIVED.get() == null) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.currentScreen instanceof GuiConnecting || mc.currentScreen instanceof GuiDownloadTerrain) return;
        if (mc.getNetHandler() == null) {
            RECEIVED.set(null); // disconnected before it could be shown
            return;
        }
        if (mc.thePlayer == null) return;
        AuthChallengePayload challenge = RECEIVED.getAndSet(null);
        if (challenge == null) return;
        AuthClient.INSTANCE.onChallenge(challenge, answer -> {
            mc.func_152344_a(() -> HoplineForgeNet.CHANNEL.sendToServer(new HoplineForgeNet.Answer(answer)));
            return Unit.INSTANCE;
        });
    }

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.END) SystemToast.drawAll(Minecraft.getMinecraft());
    }

    @SubscribeEvent
    public void onChannels(FMLNetworkEvent.CustomPacketRegistrationEvent<?> event) {
        HoplineForgeNet.onChannels(event);
    }

    /** 1.7.10 gives up on a silent host after 20 seconds, newer versions after 30. */
    @SubscribeEvent
    public void onConnected(FMLNetworkEvent.ClientConnectedToServerEvent event) {
        if (!event.isLocal && ActiveTunnel.current() != null) ReadTimeouts.extend(event.manager, 30_000L);
    }

    @SubscribeEvent
    public void onLivingAttack(LivingAttackEvent event) {
        if (event.entity instanceof EntityPlayerMP && isPending((EntityPlayerMP) event.entity)) event.setCanceled(true);
    }

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.player instanceof EntityPlayerMP)) return;
        EntityPlayerMP player = (EntityPlayerMP) event.player;
        MinecraftServer server = player.mcServer;
        if (server == null) return;
        GameProfile profile = player.getGameProfile();
        AuthChallengePayload challenge = AuthHost.INSTANCE.challengeFor(server, profile, player.playerNetServerHandler.netManager.isLocalChannel());
        if (challenge == null) return;
        Pending pending = new Pending();
        if (!HoplineForgeNet.isPresent(player)) pending.refusal = Compat.authRequired("Forge");
        PENDING.put(player.playerNetServerHandler.netManager, pending);
        pending.timeout = TIMEOUTS.schedule(() -> GameKt.execute(server, () -> {
            if (!pending.answered && pending(player) == pending) kick(player, pending.refusal != null ? pending.refusal : Texts.translatable("hopline.auth.timeout"));
        }), TIMEOUT_MILLIS, TimeUnit.MILLISECONDS);
        if (pending.refusal == null) HoplineForgeNet.CHANNEL.sendTo(new HoplineForgeNet.Challenge(challenge), player);
    }

    /**
     * The guest's game has loaded the world and sent its settings. Before that, Forge 1.7.10 crashes the guest's game
     * (NullPointerException in handleJoinGame) when the connection closes, instead of showing the reason.
     */
    public static void onClientReady(EntityPlayerMP player) {
        Pending pending = pending(player);
        if (pending != null && pending.refusal != null) kick(player, pending.refusal);
    }

    @SubscribeEvent
    public void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.player instanceof EntityPlayerMP) clear((EntityPlayerMP) event.player);
    }

    private static void kick(EntityPlayerMP player, IChatComponent reason) {
        GameKt.disconnect(player.playerNetServerHandler, reason);
    }

    private static void clear(EntityPlayerMP player) {
        if (player.playerNetServerHandler == null) return;
        Pending pending = PENDING.remove(player.playerNetServerHandler.netManager);
        if (pending != null) pending.timeout.cancel(false);
    }

    /** False when the guest is not frozen any more and the packet must be handled as usual. */
    public static boolean hold(EntityPlayerMP player, int size, Runnable deliver) {
        Pending pending = pending(player);
        return pending != null && pending.held.hold(size, deliver);
    }

    static void onChallenge(AuthChallengePayload challenge) {
        RECEIVED.set(challenge); // shown by onClientTick
    }

    static void onAnswer(AuthAnswerPayload answer, EntityPlayerMP sender) {
        MinecraftServer server = sender.mcServer;
        if (server == null) return;
        GameKt.execute(server, () -> {
            Pending pending = pending(sender);
            if (pending == null || pending.answered || pending.refusal != null) return;
            pending.answered = true;
            IChatComponent reason = AuthHost.INSTANCE.onAnswer(server, sender.getGameProfile(), answer);
            if (reason != null) {
                kick(sender, reason);
                return;
            }
            clear(sender);
            pending.held.deliver();
        });
    }
}
