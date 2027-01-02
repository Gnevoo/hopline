// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mc

import java.awt.image.BufferedImage
import java.io.IOException
import java.io.InputStream
import javax.imageio.ImageIO

/** The part of the modern NativeImage that skins need, on Java's own images. */
class NativeImage private constructor(internal val pixels: BufferedImage) {
    constructor(width: Int, height: Int, @Suppress("UNUSED_PARAMETER") clear: Boolean) :
        this(BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB))

    val width: Int get() = pixels.width
    val height: Int get() = pixels.height

    fun getPixelRGBA(x: Int, y: Int): Int = swap(pixels.getRGB(x, y))
    fun setPixelRGBA(x: Int, y: Int, abgr: Int) = pixels.setRGB(x, y, swap(abgr))

    fun copyFrom(other: NativeImage) {
        for (y in 0 until minOf(height, other.height)) for (x in 0 until minOf(width, other.width)) {
            pixels.setRGB(x, y, other.pixels.getRGB(x, y))
        }
    }

    fun fillRect(x: Int, y: Int, width: Int, height: Int, abgr: Int) {
        for (j in y until y + height) for (i in x until x + width) setPixelRGBA(i, j, abgr)
    }

    fun copyRect(x: Int, y: Int, dx: Int, dy: Int, width: Int, height: Int, mirrorX: Boolean, mirrorY: Boolean) {
        for (j in 0 until height) for (i in 0 until width) {
            val toX = if (mirrorX) width - 1 - i else i
            val toY = if (mirrorY) height - 1 - j else j
            pixels.setRGB(x + dx + toX, y + dy + toY, pixels.getRGB(x + i, y + j))
        }
    }

    fun close() = pixels.flush()

    companion object {
        /** ARGB to ABGR and back. */
        private fun swap(c: Int): Int = (c and 0xFF00FF00.toInt()) or (c shr 16 and 0xFF) or (c and 0xFF shl 16)

        fun read(input: InputStream): NativeImage {
            val read = input.use { ImageIO.read(it) } ?: throw IOException("Not an image")
            val image = NativeImage(read.width, read.height, true)
            for (y in 0 until read.height) for (x in 0 until read.width) image.pixels.setRGB(x, y, read.getRGB(x, y))
            return image
        }
    }
}

/**
 * A 64x64 skin for the 64x32 player model of 1.7.10: the second layer is painted onto the first one (the head keeps
 * its own, which the model has), and narrow arms are widened by a pixel. Left arm and leg are the right ones mirrored.
 */
class PlayerSkinTexture(image: NativeImage, slim: Boolean) :
    net.minecraft.client.renderer.texture.DynamicTexture(oldSkin(image.pixels, slim))

internal fun oldSkin(skin: BufferedImage, slim: Boolean): BufferedImage {
    val out = BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB)
    for (y in 0 until 32) for (x in 0 until 64) out.setRGB(x, y, skin.getRGB(x, y))
    if (skin.height < 64) return out
    // Right leg, body and right arm have their second layer 16 pixels below
    for (y in 16 until 32) for (x in 0 until 56) {
        val over = skin.getRGB(x, y + 16)
        if (over ushr 24 >= 128) out.setRGB(x, y, over or 0xFF000000.toInt())
    }
    if (!slim) return out
    val narrow = Array(16) { y -> IntArray(16) { x -> out.getRGB(40 + x, 16 + y) } }
    for (y in 0 until 16) for (x in 0 until 16) out.setRGB(40 + x, 16 + y, narrow[y][if (y < 4) TOP_FROM[x] else SIDES_FROM[x]])
    return out
}

// For each column of a 4 pixel wide arm (16 from its left edge), the one of a 3 pixel wide arm it shows.
private val TOP_FROM = intArrayOf(0, 1, 2, 3, 4, 5, 6, 6, 7, 8, 9, 9, 15, 15, 15, 15)
private val SIDES_FROM = intArrayOf(0, 1, 2, 3, 4, 5, 6, 6, 7, 8, 9, 10, 11, 12, 13, 13)
