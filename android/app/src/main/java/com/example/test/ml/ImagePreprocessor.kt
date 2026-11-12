package com.example.test.ml

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.InputStream

object ImagePreprocessor {
    fun loadBitmap(context: Context, assetPath: String): Bitmap {
        context.assets.open(assetPath).use { stream ->
            return decodeBitmap(stream)
        }
    }

    fun loadBitmap(context: Context, uri: Uri): Bitmap {
        context.contentResolver.openInputStream(uri).use { stream ->
            requireNotNull(stream) { "Unable to open $uri" }
            return decodeBitmap(stream)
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

    private fun decodeBitmap(stream: InputStream): Bitmap {
        val options = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return requireNotNull(BitmapFactory.decodeStream(stream, null, options)) {
            "Failed to decode image"
        }
    }
}
