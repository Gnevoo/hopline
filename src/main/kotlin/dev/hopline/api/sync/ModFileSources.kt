// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.api.sync

import dev.hopline.HookRegistration
import dev.hopline.host.HoplineHost
import dev.hopline.mods.InstalledMods
import dev.hopline.mods.ModSharing
import dev.hopline.mods.SharedMod
import dev.hopline.p2p.Crypto
import java.io.IOException
import java.net.InetSocketAddress
import java.nio.file.Path
import java.util.concurrent.CopyOnWriteArrayList
import java.util.function.BooleanSupplier
import java.util.function.LongConsumer

/*
 * Lets another mod bring the files Modrinth does not have. Hopline itself downloads only from Modrinth: it shows the
 * player where each file comes from, checks it, installs it and can undo it. Nothing here uses Minecraft classes nor Kotlin
 * function types, which another mod may carry under another name.
 */

/** The host a guest is about to join. [address]: where Minecraft will connect, maybe a tunnel. [secret]: only who has the invite knows it. */
class HostLink(val address: InetSocketAddress, val secret: ByteArray)

/** Gets files from the host. Both functions block and are called on a background thread. */
interface ModFileSource {
    /** The SHA-512 of those of [mods] the host gives. */
    @Throws(IOException::class)
    fun available(link: HostLink, mods: List<SharedMod>): Set<String>

    /**
     * Downloads the file of [mod] and returns where it is, in a folder of the source's own. Hopline copies it and checks
     * its SHA-512 on the copy. [onBytes]: how much of this file there is so far.
     */
    @Throws(IOException::class)
    fun fetch(link: HostLink, mod: SharedMod, isCancelled: BooleanSupplier, onBytes: LongConsumer): Path
}

object ModFileSources {
    private val sources = CopyOnWriteArrayList<ModFileSource>()

    @JvmStatic
    fun register(source: ModFileSource): HookRegistration {
        sources.addIfAbsent(source)
        return HookRegistration { sources.remove(source) }
    }

    internal fun all(): List<ModFileSource> = sources

    /** Host: the [HostLink.secret] of the guests of the world that is shared now, or null. */
    @JvmStatic
    fun hostSecret(): ByteArray? = HoplineHost.current()?.let { secretOf(it.roomId) }

    /**
     * Host: the files friends are told about, by SHA-512. Empty while the player does not share the mod list. Reads every
     * jar the first time: not for the render thread nor a network thread.
     */
    @JvmStatic
    fun hostFiles(): Map<String, Path> {
        if (!ModSharing.current.enabled) return emptyMap()
        return InstalledMods.shared().mods.associate { it.sha512 to InstalledMods.folder().resolve(it.file) }
    }

    /** A key of its own: who learns it cannot read anything else of the invite. */
    internal fun secretOf(room: String): ByteArray = Crypto.hkdfSha256(
        "hopline".toByteArray(Charsets.UTF_8), room.toByteArray(Charsets.UTF_8), "hopline mod files 1".toByteArray(Charsets.UTF_8), 32,
    )
}
