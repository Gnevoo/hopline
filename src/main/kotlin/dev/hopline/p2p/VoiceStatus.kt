// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.p2p

import dev.hopline.api.transport.Text

/** What voice chat does right now, for the status screen. */
internal object VoiceStatus {
    /** Host: endpoints being served. */
    @Volatile var hosting: List<VoiceEndpointInternal> = emptyList()

    /** Guest: bridges started (mod to local port). */
    @Volatile var guestBridges: List<VoiceEndpointInternal> = emptyList()

    /** Host: guests whose voice runs through an add-on route, counted per (mod, route type). */
    internal val hostAddOnBridges = java.util.concurrent.ConcurrentHashMap<Pair<VoiceMod, String>, Int>()

    fun reportHostBridge(mod: VoiceMod, routeType: String, active: Boolean) {
        hostAddOnBridges.compute(mod to routeType) { _, n ->
            val next = (n ?: 0) + if (active) 1 else -1
            if (next <= 0) null else next
        }
    }

    private fun routeName(type: String): String =
        dev.hopline.api.transport.HoplineTransports.forType(type)?.displayName ?: type

    /** Guest: bridges that could not start because the local UDP port was taken. */
    @Volatile var guestFailed: List<VoiceEndpointInternal> = emptyList()

    /** Guest: a chat line about voice is due once the player is in the world. */
    @Volatile var guestNoticePending: Boolean = false

    /** The guest's voice texts to print once in chat; empty when nothing is due or no voice mod is installed here. */
    fun takeGuestNotice(installedLocally: (VoiceMod) -> Boolean = VoiceMods::installed): List<Text> {
        if (!guestNoticePending) return emptyList()
        guestNoticePending = false
        return texts(installedLocally).filter { it.key != "hopline.status.voice.none" }
    }

    /** One text per voice mod, to be shown on one line; empty when there is nothing to say. */
    fun texts(installedLocally: (VoiceMod) -> Boolean = VoiceMods::installed): List<Text> {
        if (VoiceMod.entries.none(installedLocally)) return listOf(Text("hopline.status.voice.none"))
        val parts = ArrayList<Text>()
        val host = hosting
        val guest = guestBridges
        if (host.isNotEmpty()) {
            host.forEach { ep ->
                val viaAddOns = hostAddOnBridges.entries
                    .filter { it.key.first == ep.mod && it.value > 0 }
                    .sortedBy { it.key.second }
                    .joinToString("") { ", ${it.value} via ${routeName(it.key.second)}" }
                parts.add(Text("hopline.status.voice.hosting", ep.mod.displayName, "${ep.mod.hostPort.actual(ep.port)}$viaAddOns"))
            }
        } else if (guest.isNotEmpty() || connectedAsGuest) {
            for (mod in VoiceMod.entries) {
                val failed = guestFailed.firstOrNull { it.mod == mod }
                if (guest.any { it.mod == mod }) {
                    parts.add(Text("hopline.status.voice.ok", mod.displayName))
                } else if (failed != null) {
                    parts.add(Text("hopline.status.voice.port_busy", mod.displayName, failed.port))
                } else if (installedLocally(mod)) {
                    parts.add(Text("hopline.status.voice.host_none", mod.displayName))
                }
            }
        }
        return parts
    }

    /** True when a guest session started (even if no bridge came up), set by the client. */
    @Volatile var connectedAsGuest: Boolean = false
}
