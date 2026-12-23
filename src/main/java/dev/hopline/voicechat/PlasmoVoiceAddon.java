package dev.hopline.voicechat;

import dev.hopline.p2p.PlasmoHostPort;
import su.plo.voice.api.addon.AddonInitializer;
import su.plo.voice.api.addon.AddonLoaderScope;
import su.plo.voice.api.addon.annotation.Addon;
import su.plo.voice.api.event.EventSubscribe;
import su.plo.voice.api.server.event.socket.UdpServerCreateEvent;
import su.plo.voice.api.server.socket.UdpServer;

import java.net.InetSocketAddress;
import java.util.Optional;

/**
 * Plasmo Voice server add-on: a voice server whose port is taken (by Sable, for example) starts on another one.
 * Plasmo Voice itself tells the players which port it has.
 */
@Addon(id = "hopline", name = "Hopline", scope = AddonLoaderScope.SERVER, version = "1.0.0", authors = {"Gnevoo"})
public final class PlasmoVoiceAddon implements AddonInitializer {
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
