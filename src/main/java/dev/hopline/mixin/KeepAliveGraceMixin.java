package dev.hopline.mixin;

import dev.hopline.join.TunnelGuests;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//? if >=1.21.11 {
/*import net.minecraft.util.Util;
*///?} else
import net.minecraft.Util;
//? if >=1.20.2 {
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
//?} else {
/*import net.minecraft.server.network.ServerGamePacketListenerImpl;
*///?}

/**
 * Vanilla sends a keep-alive every 15 s and disconnects ("Timed out") when the previous one is
 * still unanswered at the next check. On 1.20.1 a joining guest over a relay has several MB of
 * world data ahead of the keep-alive reply on the same ordered stream, so the reply cannot make
 * 30 s. Guests arriving on a loopback address while Hopline is hosting come through our tunnel
 * and get up to {@link TunnelGuests#keepAliveMillis} before the timeout kick.
 *
 * Only the kick is delayed: keep-alives still go out every 15 s. Stretching the send interval to
 * 60 s (as before) left a dead guest, who sends nothing else, silent for 30 s, and the server's
 * 30 s read timeout dropped it (B45).
 *
 * The kick is held back inside disconnect, not with a @Redirect of the call in the keep-alive check:
 * Moonrise redirects that same call, only one redirect fits, and the game did not start with both.
 */
//? if >=1.20.2 {
@Mixin(ServerCommonPacketListenerImpl.class)
//?} else
/*@Mixin(ServerGamePacketListenerImpl.class)*/
public abstract class KeepAliveGraceMixin {

    //? if >=1.20.2 {
    @Shadow
    @Final
    protected Connection connection;
    //?} else {
    /*@Shadow
    @Final
    private Connection connection;
    *///?}

    @Shadow
    private long keepAliveTime;

    @Shadow
    private boolean keepAlivePending;

    @Inject(method = "disconnect(Lnet/minecraft/network/chat/Component;)V", at = @At("HEAD"), cancellable = true)
    private void hopline$graceBeforeTimeout(Component reason, CallbackInfo ci) {
        // While the keep-alive is unanswered the check runs again every tick, so a kick held back here is late, never lost.
        if (!keepAlivePending || !hopline$isTimeout(reason)) return;
        long grace = TunnelGuests.keepAliveMillis(connection.getRemoteAddress(), 15000L);
        // keepAliveTime is when the unanswered keep-alive went out, on the game's own clock: in a client that one
        // starts with the game (GLFW), so System.nanoTime() cannot be compared with it.
        long waited = Util.getMillis() - keepAliveTime;
        // Before 15 s it is not that check but a reply with a wrong id, which vanilla kicks with the same reason.
        if (waited >= 15000L && waited < grace) ci.cancel();
    }

    private static boolean hopline$isTimeout(Component reason) {
        return reason.getContents() instanceof TranslatableContents contents && "disconnect.timeout".equals(contents.getKey());
    }
}
