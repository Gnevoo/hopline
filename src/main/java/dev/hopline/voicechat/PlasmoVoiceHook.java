// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.voicechat;

import dev.hopline.Hopline;
import su.plo.voice.api.server.PlasmoVoiceServer;

/** Registers {@link PlasmoVoiceAddon}. Only call it with Plasmo Voice installed. */
public final class PlasmoVoiceHook {
    private PlasmoVoiceHook() {
    }

    public static void install() {
        try {
            PlasmoVoiceServer.getAddonsLoader().load(new PlasmoVoiceAddon());
        } catch (Throwable e) {
            // Another version of its API: voice works as without the add-on, unless the port is taken.
            Hopline.LOG.warn("Voice chat: this version of Plasmo Voice does not take Hopline's add-on: {}", e.toString());
        }
    }
}
