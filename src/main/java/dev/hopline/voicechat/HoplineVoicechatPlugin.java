// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.voicechat;

import de.maxhenkel.voicechat.api.ClientVoicechatSocket;
import de.maxhenkel.voicechat.api.ForgeVoicechatPlugin;
import de.maxhenkel.voicechat.api.RawUdpPacket;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatSocket;
import de.maxhenkel.voicechat.api.events.ClientVoicechatInitializationEvent;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.VoiceHostEvent;
import de.maxhenkel.voicechat.api.events.VoicechatServerStartingEvent;
import dev.hopline.compat.VoicePlayers;
import dev.hopline.p2p.GuestVoiceLink;
import dev.hopline.p2p.GuestVoiceSocket;
import dev.hopline.p2p.HostVoiceSocket;

import java.net.SocketAddress;

/**
 * Simple Voice Chat plugin. Only Simple Voice Chat loads this class (Fabric: the "voicechat" entrypoint; Forge and
 * NeoForge: the annotation), so nothing here runs without it. Nothing else may refer to this class.
 */
@ForgeVoicechatPlugin
public class HoplineVoicechatPlugin implements VoicechatPlugin {
    @Override
    public String getPluginId() {
        return "hopline";
    }

    @Override
    public void registerEvents(EventRegistration registration) {
        // Guest: voice goes straight into the P2P session, without a UDP port on this computer.
        registration.registerEvent(ClientVoicechatInitializationEvent.class, event -> {
            if (event.getSocketImplementation() != null) return;
            GuestVoiceSocket socket = GuestVoiceLink.newSocket();
            if (socket != null) event.setSocketImplementation(new GuestAdapter(socket));
        });
        // Host: a voice server whose port is taken (by Sable, for example) moves to another one, and says so.
        // Older versions don't tell which player asks, so there would be no right answer for each: leave them alone.
        if (tellsPlayer()) registerHost(registration);
        GuestVoiceLink.setAvailable(true);
    }

    private static boolean tellsPlayer() {
        try {
            VoiceHostEvent.class.getMethod("getPlayer");
            return true;
        } catch (NoSuchMethodException e) {
            return false;
        }
    }

    private static void registerHost(EventRegistration registration) {
        registration.registerEvent(VoicechatServerStartingEvent.class, event -> {
            if (event.getSocketImplementation() != null) return;
            HostVoiceSocket socket = HostVoiceSocket.create();
            if (socket != null) event.setSocketImplementation(new HostAdapter(socket));
        });
        HostVoiceSocket.willOpen();
        registration.registerEvent(VoiceHostEvent.class, event -> {
            String host = VoicePlayers.voiceHost(event.getPlayer().getPlayer());
            if (host != null) event.setVoiceHost(host);
        });
    }

    private static final class GuestAdapter implements ClientVoicechatSocket {
        private final GuestVoiceSocket socket;

        GuestAdapter(GuestVoiceSocket socket) {
            this.socket = socket;
        }

        @Override
        public void open() {
            socket.open();
        }

        @Override
        public RawUdpPacket read() throws Exception {
            return new Packet(socket.read());
        }

        @Override
        public void send(byte[] data, SocketAddress address) throws Exception {
            socket.send(data, address);
        }

        @Override
        public void close() {
            socket.close();
        }

        @Override
        public boolean isClosed() {
            return socket.isClosed();
        }
    }

    private static final class HostAdapter implements VoicechatSocket {
        private final HostVoiceSocket socket;

        HostAdapter(HostVoiceSocket socket) {
            this.socket = socket;
        }

        @Override
        public void open(int port, String bindAddress) throws Exception {
            socket.open(port, bindAddress);
        }

        @Override
        public RawUdpPacket read() throws Exception {
            return new Packet(socket.read());
        }

        @Override
        public void send(byte[] data, SocketAddress address) throws Exception {
            socket.send(data, address);
        }

        @Override
        public int getLocalPort() {
            return socket.getLocalPort();
        }

        @Override
        public void close() {
            socket.close();
        }

        @Override
        public boolean isClosed() {
            return socket.isClosed();
        }
    }

    private static final class Packet implements RawUdpPacket {
        private final GuestVoiceSocket.Packet packet;

        Packet(GuestVoiceSocket.Packet packet) {
            this.packet = packet;
        }

        @Override
        public byte[] getData() {
            return packet.getData();
        }

        @Override
        public long getTimestamp() {
            return packet.getTime();
        }

        @Override
        public SocketAddress getSocketAddress() {
            return packet.getFrom();
        }
    }
}
