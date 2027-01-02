// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.skins

import dev.hopline.compat.pixelAbgr
import dev.hopline.compat.setPixelAbgr
import com.mojang.blaze3d.platform.NativeImage
import dev.hopline.Hopline
import net.minecraft.client.Minecraft
//? if >=1.21.9 {
/*import net.minecraft.world.entity.player.PlayerSkin
*///?} else if >=1.20.2 {
import net.minecraft.client.resources.PlayerSkin
//?}
import net.minecraft.resources.ResourceLocation
import java.io.ByteArrayInputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

//? if >=1.20.2 {
typealias SkinEntry = PlayerSkin
//?} else
/*data class SkinEntry(val texture: ResourceLocation, val slim: Boolean)*/

/**
 * Client-side cache of remote player skins received through [SkinPayload]. Applies textures on the
 * render thread; [PlayerInfoSkinMixin] reads from here instead of the profile's own skin.
 */
object SkinCache {
    private val skins = ConcurrentHashMap<UUID, SkinEntry>()

    /** Called from the payload receiver (network thread on Fabric); schedules the work on the render thread. */
    @JvmStatic
    fun apply(p: SkinPayload) {
        Minecraft.getInstance().execute { applyOnRenderThread(p) }
    }

    private fun applyOnRenderThread(p: SkinPayload) {
        if (p.png.isEmpty()) {
            remove(p.playerUuid)
            return
        }
        var image = try {
            NativeImage.read(ByteArrayInputStream(p.png))
        } catch (e: Exception) {
            Hopline.LOG.warn("Skipping invalid skin PNG for {}: {}", p.playerUuid, e.toString())
            return
        }
        if (image.width != 64 || (image.height != 32 && image.height != 64)) {
            image.close()
            Hopline.LOG.warn("Skipping skin with wrong size {}x{} for {}", image.width, image.height, p.playerUuid)
            return
        }
        image = processLegacySkin(image)
        val mc = Minecraft.getInstance()
        val location = dev.hopline.compat.resourceId("hopline", "skins/" + p.playerUuid)
        release(location)
        val slim = p.model == "slim"
        //? if >=26.4 {
        /*mc.textureManager.registerProvider(
            location,
            net.minecraft.client.renderer.texture.ExternalTextureProvider(
                net.minecraft.client.renderer.texture.TextureResources.from2dImage({ "hopline skin ${p.playerUuid}" }, image),
            ),
        )
        *///?} else if >=1.21.5 {
        /*mc.textureManager.register(location, net.minecraft.client.renderer.texture.DynamicTexture({ "hopline skin ${p.playerUuid}" }, image))
        *///?} else if >=1.8 {
        mc.textureManager.register(location, net.minecraft.client.renderer.texture.DynamicTexture(image))
        //?} else
        /*mc.textureManager.register(location, dev.hopline.mc.PlayerSkinTexture(image, slim))*/
        //? if >=1.21.9 {
        /*skins[p.playerUuid] = PlayerSkin(
            net.minecraft.core.ClientAsset.ResourceTexture(location, location),
            null,
            null,
            if (slim) net.minecraft.world.entity.player.PlayerModelType.SLIM else net.minecraft.world.entity.player.PlayerModelType.WIDE,
            true,
        )
        *///?} else if >=1.20.2 {
        skins[p.playerUuid] = PlayerSkin(location, null, null, null, if (slim) PlayerSkin.Model.SLIM else PlayerSkin.Model.WIDE, true)
        //?} else
        /*skins[p.playerUuid] = SkinEntry(location, slim)*/
        Hopline.LOG.info("Applied Hopline skin for {} ({})", p.playerUuid, p.model)
    }

    /** Same conversion vanilla applies to downloaded skins (HttpTexture.processLegacySkin): 64x32 → 64x64 + alpha fixes. */
    private fun processLegacySkin(source: NativeImage): NativeImage {
        var image = source
        val legacy = image.height == 32
        if (legacy) {
            val n = NativeImage(64, 64, true)
            n.copyFrom(image)
            image.close()
            image = n
            n.fillRect(0, 32, 64, 32, 0)
            n.copyRect(4, 16, 16, 32, 4, 4, true, false)
            n.copyRect(8, 16, 16, 32, 4, 4, true, false)
            n.copyRect(0, 20, 24, 32, 4, 12, true, false)
            n.copyRect(4, 20, 16, 32, 4, 12, true, false)
            n.copyRect(8, 20, 8, 32, 4, 12, true, false)
            n.copyRect(12, 20, 16, 32, 4, 12, true, false)
            n.copyRect(44, 16, -8, 32, 4, 4, true, false)
            n.copyRect(48, 16, -8, 32, 4, 4, true, false)
            n.copyRect(40, 20, 0, 32, 4, 12, true, false)
            n.copyRect(44, 20, -8, 32, 4, 12, true, false)
            n.copyRect(48, 20, -16, 32, 4, 12, true, false)
            n.copyRect(52, 20, -8, 32, 4, 12, true, false)
        }
        setNoAlpha(image, 0, 0, 32, 16)
        if (legacy) notchTransparencyHack(image, 32, 0, 64, 32)
        setNoAlpha(image, 0, 16, 64, 32)
        setNoAlpha(image, 16, 48, 48, 64)
        return image
    }

    private fun notchTransparencyHack(image: NativeImage, x: Int, y: Int, width: Int, height: Int) {
        for (i in x until width) for (j in y until height) {
            if ((image.pixelAbgr(i, j) shr 24 and 0xFF) < 128) return
        }
        for (i in x until width) for (j in y until height) {
            image.setPixelAbgr(i, j, image.pixelAbgr(i, j) and 0xFFFFFF)
        }
    }

    private fun setNoAlpha(image: NativeImage, x: Int, y: Int, width: Int, height: Int) {
        for (i in x until width) for (j in y until height) {
            image.setPixelAbgr(i, j, image.pixelAbgr(i, j) or 0xFF000000.toInt())
        }
    }

    private fun remove(uuid: UUID) {
        skins.remove(uuid)?.let { skin ->
            release(textureOf(skin))
        }
    }

    /**
     * Before 1.20 vanilla's release() deletes the texture but keeps it registered, and registering
     * the next one deletes that same number again: by then it could be the new skin, or any other
     * texture. Closing it ourselves makes the texture forget its number.
     */
    private fun release(location: ResourceLocation) {
        val textures = Minecraft.getInstance().textureManager
        //? if >=1.20 {
        textures.release(location)
        //?} else if >=1.17 {
        /*textures.getTexture(location, null)?.close()
        *///?} else if >=1.16 || <1.13 {
        /*textures.getTexture(location)?.close()
        *///?} else
        /*textures.closeTexture(location)*/
    }

    private fun textureOf(skin: SkinEntry): ResourceLocation =
        //? if >=1.21.9 {
        /*skin.body().texturePath()
        *///?} else if >=1.20.2 {
        skin.texture()
        //?} else
        /*skin.texture*/

    @JvmStatic
    fun skinFor(uuid: UUID): SkinEntry? = skins[uuid]

    @JvmStatic
    fun clear() {
        Minecraft.getInstance().execute {
            for ((uuid, skin) in skins) {
                release(textureOf(skin))
                skins.remove(uuid)
            }
        }
    }
}
