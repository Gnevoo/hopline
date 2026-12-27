// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.voicechat;

import dev.hopline.Hopline;
import dev.hopline.p2p.PlasmoHostPort;
import su.plo.voice.api.addon.AddonInitializer;
import su.plo.voice.api.addon.AddonLoaderScope;
import su.plo.voice.api.addon.InjectPlasmoVoice;
import su.plo.voice.api.addon.annotation.Addon;
import su.plo.voice.api.event.EventSubscribe;
import su.plo.voice.api.server.PlasmoVoiceServer;
import su.plo.voice.api.server.event.socket.UdpServerCreateEvent;
import su.plo.voice.api.server.event.socket.UdpServerStartedEvent;
import su.plo.voice.api.server.player.VoiceServerPlayer;
import su.plo.voice.api.server.socket.UdpServer;
import su.plo.voice.api.server.socket.UdpServerConnection;

import java.net.InetSocketAddress;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Plasmo Voice server add-on: a voice server whose port is taken (by Sable, for example) starts on another one.
 * Plasmo Voice itself tells the players which port it has, but only those whose voice was connected already; the
 * others (the host, when the world opens as soon as they are in) are asked to connect from here.
 */
@Addon(id = "hopline", name = "Hopline", scope = AddonLoaderScope.SERVER, version = "1.0.0", authors = {"Gnevoo"})
public final class PlasmoVoiceAddon implements AddonInitializer {
    private static final long RECONNECT_CHECK_SECONDS = 3;

    @InjectPlasmoVoice
    private PlasmoVoiceServer voice;

    @Override
    public void onAddonInitialize() {
        PlasmoHostPort.willOpen();
    }

    @Override
    public void onAddonShutdown() {
    }

    @EventSubscribe
    public void onUdpServerCreate(UdpServerCreateEvent event) {
        event.setServer(new MovableServer(event.getServer()));
    }

    @EventSubscribe
    public void onUdpServerStarted(UdpServerStartedEvent event) {
        //? if >=1.17 {
        java.util.concurrent.Executor later = CompletableFuture.delayedExecutor(RECONNECT_CHECK_SECONDS, TimeUnit.SECONDS);
        //?} else
        /*java.util.concurrent.Executor later = PlasmoVoiceAddon::runLater;*/
        later.execute(() -> {
            try {
                if (voice.getUdpServer().orElse(null) == event.getServer()) askUnconnected();
            } catch (Throwable e) {
                Hopline.LOG.warn("Voice chat: could not check who lacks Plasmo Voice: {}", e.toString());
            }
        });
    }

    //? if <1.17 {
    /*// Java 8 has no CompletableFuture.delayedExecutor.
    private static void runLater(Runnable task) {
        CompletableFuture.runAsync(() -> {
            try {
                TimeUnit.SECONDS.sleep(RECONNECT_CHECK_SECONDS);
            } catch (InterruptedException e) {
                return;
            }
            task.run();
        }, command -> {
            Thread thread = new Thread(command, "Hopline-Voice-Check");
            thread.setDaemon(true);
            thread.start();
        });
    }
    *///?}

    private void askUnconnected() {
        Set<VoiceServerPlayer> connected = new HashSet<>();
        for (UdpServerConnection connection : voice.getUdpConnectionManager().getConnections()) {
            connected.add(connection.getPlayer());
        }
        for (VoiceServerPlayer player : voice.getPlayerManager().getPlayers()) {
            if (!connected.contains(player)) voice.getTcpPacketManager().requestPlayerInfo(player);
        }
    }

    static final class MovableServer implements UdpServer {
        private final UdpServer server;

        MovableServer(UdpServer server) {
            this.server = server;
        }

        @Override
        public void start(String ip, int port) {
            server.start(ip, PlasmoHostPort.choose(ip, port));
            server.getRemoteAddress().ifPresent(address -> PlasmoHostPort.started(port, address.getPort(), this));
        }

        @Override
        public void stop() {
            PlasmoHostPort.stopped(this);
            server.stop();
        }

        @Override
        public Optional<InetSocketAddress> getRemoteAddress() {
            return server.getRemoteAddress();
        }
    }
}
