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

class DynamicTexture(image: NativeImage) : net.minecraft.client.renderer.texture.DynamicTexture(image.pixels)
