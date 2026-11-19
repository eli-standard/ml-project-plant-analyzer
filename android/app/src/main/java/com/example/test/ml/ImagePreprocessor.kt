package com.example.test.ml

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.InputStream

object ImagePreprocessor {
    fun loadBitmap(context: Context, assetPath: String, targetSize: Int = 224): Bitmap {
        // Bounds pass
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.assets.open(assetPath).use { BitmapFactory.decodeStream(it, null, bounds) }
        val sample = sampleSizeFor(bounds.outWidth, bounds.outHeight, targetSize)
        context.assets.open(assetPath).use { stream ->
            return decodeBitmap(stream, sample)
        }
    }

    fun loadBitmap(file: File, targetSize: Int = 224): Bitmap {
        require(file.isFile) { "Missing image file: ${file.absolutePath}" }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val sample = sampleSizeFor(bounds.outWidth, bounds.outHeight, targetSize)
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return requireNotNull(BitmapFactory.decodeFile(file.absolutePath, options)) {
            "Failed to decode ${file.absolutePath}"
        }
    }

    fun loadBitmap(context: Context, ref: EvalImageRef, targetSize: Int = 224): Bitmap {
        val path = ref.filePath
        if (path != null) {
            return loadBitmap(File(path), targetSize)
        }
        val asset = requireNotNull(ref.assetPath) { "EvalImageRef has no path: ${ref.displayName}" }
        return loadBitmap(context, asset, targetSize)
    }

    fun loadBitmap(context: Context, uri: Uri, targetSize: Int = 224): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri).use { stream ->
            requireNotNull(stream) { "Unable to open $uri" }
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        val sample = sampleSizeFor(bounds.outWidth, bounds.outHeight, targetSize)
        context.contentResolver.openInputStream(uri).use { stream ->
            requireNotNull(stream) { "Unable to open $uri" }
            return decodeBitmap(stream, sample)
        }
    }

    fun toModelInput(bitmap: Bitmap, spec: ModelSpec): FloatArray {
        val size = spec.inputSize
        val scaled = Bitmap.createScaledBitmap(bitmap, size, size, true)
        val pixels = IntArray(size * size)
        scaled.getPixels(pixels, 0, size, 0, 0, size, size)
        if (scaled !== bitmap) {
            scaled.recycle()
        }

        val out = FloatArray(size * size * 3)
        var i = 0
        for (pixel in pixels) {
            val r = (pixel shr 16) and 0xFF
            val g = (pixel shr 8) and 0xFF
            val b = pixel and 0xFF
            when (spec.preprocess) {
                PreprocessMode.MINUS_ONE_TO_ONE -> {
                    out[i++] = r / 127.5f - 1f
                    out[i++] = g / 127.5f - 1f
                    out[i++] = b / 127.5f - 1f
                }
                PreprocessMode.ZERO_TO_255 -> {
                    out[i++] = r.toFloat()
                    out[i++] = g.toFloat()
                    out[i++] = b.toFloat()
                }
            }
        }
        return out
    }

    private fun sampleSizeFor(width: Int, height: Int, target: Int): Int {
        if (width <= 0 || height <= 0) return 1
        var sample = 1
        while (width / (sample * 2) >= target && height / (sample * 2) >= target) {
            sample *= 2
        }
        return sample.coerceAtLeast(1)
    }

    private fun decodeBitmap(stream: InputStream, sampleSize: Int): Bitmap {
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return requireNotNull(BitmapFactory.decodeStream(stream, null, options)) {
            "Failed to decode image"
        }
    }
}
