package com.example.multiplatformapplication.server

import com.drew.imaging.ImageMetadataReader
import com.drew.metadata.exif.ExifIFD0Directory
import java.awt.Color
import java.awt.RenderingHints
import java.awt.geom.AffineTransform
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO

/** Longest side of a stored photo: sharp in the details dialog, small enough for the free storage plan. */
private const val MAX_SIDE = 1600

/** Sanity cap so an enormous or crafted image cannot use up the server's memory. */
private const val MAX_PIXELS = 100_000_000L

/**
 * Turns an uploaded JPEG or PNG into a JPEG no bigger than [MAX_SIDE] on its longest side, turned the
 * right way up. Returns null when the bytes are not an image the server can read (for example HEIC or WebP).
 */
internal fun shrinkPhoto(bytes: ByteArray): ByteArray? {
    val decoded = decode(bytes) ?: return null
    val upright = scaleAndRotate(decoded, orientation(bytes))
    return ByteArrayOutputStream().use { out ->
        ImageIO.write(upright, "jpg", out)
        out.toByteArray()
    }
}

/** Reads the size first, then decodes at a reduced size, so big phone photos stay cheap in memory. */
private fun decode(bytes: ByteArray): BufferedImage? {
    val input = ImageIO.createImageInputStream(ByteArrayInputStream(bytes)) ?: return null
    return input.use {
        val reader = ImageIO.getImageReaders(input).asSequence().firstOrNull() ?: return null
        try {
            reader.input = input
            val width = reader.getWidth(0)
            val height = reader.getHeight(0)
            if (width.toLong() * height > MAX_PIXELS) return null
            val step = maxOf(1, maxOf(width, height) / MAX_SIDE)
            val param = reader.defaultReadParam.apply { setSourceSubsampling(step, step, 0, 0) }
            reader.read(0, param)
        } catch (_: Exception) {
            null
        } finally {
            reader.dispose()
        }
    }
}

/** EXIF orientation set by the phone camera: 1 upright, 3 upside down, 6 and 8 turned sideways. */
private fun orientation(bytes: ByteArray): Int =
    runCatching {
        ImageMetadataReader
            .readMetadata(ByteArrayInputStream(bytes))
            .getFirstDirectoryOfType(ExifIFD0Directory::class.java)
            ?.getInt(ExifIFD0Directory.TAG_ORIENTATION)
    }.getOrNull() ?: 1

private fun scaleAndRotate(
    source: BufferedImage,
    orientation: Int,
): BufferedImage {
    val scale = minOf(1.0, MAX_SIDE.toDouble() / maxOf(source.width, source.height))
    val width = (source.width * scale).toInt().coerceAtLeast(1)
    val height = (source.height * scale).toInt().coerceAtLeast(1)
    val sideways = orientation == 6 || orientation == 8
    val out = BufferedImage(if (sideways) height else width, if (sideways) width else height, BufferedImage.TYPE_INT_RGB)
    val graphics = out.createGraphics()
    try {
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
        // JPEG has no transparency, so see-through PNG areas become white instead of black.
        graphics.color = Color.WHITE
        graphics.fillRect(0, 0, out.width, out.height)
        graphics.transform(rotation(orientation, width, height))
        graphics.drawImage(source, 0, 0, width, height, null)
    } finally {
        graphics.dispose()
    }
    return out
}

private fun rotation(
    orientation: Int,
    width: Int,
    height: Int,
): AffineTransform =
    when (orientation) {
        3 -> AffineTransform(-1.0, 0.0, 0.0, -1.0, width.toDouble(), height.toDouble())
        6 -> AffineTransform(0.0, 1.0, -1.0, 0.0, height.toDouble(), 0.0)
        8 -> AffineTransform(0.0, -1.0, 1.0, 0.0, 0.0, width.toDouble())
        else -> AffineTransform()
    }
